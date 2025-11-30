package uk.co.rossbeazley.webviewtvapps

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Bitmap.Config.*
import android.graphics.Bitmap.createBitmap
import android.graphics.Color
import android.os.Bundle
import android.view.KeyEvent
import android.view.KeyEvent.ACTION_DOWN
import android.view.KeyEvent.ACTION_UP
import android.view.KeyEvent.KEYCODE_BACK
import android.view.SurfaceView
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.*


class MainActivity : Activity() {

    lateinit var webview : WebView
    lateinit var bridge : Bridge

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        webview = WebView(this).apply {
            settings.apply {
                userAgentString="smarttv_AFTS_Build_565189620_Chromium_34.0.1847.114"
                javaScriptEnabled=true
                domStorageEnabled=true
                mediaPlaybackRequiresUserGesture = false
                webViewClient = SecuregateWebClient()

                webChromeClient = object : WebChromeClient() {
                    override fun onCloseWindow(window: WebView?) = this@MainActivity.finish()

                    override fun getDefaultVideoPoster() : Bitmap = createBitmap(100, 100, ARGB_8888)
                                                                        .apply { eraseColor(Color.TRANSPARENT) }
                }
            }
            setBackgroundColor(Color.TRANSPARENT)
            setInitialScale(150)
            loadUrl("https://www.live.bbctvapps.co.uk/tap/iplayer/?origin=portal")
            onResume()
            resumeTimers()
        }
        val surfaceView = SurfaceView(this)
        addContentView(surfaceView,ViewGroup.LayoutParams(MATCH_PARENT,MATCH_PARENT))
        addContentView(webview, ViewGroup.LayoutParams(MATCH_PARENT,MATCH_PARENT))
        bridge = Bridge(webview, surfaceView)
    }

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
