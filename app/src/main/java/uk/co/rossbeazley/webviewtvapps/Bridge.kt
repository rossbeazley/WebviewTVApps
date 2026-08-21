package uk.co.rossbeazley.webviewtvapps

import android.app.Activity
import android.os.Handler
import android.view.SurfaceView
import android.view.View
import android.webkit.JavascriptInterface
import android.webkit.WebView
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


class Bridge(val webview: WebView, val surfaceView: SurfaceView) : Player.Listener {


    private val handler : Handler by lazy {
        Handler(exoplayer.applicationLooper)
    }

    private val exoplayer: ExoPlayer by lazy {
        val exoplayer = SimpleExoPlayer.Builder(webview.context).build()
        exoplayer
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
        isEnded = false
        mediaError = null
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
        videoElementEvent("play")
        exoplayer.playWhenReady = true
    }

    @JavascriptInterface
    fun pause() {
        videoElementEvent("pause")
        exoplayer.playWhenReady = false
    }

    val timelineWindow : Timeline.Window = Timeline.Window()

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        timeline.getWindow(0, timelineWindow)
    }

    @JavascriptInterface
    fun getSeekable(): Array<Float> {
        val windowStart = timelineWindow.windowStartTimeMs.millisToSecondsFloat()
        val windowEnd = (exoplayer.duration + timelineWindow.windowStartTimeMs).millisToSecondsFloat()
        return arrayOf(windowStart, windowEnd)
    }

    @JavascriptInterface
    fun getDuration() = exoplayer.duration.millisToSecondsFloat()

    @JavascriptInterface
    fun getCurrentTime() = exoplayer.currentPosition.millisToSecondsFloat()

    fun maybeSendTimeUpdates() {
        when (exoplayer.playbackState) {
            Player.STATE_READY -> videoElementEvent("timeupdate")
        }
        when { src.isNotEmpty() -> handler.postDelayed( ::maybeSendTimeUpdates, 120) }
    }

    @JavascriptInterface
    fun setCurrentTime(seconds : Float) {
        videoElementEvent("seeking")
        isSeeking=true
        val millis = seconds * 1000.0f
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
    }

    @Deprecated("Deprecated in Java")
    override fun onPlayerStateChanged(playWhenReady: Boolean, playbackState: Int) {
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
        videoElementEvent("error")
        mediaError = "{ \"code\":0, \"message\":\"${error.message}\"}"
    }

    private fun videoElementEvent(vararg evt: String) {
        webview.post {
            evt.forEach {
                val script = "VideoDomBridge.raiseEvent('$it');"
                webview.evaluateJavascript(script, null)
            }
        }
    }

}

fun Long.millisToSecondsFloat() : Float {
    return this.toFloat() / 1000.0f
}