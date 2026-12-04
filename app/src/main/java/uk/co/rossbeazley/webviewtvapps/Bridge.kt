package uk.co.rossbeazley.webviewtvapps

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

    init {
        webview.addJavascriptInterface(this, "exobridge")
    }
    private val handler : Handler by lazy {
        Handler(exoplayer.applicationLooper)
    }

    private var exoinit = false;
    private val exoplayer : ExoPlayer by lazy {
        exoinit = true;
        logI("building ExoPlayer on looper=${Looper.myLooper()?.thread?.name ?: "null"} " +
                "isMain=${Looper.myLooper() == Looper.getMainLooper()}")
        SimpleExoPlayer.Builder(webview.context)
            .build()
            .also {
                it.addListener(this)
                if (doLogging) it.addAnalyticsListener(analyticsListener)
                logI("ExoPlayer ready applicationLooper=${it.applicationLooper.thread.name} " +
                        "playbackLooper=${it.playbackLooper.thread.name}")
            }
    }


    private val analyticsListener by lazy { DiagnosticsAnalyticsListener() }

    private var src: String = ""
    @JavascriptInterface
    fun setSrc(src: String) {
        logI("setSrc: $src")
        this.src = src
    }



    @JavascriptInterface
    fun getSrc() : String = this.src

    @JavascriptInterface
    fun load() {
        if(src.isEmpty()) return
        logI("load: $src")
        isEnded = false
        mediaError = null
        loadWindowStartMs = C.TIME_UNSET
        videoElementEvent("loadstart")
        prepareExoplayerWith(src)
        maybeSendTimeUpdates(src)
    }

    private fun prepareExoplayerWith(src: String) {

        val userAgent = Util.getUserAgent(webview.context, "LVT")
        val dataSourceFactory = DefaultDataSourceFactory(webview.context, userAgent)
        val mediaSourceFactory = HlsMediaSource.Factory(dataSourceFactory)

        val videoSource = mediaSourceFactory.createMediaSource(MediaItem.Builder().setUri(src).build())
        exoplayer.prepare(videoSource)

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
        logI("play")
        videoElementEvent("play")
        exoplayer.playWhenReady = true
    }

    @JavascriptInterface
    fun pause() {
        logI("pause (looper=${Looper.myLooper()?.thread?.name ?: "null"})")
        if(!exoinit) return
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
            logI("onTimelineChanged: windowStart=${timelineWindow.windowStartTimeMs} duration=${timelineWindow.durationMs} reason=$reason")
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

    fun maybeSendTimeUpdates(forSrc: String) {
        try {
            val event = computeClockEvent()
            if(event.behindLiveEdge != lastLoggedBehindEdge) {
                logI("clockEvent transition: $event")
                lastLoggedBehindEdge = event.behindLiveEdge
            }
            _clockState.value = event
            when (exoplayer.playbackState) {
                Player.STATE_READY -> videoElementEvent("timeupdate")
            }
            if (doLogging) {
                val now = SystemClock.elapsedRealtime()
                if (now - lastDiagLogMs >= DIAG_LOG_INTERVAL_MS) {
                    lastDiagLogMs = now
                    val duration = exoplayer.duration
                    val behindLive = if (duration == C.TIME_UNSET) "?" else (duration - exoplayer.currentPosition).toString()
                    logI("tick state=${stateName(exoplayer.playbackState)} play=${exoplayer.playWhenReady} " +
                            "pos=${exoplayer.currentPosition} dur=$duration bufPos=${exoplayer.bufferedPosition} " +
                            "slide=${windowSlideMs()} seekable=${getSeekable()} behindLive=$behindLive")
                }
            }
        } catch (t: Throwable) {
            logE("tick threw", t)
        }
        if (src == forSrc) {
            handler.postDelayed( {maybeSendTimeUpdates(forSrc) }, 240)
        }
    }

    private var lastLoggedBehindEdge: Boolean = false
    private var lastDiagLogMs: Long = 0L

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
        logI("setCurrentTime: $seconds (slide=${windowSlideMs()}ms)")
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
    fun  tearDownExoplayer() {
        logI("tearDownExoplayer (looper=${Looper.myLooper()?.thread?.name ?: "null"})")
        if(!exoinit) return
        this.src = ""
        exoplayer.stop()
        handler.post {
            exoplayer.setVideoSurfaceView(null)
            surfaceView.post {
                surfaceView.visibility = View.GONE
            }

        }
        loadWindowStartMs = C.TIME_UNSET
    }

    @Deprecated("Deprecated in Java")
    override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
        logI("onPlayerStateChanged playWhenReady=$playWhenReady state=${stateName(playbackState)}")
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
        logE("onPlayerError code=${error.errorCode} name=${error.errorCodeName} msg=${error.message}", error)
        videoElementEvent("error")
        mediaError = "{ \"code\":0, \"message\":\"${error.message}\"}"
    }

    @JavascriptInterface
    fun log(message: String?) {
        logI("JS: ${message ?: "null"}")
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
        const val DIAG_LOG_INTERVAL_MS = 2_000L
        val CLOCK_WINDOW_TIMEZONE = TimeZone.getTimeZone("Europe/London")
        const val CLOCK_WINDOW_START_MINUTES = 5 * 60
        const val CLOCK_WINDOW_END_MINUTES = 11 * 60 + 30
    }
}

fun Long.millisToSecondsFloat() : Float {
    return this.toFloat() / 1000.0f
}

private fun ExoPlayer.isNotReady() : Boolean = playbackState != Player.STATE_READY