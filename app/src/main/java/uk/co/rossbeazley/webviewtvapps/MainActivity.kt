package uk.co.rossbeazley.webviewtvapps

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Bitmap.Config.*
import android.graphics.Bitmap.createBitmap
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.*
import kotlin.time.Duration.Companion.minutes

open class MainActivity : Activity() {

    lateinit var webview: WebView
    lateinit var bridge: Bridge

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installLogging()
        logI("onCreate intent=${intent?.data ?: intent?.action} mainLooper=${Looper.myLooper()?.thread?.name}")
        val i = intent
        webview = WebView(this).apply {
            settings.apply {
                userAgentString = "smarttv_AFTS_Build_565189620_Chromium_34.0.1847.114"
                tag = 10
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                webViewClient = SecuregateWebClient()

                webChromeClient = object : WebChromeClient() {
                    override fun onCloseWindow(window: WebView?) = this@MainActivity.finishAffinity()

                    override fun getDefaultVideoPoster(): Bitmap = createBitmap(100, 100, ARGB_8888)
                        .apply { eraseColor(Color.TRANSPARENT) }
                }
            }
            setBackgroundColor(Color.TRANSPARENT)
            setInitialScale(150)
            loadUrl(context.getString(R.string.launch_url))
            onResume()
            resumeTimers()
        }
        val surfaceView = SurfaceView(this)
        addContentView(surfaceView, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addContentView(webview, LayoutParams(MATCH_PARENT, MATCH_PARENT))
        bridge = Bridge(webview, surfaceView)
        ClockView(this)
                .also { addContentView(it, LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
                .also { BehindLiveClockPresenter(bridge, it) }
        logI("onCreate views added: surfaceView+webview+clockView")
    }

    override fun onPause() {
        logI("onPause")
        super.onPause()
        webview.onPause()
        if (::bridge.isInitialized) bridge.pause()
    }

    private val h : Handler by lazy { Handler(Looper.getMainLooper()) }
    private var callbackToken: Long = 0
    override fun onStop() {
        logI("onStop")
        val token = System.currentTimeMillis()
        callbackToken = token
        super.onStop()
        h.postDelayed({ if(callbackToken==token) finishAffinity() },5.minutes.inWholeMilliseconds)
    }

    override fun onResume() {
        logI("onResume")
        callbackToken = System.currentTimeMillis()
        super.onResume()
        webview.onResume()
    }

    override fun onDestroy() {
        logI("onDestroy")
        callbackToken = System.currentTimeMillis()
        super.onDestroy()
        if (::bridge.isInitialized) bridge.closeApp()
        webview.destroy()
    }

    fun bbcOneNorthWestLaunchUrl(): String =
        "https://www.live.bbctvapps.co.uk/tap/telly/iplayer/playback/bbc_one_north_west?position=live#TVLicenceContinue"


    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyEvent = when (event.keyCode) {
            KeyEvent.KEYCODE_BACK -> event.convertToNavigateBack()
            else -> event
        }
        return webview.dispatchKeyEvent(keyEvent)
    }

    @SuppressLint("InlinedApi")
    private fun KeyEvent.convertToNavigateBack(): KeyEvent = KeyEvent(
        downTime,
        eventTime,
        action,
        KeyEvent.KEYCODE_NAVIGATE_PREVIOUS,
        repeatCount,
        metaState,
        deviceId,
        scanCode,
        flags,
        source
    )
}
