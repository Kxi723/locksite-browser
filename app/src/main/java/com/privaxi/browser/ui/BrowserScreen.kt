package com.privaxi.browser.ui

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.privaxi.browser.browser.DomainLockHelper
import com.privaxi.browser.browser.DownloadHelper
import com.privaxi.browser.browser.PendingDownload
import com.privaxi.browser.browser.PrivaWebChromeClient
import com.privaxi.browser.browser.PrivaWebViewClient
import com.privaxi.browser.data.Bookmark
import com.privaxi.browser.data.BookmarkRepository
import com.privaxi.browser.ui.theme.PrivaDarkBackground
import com.privaxi.browser.ui.theme.PrivaDarkSurface
import com.privaxi.browser.ui.theme.PrivaDarkSurfaceVariant
import com.privaxi.browser.ui.theme.PrivaLockGreen
import com.privaxi.browser.ui.theme.PrivaPrimary
import com.privaxi.browser.ui.theme.PrivaStarAmber
import com.privaxi.browser.ui.theme.PrivaTextPrimary
import com.privaxi.browser.ui.theme.PrivaTextSecondary
import kotlinx.coroutines.launch

private const val DEFAULT_HOME_URL = "https://www.google.com"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    onRegisterWebView: (WebView?) -> Unit,
    onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    onExitFullscreen: () -> Unit
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val bookmarkRepository = remember { BookmarkRepository(context) }
    var bookmarks by remember { mutableStateOf(bookmarkRepository.getAll()) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var pendingDownload by remember { mutableStateOf<PendingDownload?>(null) }

    var currentUrl by remember { mutableStateOf(DEFAULT_HOME_URL) }
    var showUrlPopup by remember { mutableStateOf(false) }
    var urlEditorValue by remember {
        mutableStateOf(TextFieldValue(DEFAULT_HOME_URL, TextRange(0, DEFAULT_HOME_URL.length)))
    }
    var pageTitle by remember { mutableStateOf("PrivaXI") }
    var isLoading by remember { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }

    // Redirect lock toggle: default OFF as requested
    var isRedirectLockEnabled by remember { mutableStateOf(false) }
    var lockedDomain by remember { mutableStateOf<String?>(null) }

    val latestLockEnabled by rememberUpdatedState(isRedirectLockEnabled)
    val latestLockedDomain by rememberUpdatedState(lockedDomain)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
        }
    }

    fun openUrlPopup() {
        urlEditorValue = TextFieldValue(
            text = currentUrl,
            selection = TextRange(0, currentUrl.length)
        )
        showUrlPopup = true
    }

    fun closeUrlPopup() {
        focusManager.clearFocus()
        showUrlPopup = false
    }

    fun navigateTo(rawInput: String) {
        val targetUrl = DomainLockHelper.normalizeUrl(rawInput)
        currentUrl = targetUrl
        if (isRedirectLockEnabled) {
            lockedDomain = DomainLockHelper.extractRegistrableDomain(targetUrl)
        }
        closeUrlPopup()
        webViewRef?.loadUrl(targetUrl)
    }

    fun toggleRedirectLock() {
        if (isRedirectLockEnabled) {
            isRedirectLockEnabled = false
            lockedDomain = null
        } else {
            val domain = DomainLockHelper.extractRegistrableDomain(currentUrl)
            if (domain.isNullOrBlank()) {
                showMessage("当前页面没有可锁定的域名")
            } else {
                isRedirectLockEnabled = true
                lockedDomain = domain
            }
        }
    }

    val isCurrentBookmarked = remember(bookmarks, currentUrl) {
        bookmarks.any { it.url.equals(currentUrl.trim(), ignoreCase = true) }
    }

    fun toggleBookmarkCurrent() {
        if (currentUrl.isBlank() || currentUrl == "about:blank") return
        if (isCurrentBookmarked) {
            bookmarks = bookmarkRepository.removeByUrl(currentUrl)
            showMessage("已取消收藏")
        } else {
            bookmarks = bookmarkRepository.add(title = pageTitle, url = currentUrl)
            showMessage("已收藏当前网址")
        }
    }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                useWideViewPort = true
                loadWithOverviewMode = true
                builtInZoomControls = true
                displayZoomControls = false
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = true
                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                setSupportMultipleWindows(true)
                javaScriptCanOpenWindowsAutomatically = false
                // Strip "; wv" token so video players treat this as a standard mobile browser
                userAgentString = userAgentString.replace("; wv", "")
            }
            CookieManager.getInstance().setAcceptCookie(true)
            CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

            webViewClient = PrivaWebViewClient(
                isRedirectLockEnabled = { latestLockEnabled },
                getLockedDomain = { latestLockedDomain },
                onUrlChanged = { newUrl -> currentUrl = newUrl },
                onLoadingChanged = { loading -> isLoading = loading },
                onNavigationStateChanged = { back, forward ->
                    canGoBack = back
                    canGoForward = forward
                },
                onBlockedRedirect = { target ->
                    showMessage("已拦截跳转: $target")
                }
            )

            webChromeClient = PrivaWebChromeClient(
                isRedirectLockEnabled = { latestLockEnabled },
                getLockedDomain = { latestLockedDomain },
                onProgressChangedCallback = { progress -> loadProgress = progress },
                onTitleChangedCallback = { title -> pageTitle = title },
                onBlockedRedirect = { target ->
                    showMessage("已拦截广告弹窗: $target")
                },
                onEnterFullscreen = onEnterFullscreen,
                onExitFullscreen = onExitFullscreen
            )

            setDownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
                if (latestLockEnabled &&
                    !DomainLockHelper.isAllowedByLock(url, latestLockedDomain)
                ) {
                    showMessage("已拦截外部下载: ${DomainLockHelper.formatBlockedTarget(url)}")
                    return@setDownloadListener
                }
                pendingDownload = DownloadHelper.createPendingDownload(
                    url = url,
                    userAgent = userAgent,
                    contentDisposition = contentDisposition,
                    mimeType = mimeType,
                    contentLength = contentLength
                )
            }

            loadUrl(DEFAULT_HOME_URL)
        }
    }

    DisposableEffect(webView) {
        webViewRef = webView
        onRegisterWebView(webView)
        onDispose {
            onRegisterWebView(null)
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = PrivaDarkBackground,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = PrivaDarkSurfaceVariant,
                        contentColor = PrivaTextPrimary,
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            topBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrivaDarkSurface)
                        .statusBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Back & Forward moved to top-left
                        IconButton(
                            onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "后退",
                                tint = if (canGoBack) PrivaTextPrimary else PrivaTextSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        IconButton(
                            onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = "前进",
                                tint = if (canGoForward) PrivaTextPrimary else PrivaTextSecondary.copy(alpha = 0.35f),
                                modifier = Modifier.size(21.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Compact shortened URL display pill; tap to open long URL popup
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = PrivaDarkSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { openUrlPopup() }
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = currentUrl,
                                    color = PrivaTextPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Bookmarks list moved to top-right
                        IconButton(
                            onClick = { showBookmarksSheet = true },
                            modifier = Modifier.size(38.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bookmarks,
                                contentDescription = "收藏记录",
                                tint = PrivaTextPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    if (isLoading && loadProgress in 1..99) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp),
                            color = PrivaPrimary,
                            trackColor = Color.Transparent
                        )
                    } else {
                        HorizontalDivider(color = PrivaDarkSurfaceVariant, thickness = 0.5.dp)
                    }
                }
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PrivaDarkSurface)
                        .navigationBarsPadding()
                ) {
                    // Active Lock Status Banner right above the bottom bar
                    AnimatedVisibility(visible = isRedirectLockEnabled && !lockedDomain.isNullOrBlank()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PrivaLockGreen.copy(alpha = 0.14f))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = PrivaLockGreen,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "已锁定 ${lockedDomain.orEmpty()} · 拦截外部跳转与弹窗",
                                color = PrivaLockGreen,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "解锁",
                                color = PrivaLockGreen,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { toggleRedirectLock() }
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = PrivaDarkSurfaceVariant, thickness = 0.5.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Reload / Stop
                        IconButton(
                            onClick = {
                                if (isLoading) webViewRef?.stopLoading()
                                else webViewRef?.reload()
                            }
                        ) {
                            Icon(
                                imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                contentDescription = if (isLoading) "停止加载" else "刷新",
                                tint = PrivaTextPrimary
                            )
                        }

                        // Manual Redirect Lock Toggle Button moved to bottom bar
                        val lockBg = if (isRedirectLockEnabled) {
                            PrivaLockGreen.copy(alpha = 0.22f)
                        } else {
                            PrivaDarkSurfaceVariant
                        }
                        val lockTint = if (isRedirectLockEnabled) PrivaLockGreen else PrivaTextPrimary

                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = lockBg,
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .clickable { toggleRedirectLock() }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isRedirectLockEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                    contentDescription = "限制跳转开关",
                                    tint = lockTint,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isRedirectLockEnabled) "防跳已开启" else "防跳开关",
                                    color = lockTint,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        // Star / Bookmark current URL
                        IconButton(onClick = { toggleBookmarkCurrent() }) {
                            Icon(
                                imageVector = if (isCurrentBookmarked) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "收藏当前网址",
                                tint = if (isCurrentBookmarked) PrivaStarAmber else PrivaTextPrimary
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Expanded long URL display & edit popup overlay when clicking the top URL bar
        AnimatedVisibility(
            visible = showUrlPopup,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ExpandedUrlOverlay(
                value = urlEditorValue,
                onValueChange = { urlEditorValue = it },
                onClear = { urlEditorValue = TextFieldValue("") },
                onGo = { navigateTo(urlEditorValue.text) },
                onDismiss = { closeUrlPopup() }
            )
        }
    }

    if (showBookmarksSheet) {
        BookmarksSheet(
            bookmarks = bookmarks,
            onDismiss = { showBookmarksSheet = false },
            onSelectBookmark = { bookmark: Bookmark ->
                showBookmarksSheet = false
                navigateTo(bookmark.url)
            },
            onDeleteBookmark = { bookmark ->
                bookmarks = bookmarkRepository.removeById(bookmark.id)
                showMessage("已删除收藏")
            },
            onAddManualBookmark = { title, url ->
                bookmarks = bookmarkRepository.add(title = title, url = url)
                showMessage("已添加收藏")
            }
        )
    }

    pendingDownload?.let { download ->
        var editableFileName by remember(download) { mutableStateOf(download.fileName) }

        AlertDialog(
            onDismissRequest = { pendingDownload = null },
            containerColor = PrivaDarkSurface,
            title = {
                Text(
                    text = "确认下载文件",
                    color = PrivaTextPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = editableFileName,
                        onValueChange = { editableFileName = it },
                        label = { Text("文件名（可修改后缀）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "大小：${DownloadHelper.formatFileSize(download.contentLength)}",
                        color = PrivaTextSecondary,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "来源：${download.url}",
                        color = PrivaTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editableFileName.isNotBlank(),
                    onClick = {
                        val finalName = DownloadHelper.sanitizeFileName(editableFileName)
                        val result = DownloadHelper.enqueueDownload(context, download, finalName)
                        pendingDownload = null
                        result.onSuccess {
                            showMessage("已开始下载: $finalName")
                        }.onFailure { err ->
                            showMessage("下载失败: ${err.message ?: "未知错误"}")
                        }
                    }
                ) {
                    Text("下载", color = PrivaPrimary, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDownload = null }) {
                    Text("取消", color = PrivaTextSecondary)
                }
            }
        )
    }
}

@Composable
private fun ExpandedUrlOverlay(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    onClear: () -> Unit,
    onGo: () -> Unit,
    onDismiss: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.6f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() },
                onClick = onDismiss
            )
    ) {
        Surface(
            color = PrivaDarkSurface,
            shape = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "网址",
                        color = PrivaTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = PrivaTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Wide multi-line URL display & editing area
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PrivaDarkSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        BasicTextField(
                            value = value,
                            onValueChange = onValueChange,
                            maxLines = 4,
                            textStyle = TextStyle(
                                color = PrivaTextPrimary,
                                fontSize = 15.sp,
                                lineHeight = 21.sp
                            ),
                            cursorBrush = SolidColor(PrivaPrimary),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Go
                            ),
                            keyboardActions = KeyboardActions(
                                onGo = { onGo() }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester),
                            decorationBox = { innerTextField ->
                                if (value.text.isEmpty()) {
                                    Text(
                                        text = "输入网址或搜索内容",
                                        color = PrivaTextSecondary,
                                        fontSize = 15.sp
                                    )
                                }
                                innerTextField()
                            }
                        )

                        if (value.text.isNotEmpty()) {
                            IconButton(
                                onClick = onClear,
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "清空",
                                    tint = PrivaTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消", color = PrivaTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onGo,
                        enabled = value.text.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = PrivaPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("前往", color = Color.White)
                    }
                }
            }
        }
    }
}
