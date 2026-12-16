package fr.ialocale

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.ScrollView
import android.widget.TextView
import android.webkit.*
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var chooser: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        try {
            initializeWebView()
        } catch (e: Exception) {
            Log.e("IAStartup", "Unable to initialize the app", e)
            val details = TextView(this).apply {
                text = "Erreur au démarrage :\n\n${Log.getStackTraceString(e)}"
                textSize = 14f
                setTextIsSelectable(true)
                setPadding(24, 24, 24, 24)
            }
            setContentView(ScrollView(this).apply { addView(details) })
        }
    }

    private fun initializeWebView() {
        val loader = WebViewAssetLoader.Builder()
            .addPathHandler("/", WebViewAssetLoader.AssetsPathHandler(this)).build()
        web = WebView(this)
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled = true; domStorageEnabled = true
            allowFileAccess = false; mediaPlaybackRequiresUserGesture = false
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? {
                val res = loader.shouldInterceptRequest(r.url) ?: return null
                // Isolation cross-origin => SharedArrayBuffer => moteur multi-thread (plus rapide)
                val h = HashMap(res.responseHeaders ?: emptyMap())
                h["Cross-Origin-Opener-Policy"] = "same-origin"
                h["Cross-Origin-Embedder-Policy"] = "require-corp"
                h["Cross-Origin-Resource-Policy"] = "same-origin"
                res.responseHeaders = h
                return res
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(w: WebView, cb: ValueCallback<Array<Uri>>, p: FileChooserParams): Boolean {
                chooser?.onReceiveValue(null); chooser = cb
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }
                startActivityForResult(i, 42); return true
            }
        }
        web.loadUrl("https://appassets.androidplatform.net/index.html")
    }

    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        if (rq == 42) {
            chooser?.onReceiveValue(if (rs == RESULT_OK && d?.data != null) arrayOf(d.data!!) else null)
            chooser = null
        } else super.onActivityResult(rq, rs, d)
    }

    @Deprecated("") override fun onBackPressed() { if (web.canGoBack()) web.goBack() else moveTaskToBack(true) }
}
