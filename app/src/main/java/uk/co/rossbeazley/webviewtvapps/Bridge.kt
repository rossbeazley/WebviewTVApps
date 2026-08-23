package uk.co.rossbeazley.webviewtvapps

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.SurfaceView
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.google.android.exoplayer2.C
import com.google.android.exoplayer2.ExoPlayer
import com.google.android.exoplayer2.MediaItem
import com.google.android.exoplayer2.PlaybackException
import com.google.android.exoplayer2.Player
import com.google.android.exoplayer2.Player.DISCONTINUITY_REASON_SEEK
import com.google.android.exoplayer2.SimpleExoPlayer
import com.google.android.exoplayer2.Timeline
import com.google.android.exoplayer2.source.hls.HlsMediaSource
import com.google.android.exoplayer2.upstream.DefaultDataSourceFactory
import com.google.android.exoplayer2.util.Util
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Calendar
import java.util.TimeZone


class Bridge(val webview: WebView, val surfaceView: SurfaceView) : Player.Listener, ClockStateSource {


    private val handler : Handler by lazy {
        Handler(exoplayer.applicationLooper)
    }

    private val exoplayer : ExoPlayer by lazy {
        SimpleExoPlayer.Builder(webview.context).build()
    }

    init {
        webview.addJavascriptInterface(this, "exobridge")

    }

    private var src: String = ""
    @JavascriptInterface
    fun setSrc(src: String) {
        this.src = src
    }



    @JavascriptInterface
    fun getSrc() : String = this.src

    @JavascriptInterface
    fun load() {
        if(src.isEmpty()) return
        Log.i(TAG, "load: $src")
        isEnded = false
        mediaError = null
        loadWindowStartMs = C.TIME_UNSET
        videoElementEvent("loadstart")
        prepareExoplayerWith(src)
        maybeSendTimeUpdates()
    }

    private fun prepareExoplayerWith(src: String) {

        val userAgent = Util.getUserAgent(webview.context, "LVT")
        val dataSourceFactory = DefaultDataSourceFactory(webview.context, userAgent)
        val mediaSourceFactory = HlsMediaSource.Factory(dataSourceFactory)

        val videoSource = mediaSourceFactory.createMediaSource(MediaItem.Builder().setUri(src).build())
        exoplayer.prepare(videoSource)

        exoplayer.addListener(this)
        surfaceView.post {
            surfaceView.visibility = View.VISIBLE
            handler.post {
                exoplayer.setVideoSurfaceView(surfaceView)
            }
        }
    }


    @JavascriptInterface
    fun setAutoplay(value : Boolean) {
        if(exoplayer.playWhenReady == false && value==true) {
            videoElementEvent("play")
        }
        exoplayer.playWhenReady = value
    }
    @JavascriptInterface
    fun getAutoplay() = exoplayer.playWhenReady

    @JavascriptInterface
    fun play() {
        Log.i(TAG, "play")
        videoElementEvent("play")
        exoplayer.playWhenReady = true
    }

    @JavascriptInterface
    fun pause() {
        Log.i(TAG, "pause (looper=${Looper.myLooper()?.thread?.name ?: "null"})")
        videoElementEvent("pause")
        if(Looper.myLooper() == exoplayer.applicationLooper) {
            exoplayer.playWhenReady = false
        } else {
            handler.post { exoplayer.playWhenReady = false }
        }
    }

    val timelineWindow : Timeline.Window = Timeline.Window()

    private var loadWindowStartMs: Long = C.TIME_UNSET

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        timeline.getWindow(0, timelineWindow)
        if(loadWindowStartMs == C.TIME_UNSET && timelineWindow.windowStartTimeMs != C.TIME_UNSET) {
            loadWindowStartMs = timelineWindow.windowStartTimeMs
            Log.i(TAG, "onTimelineChanged: windowStart=${timelineWindow.windowStartTimeMs} duration=${timelineWindow.durationMs} reason=$reason")
        }
    }

    private fun windowSlideMs() : Long =
        if(timelineWindow.windowStartTimeMs != C.TIME_UNSET && loadWindowStartMs != C.TIME_UNSET) {
            timelineWindow.windowStartTimeMs - loadWindowStartMs
        } else 0L

    private fun isVodStream() = timelineWindow.windowStartTimeMs == C.TIME_UNSET

    @JavascriptInterface
    fun getSeekable(): String {
        val slide = windowSlideMs()
        val safeDuration = if(exoplayer.duration == C.TIME_UNSET) 0L else exoplayer.duration
        val rangeStart = slide.millisToSecondsFloat()
        val rangeEnd = (safeDuration + slide).millisToSecondsFloat()
        return "[$rangeStart,$rangeEnd]"
    }

    @JavascriptInterface
    fun getDuration() : Float = if(isVodStream()) exoplayer.duration.millisToSecondsFloat() else Float.MAX_VALUE

    @JavascriptInterface
    fun getCurrentTime() = (exoplayer.currentPosition + windowSlideMs()).millisToSecondsFloat()

    fun maybeSendTimeUpdates() {
        try {
            val event = computeClockEvent()
            if(event.behindLiveEdge != lastLoggedBehindEdge) {
                Log.i(TAG, "clockEvent transition: $event")
                lastLoggedBehindEdge = event.behindLiveEdge
            }
            _clockState.value = event
            when (exoplayer.playbackState) {
                Player.STATE_READY -> videoElementEvent("timeupdate")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "tick threw", t)
        }
        when { src.isNotEmpty() -> handler.postDelayed( ::maybeSendTimeUpdates, 120) }
    }

    private var lastLoggedBehindEdge: Boolean = false

    private val _clockState = MutableStateFlow(ClockEvent(false))
    override val clockState: StateFlow<ClockEvent> get() = _clockState

    private fun computeClockEvent(): ClockEvent = when {
        exoplayer.isNotReady() -> ClockEvent(false)
        isVodStream() -> ClockEvent(false)
        outwithClockWindow() -> ClockEvent(false)
        else -> {
            val behindLiveMs = exoplayer.duration - exoplayer.currentPosition
            ClockEvent(behindLiveMs > BEHIND_LIVE_THRESHOLD_MS)
        }
    }

    private fun outwithClockWindow(): Boolean {
        val now = Calendar.getInstance(CLOCK_WINDOW_TIMEZONE)
        val minuteOfDay = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE)
        return minuteOfDay < CLOCK_WINDOW_START_MINUTES || minuteOfDay >= CLOCK_WINDOW_END_MINUTES
    }

    @JavascriptInterface
    fun setCurrentTime(seconds : Float) {
        Log.i(TAG, "setCurrentTime: $seconds (slide=${windowSlideMs()}ms)")
        videoElementEvent("seeking")
        isSeeking=true
        val millis = (seconds * 1000.0f - windowSlideMs()).coerceAtLeast(0f)
        exoplayer.seekTo(millis.toLong())
    }

    var isSeeking = false
    @JavascriptInterface
    fun seeking() = isSeeking

    override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
    ) {
     if(reason==DISCONTINUITY_REASON_SEEK) {
         videoElementEvent("seeked")
         isSeeking = false
     }
    }

    @JavascriptInterface
    fun closeApp() {
        handler.post {
            tearDownExoplayer()
            (webview.context as? Activity)?.finishAffinity()
        }
    }

    @JavascriptInterface
    fun tearDownExoplayer() {
        exoplayer.stop()
        handler.post {
            exoplayer.setVideoSurfaceView(null)
            surfaceView.post {
                surfaceView.visibility = View.GONE
            }

        }
        this.src = ""
        loadWindowStartMs = C.TIME_UNSET
    }

    @Deprecated("Deprecated in Java")
    override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
        Log.i(TAG, "onPlayerStateChanged playWhenReady=$playWhenReady state=$playbackState")
        when (playbackState) {
            Player.STATE_READY -> if(playWhenReady) { videoElementEvent("playing")  }
                                    else { videoElementEvent( "canplay", "durationchange") }
            Player.STATE_ENDED -> {
                videoElementEvent("ended")
                isEnded = true;
            }
            else -> Unit
        }
    }

    var isEnded = false;
    @JavascriptInterface
    fun ended() = isEnded

    private var mediaError : String? = null
    @JavascriptInterface
    fun getMediaError() = mediaError

    override fun onPlayerError(error: PlaybackException) {
        Log.e(TAG, "onPlayerError code=${error.errorCode} name=${error.errorCodeName} msg=${error.message}", error)
        videoElementEvent("error")
        mediaError = "{ \"code\":0, \"message\":\"${error.message}\"}"
    }

    @JavascriptInterface
    fun log(message: String?) {
        Log.i(TAG, "JS: ${message ?: "null"}")
    }

    private fun videoElementEvent(vararg evt: String) {
        webview.post {
            evt.forEach {
                val script = "VideoDomBridge.raiseEvent('$it');"
                webview.evaluateJavascript(script, null)
            }
        }
    }

    companion object {
        const val BEHIND_LIVE_THRESHOLD_MS = 60_000L
        const val TAG = "exobridge"
        val CLOCK_WINDOW_TIMEZONE = TimeZone.getTimeZone("Europe/London")
        const val CLOCK_WINDOW_START_MINUTES = 5 * 60
        const val CLOCK_WINDOW_END_MINUTES = 10 * 60 + 30
    }
}

fun Long.millisToSecondsFloat() : Float {
    return this.toFloat() / 1000.0f
}

private fun ExoPlayer.isNotReady() : Boolean = playbackState != Player.STATE_READY