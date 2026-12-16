package fr.ialocale

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import android.webkit.*
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var web: WebView
    private var chooser: ValueCallback<Array<Uri>>? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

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
        startKeepAliveService()
        askNoBatteryOpt()
    }

    private fun startKeepAliveService() {
        val intent = Intent(this, KeepAliveService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent)
            else startService(intent)
        } catch (e: IllegalStateException) {
            Toast.makeText(this, "Service d'arrière-plan indisponible : ${e.message}", Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            Toast.makeText(this, "Autorisation du service refusée : ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onActivityResult(rq: Int, rs: Int, d: Intent?) {
        if (rq == 42) {
            chooser?.onReceiveValue(if (rs == RESULT_OK && d?.data != null) arrayOf(d.data!!) else null)
            chooser = null
        } else super.onActivityResult(rq, rs, d)
    }

    private fun askNoBatteryOpt() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            try {
                startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")))
            } catch (_: Exception) {}
        }
    }

    @Deprecated("") override fun onBackPressed() { if (web.canGoBack()) web.goBack() else moveTaskToBack(true) }
    // Volontairement PAS de web.onPause() : l'IA continue ecran eteint.
}
