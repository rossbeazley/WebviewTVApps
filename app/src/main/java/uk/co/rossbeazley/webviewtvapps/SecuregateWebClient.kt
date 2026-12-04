package uk.co.rossbeazley.webviewtvapps

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.view.KeyEvent
import android.webkit.*
import androidx.core.view.postDelayed
import java.net.URL
import kotlin.system.exitProcess

class SecuregateWebClient : WebViewClient() {


    @Deprecated("Deprecated in Java")
    override fun onReceivedError(
        view: WebView?,
        errorCode: Int,
        description: String?,
        failingUrl: String?
    ) {
        val view = view ?: return
        val remainingErrors: Int = (view.tag ?: 0) as Int
        logW("onReceivedError code=$errorCode desc=$description url=$failingUrl remaining=$remainingErrors")
        when (remainingErrors > 0) {
            true -> {
                view.tag = (remainingErrors-1)
                view.postDelayed(4000) { view.reload() }
            }
            false -> exitProcess(1)
        }
    }

    override fun onPageFinished(view: WebView, url: String) {
        val polyfill = view.context.assets
            .open("all_your_base.js")
            .bufferedReader()
            .use { it.readText() }
        logI("onPageFinished url=$url injecting polyfill bytes=${polyfill.length}")
        view.evaluateJavascript(polyfill, null)
    }

    override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
        if (request != null) {
            val url_string = request.url.toString()
            if (url_string.contains("securegate.iplayer")) {
                logI("intercept securegate: $url_string")
                return interceptSecureGateRequestAndGoToOpenLive(url_string)
            }
        }
        return super.shouldInterceptRequest(view, request)
    }

    private fun interceptSecureGateRequestAndGoToOpenLive(toString: String): WebResourceResponse {
        val openUrlString = toString.replace("securegate.iplayer", "open.live")
        logI("intercept fetching: $openUrlString")
        val msResponseStream = URL(openUrlString).openStream() //might be loosing response headers here
        val mimeType = "application/javascript;charset=UTF-8"
        val transferEncoding = "gzip"
        val webResourceResponse = WebResourceResponse(
            mimeType,
            transferEncoding,
            200,
            "OK",
            mapOf("Access-Control-Allow-Origin" to "*"),
            msResponseStream
        )
        return webResourceResponse
    }

    @SuppressLint("WebViewClientOnReceivedSslError")
    override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
        logW("onReceivedSslError proceeding primaryError=${error.primaryError} url=${error.url}")
        handler.proceed()
    }
}
