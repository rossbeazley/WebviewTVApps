package uk.co.rossbeazley.webviewtvapps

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


class MainActivity : Activity() {

    lateinit var webview : WebView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        //WebView.setWebContentsDebuggingEnabled(true)
        webview = WebView(this).apply {

            settings.apply {
                userAgentString= "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_10_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/46.0.2490.80 Safari/537.36"
                javaScriptEnabled=true
                domStorageEnabled=true
                mediaPlaybackRequiresUserGesture = false
                webViewClient = SecuregateWebClient()
                webChromeClient = object : WebChromeClient() {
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
        addContentView(webview, ViewGroup.LayoutParams(MATCH_PARENT,MATCH_PARENT))
    }
}
