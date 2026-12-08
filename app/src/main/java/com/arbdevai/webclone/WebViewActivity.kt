package com.arbdevai.webclone

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView

/**
 * Satu-satunya Activity yang memakai WebView. Selalu berjalan di proses
 * `:web<N>` (melewati activity-alias slot), jadi di proses ini
 * [WebCloneApp] sudah memasang `setDataDirectorySuffix("slot<N>")`
 * sebelum WebView pertama dibuat.
 *
 * DILARANG memakai CookieManager di sini — tidak ada penyalinan cookie
 * antar profil. Cookie/localStorage/IndexedDB tinggal di direktori data
 * WebView slot ini dan tidak pernah dibaca aplikasi.
 */
class WebViewActivity : Activity() {

    companion object {
        const val EXTRA_PROFILE_ID = "profile_id"
        const val EXTRA_PROFILE_NAME = "profile_name"
        const val EXTRA_URL = "url"
        private const val FILE_CHOOSER_REQUEST_CODE = 2001
    }

    private var webView: WebView? = null
    private var uploadCallback: ValueCallback<Array<Uri>>? = null
    private var baseHost: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_webview)

        val profileName = intent.getStringExtra(EXTRA_PROFILE_NAME) ?: "WebClone"
        val url = intent.getStringExtra(EXTRA_URL) ?: "https://"
        baseHost = Uri.parse(url).host

        findViewById<TextView>(R.id.webview_title).text = profileName
        findViewById<Button>(R.id.close_button).setOnClickListener { finish() }
        val progressBar = findViewById<ProgressBar>(R.id.webview_progress)

        val wv = findViewById<WebView>(R.id.webview)
        webView = wv
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
            useWideViewPort = true
            loadWithOverviewMode = true
        }
        wv.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val target = request.url
                val scheme = target.scheme
                if (scheme != "http" && scheme != "https") {
                    return openExternally(target)
                }
                val host = target.host
                val base = baseHost
                if (host != null && base != null && (host == base || host.endsWith(".$base"))) {
                    return false // tetap di WebView slot ini
                }
                return openExternally(target)
            }
        }
        wv.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progressBar.progress = newProgress
                progressBar.visibility = if (newProgress == 100) android.view.View.GONE else android.view.View.VISIBLE
            }

            override fun onShowFileChooser(
                view: WebView,
                filePathCallback: ValueCallback<Array<Uri>>,
                fileChooserParams: FileChooserParams,
            ): Boolean {
                uploadCallback?.onReceiveValue(null)
                uploadCallback = filePathCallback
                val intent = try {
                    fileChooserParams.createIntent()
                } catch (_: Exception) {
                    Intent(Intent.ACTION_GET_CONTENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                }
                return try {
                    startActivityForResult(
                        Intent.createChooser(intent, "Pilih file"),
                        FILE_CHOOSER_REQUEST_CODE,
                    )
                    true
                } catch (_: ActivityNotFoundException) {
                    uploadCallback = null
                    filePathCallback.onReceiveValue(null)
                    false
                }
            }
        }
        if (savedInstanceState == null) {
            wv.loadUrl(url)
        }
    }

    // Sengaja override lawas (bukan OnBackPressedDispatcher framework yang
    // baru ada di API 33) supaya tetap jalan di seluruh minSdk 28+.
    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val w = webView
        if (w != null && w.canGoBack()) {
            w.goBack()
        } else {
            super.onBackPressed()
        }
    }

    private fun openExternally(uri: Uri): Boolean {
        return try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != FILE_CHOOSER_REQUEST_CODE) return
        val callback = uploadCallback
        uploadCallback = null
        callback?.onReceiveValue(WebChromeClient.FileChooserParams.parseResult(resultCode, data))
    }

    override fun onPause() {
        super.onPause()
        webView?.onPause()
    }

    override fun onResume() {
        super.onResume()
        webView?.onResume()
    }

    override fun onDestroy() {
        uploadCallback?.onReceiveValue(null)
        uploadCallback = null
        webView?.let { wv ->
            (wv.parent as? ViewGroup)?.removeView(wv)
            wv.destroy()
        }
        webView = null
        super.onDestroy()
    }
}
