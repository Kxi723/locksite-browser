package com.privaxi.browser.browser

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Message
import android.view.View
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class PrivaWebViewClient(
    private val isRedirectLockEnabled: () -> Boolean,
    private val getLockedDomain: () -> String?,
    private val onUrlChanged: (String) -> Unit,
    private val onLoadingChanged: (Boolean) -> Unit,
    private val onNavigationStateChanged: (canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    private val onBlockedRedirect: (String) -> Unit
) : WebViewClient() {

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val url = request?.url?.toString() ?: return false
        val isMainFrame = request.isForMainFrame
        val lockEnabled = isRedirectLockEnabled()
        val lockedDomain = getLockedDomain()

        if (DomainLockHelper.isExternalAppScheme(url)) {
            if (lockEnabled) {
                onBlockedRedirect(DomainLockHelper.formatBlockedTarget(url))
                return true
            }
            // Even when unlocked, handle external app schemes safely without crashing WebView
            val context = view?.context ?: return true
            return try {
                val intent = if (url.startsWith("intent://", ignoreCase = true)) {
                    Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
                } else {
                    Intent(Intent.ACTION_VIEW, Uri.parse(url))
                }
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                } else {
                    onBlockedRedirect(DomainLockHelper.formatBlockedTarget(url))
                }
                true
            } catch (_: Exception) {
                onBlockedRedirect(DomainLockHelper.formatBlockedTarget(url))
                true
            }
        }

        if (lockEnabled && isMainFrame && !DomainLockHelper.isAllowedByLock(url, lockedDomain)) {
            onBlockedRedirect(DomainLockHelper.formatBlockedTarget(url))
            return true
        }

        return false
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        onLoadingChanged(true)
        if (!url.isNullOrBlank()) {
            onUrlChanged(url)
        }
        view?.let { onNavigationStateChanged(it.canGoBack(), it.canGoForward()) }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        onLoadingChanged(false)
        if (!url.isNullOrBlank()) {
            onUrlChanged(url)
        }
        view?.let { onNavigationStateChanged(it.canGoBack(), it.canGoForward()) }
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        if (!url.isNullOrBlank()) {
            onUrlChanged(url)
        }
        view?.let { onNavigationStateChanged(it.canGoBack(), it.canGoForward()) }
    }
}

class PrivaWebChromeClient(
    private val isRedirectLockEnabled: () -> Boolean,
    private val getLockedDomain: () -> String?,
    private val onProgressChangedCallback: (Int) -> Unit,
    private val onTitleChangedCallback: (String) -> Unit,
    private val onBlockedRedirect: (String) -> Unit,
    private val onEnterFullscreen: (View, CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit
) : WebChromeClient() {

    override fun onProgressChanged(view: WebView?, newProgress: Int) {
        super.onProgressChanged(view, newProgress)
        onProgressChangedCallback(newProgress)
    }

    override fun onReceivedTitle(view: WebView?, title: String?) {
        super.onReceivedTitle(view, title)
        if (!title.isNullOrBlank()) {
            onTitleChangedCallback(title)
        }
    }

    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
        if (view != null && callback != null) {
            onEnterFullscreen(view, callback)
        } else {
            super.onShowCustomView(view, callback)
        }
    }

    override fun onHideCustomView() {
        onExitFullscreen()
        super.onHideCustomView()
    }

    override fun onCreateWindow(
        view: WebView?,
        isDialog: Boolean,
        isUserGesture: Boolean,
        resultMsg: Message?
    ): Boolean {
        val parentWebView = view ?: return false
        val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false

        // Inspect popup target URL in a disposable WebView so we can allow same-domain
        // links in the main WebView while blocking external ad popups / app launches.
        val tempWebView = WebView(parentWebView.context)
        tempWebView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                temp: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUrl = request?.url?.toString()
                handlePopupTarget(parentWebView, targetUrl)
                tempWebView.destroy()
                return true
            }

            override fun onPageStarted(temp: WebView?, url: String?, favicon: Bitmap?) {
                handlePopupTarget(parentWebView, url)
                tempWebView.stopLoading()
                tempWebView.destroy()
            }
        }
        transport.webView = tempWebView
        resultMsg.sendToTarget()
        return true
    }

    private fun handlePopupTarget(parentWebView: WebView, targetUrl: String?) {
        if (targetUrl.isNullOrBlank()) return
        val lockEnabled = isRedirectLockEnabled()
        val lockedDomain = getLockedDomain()

        if (lockEnabled) {
            if (DomainLockHelper.isExternalAppScheme(targetUrl) ||
                !DomainLockHelper.isAllowedByLock(targetUrl, lockedDomain)
            ) {
                onBlockedRedirect(DomainLockHelper.formatBlockedTarget(targetUrl))
                return
            }
        }

        if (!DomainLockHelper.isExternalAppScheme(targetUrl)) {
            parentWebView.loadUrl(targetUrl)
        } else {
            onBlockedRedirect(DomainLockHelper.formatBlockedTarget(targetUrl))
        }
    }
}
