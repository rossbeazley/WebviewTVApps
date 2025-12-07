package uk.co.rossbeazley.webviewtvapps

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Bitmap.Config.*
import android.graphics.Bitmap.createBitmap
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.*



open class MainActivity : Activity() {

    lateinit var webview: WebView
    lateinit var bridge: Bridge

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent
        webview = WebView(this).apply {
            settings.apply {
                userAgentString = "smarttv_AFTS_Build_565189620_Chromium_34.0.1847.114"
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                webViewClient = SecuregateWebClient()

                webChromeClient = object : WebChromeClient() {
                    override fun onCloseWindow(window: WebView?) = this@MainActivity.finish()

                    override fun getDefaultVideoPoster(): Bitmap = createBitmap(100, 100, ARGB_8888)
                        .apply { eraseColor(Color.TRANSPARENT) }
                }
            }
            setBackgroundColor(Color.TRANSPARENT)
            setInitialScale(150)
            loadUrl(launchUrl())
            onResume()
            resumeTimers()
        }
        val surfaceView = SurfaceView(this)
        addContentView(surfaceView, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        addContentView(webview, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        bridge = Bridge(webview, surfaceView)
    }

    open fun launchUrl(): String {
        val className = intent.component?.className ?: ""
        return when(className) {
            "Scotland" -> bbcOneScorlandLaunchUrl()
            "NorthWest" -> bbcOneNorthWestLaunchUrl()
            else -> iPlayerHome()
        }
    }


    private val BASE_URL = "https://www.live.bbctvapps.co.uk/tap"
    private val LIVE_TV_BASE_URL = "telly/iplayer/playback/%s?position=live#TVLicenceContinue"
    private fun iPlayerHome(): String = "$BASE_URL/iplayer/?origin=portal"

    fun bbcOneScorlandLaunchUrl(): String =
        "$BASE_URL/${LIVE_TV_BASE_URL.format("bbc_one_scotland")}"

    fun bbcOneNorthWestLaunchUrl(): String =
        "$BASE_URL/telly/iplayer/playback/bbc_one_north_west?position=live#TVLicenceContinue"


    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val keyEvent = when (event.keyCode) {
            event.keyCode -> convertToNavigateBack(event)
            else -> event
        }
        return webview.dispatchKeyEvent(keyEvent)
    }

    @SuppressLint("InlinedApi")
    private fun convertToNavigateBack(event: KeyEvent): KeyEvent = KeyEvent(
        event.downTime,
        event.eventTime,
        event.action,
        KeyEvent.KEYCODE_NAVIGATE_PREVIOUS,
        event.repeatCount,
        event.metaState,
        event.deviceId,
        event.scanCode,
        event.flags,
        event.source
    )
}
