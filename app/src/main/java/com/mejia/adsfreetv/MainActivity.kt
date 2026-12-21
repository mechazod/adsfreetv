package com.mejia.adsfreetv

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicInteger

/**
 * Minimal "Brave for Android TV" prototype: a full-screen WebView on YouTube with
 *  1. request-level ad blocking (AdBlocker.kt)
 *  2. in-page ad stripping / skipping (assets/adblock.js)
 *
 * Remote keys:
 *  - D-pad / OK : handled by the YouTube TV web UI
 *  - BACK       : history back, exits at the root page
 *  - MENU / INFO: toggle YouTube TV UI <-> mobile site, shows blocked-request counter
 */
class MainActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var splashOverlay: View
    private var splashDismissed = false
    private var customView: View? = null
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null

    private var tvMode = true
    private lateinit var defaultUserAgent: String
    private val blockedCount = AtomicInteger(0)
    private var documentStartScriptInstalled = false

    private val adBlockJs: String by lazy {
        assets.open("adblock.js").bufferedReader().use { it.readText() }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        enterImmersiveMode()

        webView = findViewById(R.id.webview)
        splashOverlay = findViewById(R.id.splash_overlay)
        splashOverlay.postDelayed({ dismissSplash() }, 6000L)
        defaultUserAgent = webView.settings.userAgentString

        WebView.setWebContentsDebuggingEnabled(BuildConfig.DEBUG)

        with(webView.settings) {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mediaPlaybackRequiresUserGesture = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            loadWithOverviewMode = true
            useWideViewPort = true
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, true)
        }

        installDocumentStartScript()

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView,
                request: WebResourceRequest,
            ): WebResourceResponse? {
                if (AdBlocker.shouldBlock(request.url.toString())) {
                    blockedCount.incrementAndGet()
                    return WebResourceResponse(
                        "text/plain", "utf-8", 204, "No Content",
                        emptyMap(), ByteArrayInputStream(ByteArray(0)),
                    )
                }
                return null
            }

            override fun shouldOverrideUrlLoading(
                view: WebView,
                request: WebResourceRequest,
            ): Boolean = !AdBlocker.isAllowedNavigation(request.url.toString())

            override fun onPageStarted(view: WebView, url: String?, favicon: android.graphics.Bitmap?) {
                // Fallback for WebViews without DOCUMENT_START_SCRIPT support (racy, best effort).
                if (!documentStartScriptInstalled) view.evaluateJavascript(adBlockJs, null)
            }

            override fun onPageFinished(view: WebView, url: String?) {
                // Script is idempotent; this re-arms it after SPA/full reloads.
                view.evaluateJavascript(adBlockJs, null)
                dismissSplash()
            }
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowCustomView(view: View, callback: CustomViewCallback) {
                if (customView != null) {
                    callback.onCustomViewHidden()
                    return
                }
                customView = view
                customViewCallback = callback
                (window.decorView as FrameLayout).addView(
                    view,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    ),
                )
                webView.visibility = View.GONE
            }

            override fun onHideCustomView() {
                hideCustomView()
            }
        }

        webView.requestFocus()
        if (hasAcceptedDisclaimer()) {
            loadCurrentMode()
        } else {
            showDisclaimerDialog()
        }
    }

    private fun hasAcceptedDisclaimer(): Boolean =
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DISCLAIMER_ACCEPTED, false)

    private fun showDisclaimerDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.disclaimer_title)
            .setMessage(R.string.disclaimer_message)
            .setCancelable(false)
            .setPositiveButton(R.string.disclaimer_accept) { _, _ ->
                getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putBoolean(KEY_DISCLAIMER_ACCEPTED, true)
                    .apply()
                loadCurrentMode()
            }
            .setNegativeButton(R.string.disclaimer_decline) { _, _ ->
                finish()
            }
            .show()
    }

    private fun installDocumentStartScript() {
        if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
            WebViewCompat.addDocumentStartJavaScript(
                webView,
                adBlockJs,
                setOf("https://www.youtube.com", "https://m.youtube.com"),
            )
            documentStartScriptInstalled = true
        }
    }

    private fun loadCurrentMode() {
        if (tvMode) {
            webView.settings.userAgentString = TV_USER_AGENT
            webView.loadUrl(TV_URL)
        } else {
            webView.settings.userAgentString = defaultUserAgent
            webView.loadUrl(MOBILE_URL)
        }
    }

    private fun toggleMode() {
        tvMode = !tvMode
        Toast.makeText(
            this,
            "Mode: ${if (tvMode) "YouTube TV UI" else "Mobile site"}  |  blocked requests: ${blockedCount.get()}",
            Toast.LENGTH_LONG,
        ).show()
        loadCurrentMode()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_MENU || keyCode == KeyEvent.KEYCODE_INFO) {
            toggleMode()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            customView != null -> hideCustomView()
            webView.canGoBack() -> webView.goBack()
            else -> super.onBackPressed()
        }
    }

    private fun hideCustomView() {
        customView?.let { (window.decorView as FrameLayout).removeView(it) }
        customView = null
        customViewCallback?.onCustomViewHidden()
        customViewCallback = null
        webView.visibility = View.VISIBLE
        webView.requestFocus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    @Suppress("DEPRECATION")
    private fun enterImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            )
    }

    private fun dismissSplash() {
        if (splashDismissed) return
        splashDismissed = true
        splashOverlay.animate()
            .alpha(0f)
            .setDuration(250L)
            .withEndAction { splashOverlay.visibility = View.GONE }
            .start()
    }

    override fun onResume() {
        super.onResume()
        webView.onResume()
    }

    override fun onPause() {
        webView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.destroy()
        super.onDestroy()
    }

    companion object {
        private const val PREFS_NAME = "adfreetv_prefs"
        private const val KEY_DISCLAIMER_ACCEPTED = "disclaimer_accepted"
        private const val TV_URL = "https://www.youtube.com/tv"
        private const val MOBILE_URL = "https://m.youtube.com"

        // Smart-TV user agent so YouTube serves the D-pad-friendly "leanback" UI.
        private const val TV_USER_AGENT =
            "Mozilla/5.0 (SMART-TV; Linux; Tizen 5.0) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) 69.0.3497.106.1/5.0 TV Safari/537.36"
    }
}
