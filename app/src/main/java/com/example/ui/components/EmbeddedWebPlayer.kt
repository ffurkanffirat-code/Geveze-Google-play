package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedWebPlayer(
    url: String,
    title: String,
    showToolbar: Boolean = true,
    framelessAppMode: Boolean = false,
    backgroundColor: Color = MaterialTheme.colorScheme.surface,
    externalPackageName: String? = null,
    onHtmlFullscreenChanged: ((Boolean) -> Unit)? = null,
    onWebControllerReady: ((goBack: () -> Boolean, reload: () -> Unit, currentUrl: () -> String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var currentUrl by remember { mutableStateOf(url) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    LaunchedEffect(url) {
        if (webViewRef != null && currentUrl != url) {
            currentUrl = url
            webViewRef?.loadUrl(url)
        }
    }

    LaunchedEffect(webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        onWebControllerReady?.invoke(
            {
                if (customFullscreenView != null) {
                    customViewCallback?.onCustomViewHidden()
                    customFullscreenView = null
                    customViewCallback = null
                    onHtmlFullscreenChanged?.invoke(false)
                    true
                } else if (wv.canGoBack()) {
                    wv.goBack()
                    true
                } else {
                    false
                }
            },
            { wv.reload() },
            { currentUrl.ifBlank { url } },
        )
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webViewRef?.onPause()
                Lifecycle.Event.ON_RESUME -> webViewRef?.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (customFullscreenView != null) {
                onHtmlFullscreenChanged?.invoke(false)
            }
            customViewCallback?.onCustomViewHidden()
            customFullscreenView = null
            customViewCallback = null
            webViewRef?.apply {
                onPause()
                stopLoading()
                loadUrl("about:blank")
                removeAllViews()
                destroy()
            }
            webViewRef = null
        }
    }

    Surface(
        modifier = modifier,
        shape = if (framelessAppMode) RoundedCornerShape(0.dp) else RoundedCornerShape(20.dp),
        color = backgroundColor,
        border = if (framelessAppMode) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (showToolbar && !framelessAppMode && customFullscreenView == null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() },
                            enabled = canGoBack,
                            modifier = Modifier.testTag("web_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Geri",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoBack) 1f else 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() },
                            enabled = canGoForward,
                            modifier = Modifier.testTag("web_forward_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = "İleri",
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (canGoForward) 1f else 0.35f),
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.loadUrl(url) },
                            modifier = Modifier.testTag("web_home_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Home,
                                contentDescription = "Ana Sayfa",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        IconButton(
                            onClick = { webViewRef?.reload() },
                            modifier = Modifier.testTag("web_reload_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Yenile",
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp),
                    )

                    TextButton(
                        onClick = {
                            val targetUri = Uri.parse(currentUrl.ifBlank { url })
                            val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                if (!externalPackageName.isNullOrBlank()) {
                                    setPackage(externalPackageName)
                                }
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, targetUri)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("web_open_external_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                            contentDescription = stringResource(R.string.open_in_app),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = " Aç",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                        )
                    }
                }
            }

            if (isLoading && progress in 1..99 && customFullscreenView == null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            setBackgroundColor(android.graphics.Color.rgb(12, 12, 12))
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = false
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                userAgentString =
                                    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, startedUrl: String?, favicon: Bitmap?) {
                                    isLoading = true
                                    startedUrl?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, finishedUrl: String?) {
                                    isLoading = false
                                    finishedUrl?.let { currentUrl = it }
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    if (framelessAppMode) {
                                        view?.evaluateJavascript(
                                            """
                                            (function() {
                                              var st = document.getElementById('ym-app-style');
                                              if (!st) {
                                                st = document.createElement('style');
                                                st.id = 'ym-app-style';
                                                st.textContent = 'html, body { overscroll-behavior: none; -webkit-tap-highlight-color: transparent; background: #0C0C0C !important; } ytm-upsell-dialog-renderer, .upsell-dialog, ytmusic-mealbar-promo-renderer, .open-in-app-banner { display: none !important; }';
                                                document.head && document.head.appendChild(st);
                                              }
                                            })();
                                            """.trimIndent(),
                                            null,
                                        )
                                    }
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val scheme = request?.url?.scheme?.lowercase() ?: return false
                                    return scheme != "http" && scheme != "https"
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    progress = newProgress
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (view == null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    customViewCallback?.onCustomViewHidden()
                                    customFullscreenView = view
                                    customViewCallback = callback
                                    onHtmlFullscreenChanged?.invoke(true)
                                }

                                override fun onHideCustomView() {
                                    customFullscreenView = null
                                    customViewCallback?.onCustomViewHidden()
                                    customViewCallback = null
                                    onHtmlFullscreenChanged?.invoke(false)
                                }
                            }
                            loadUrl(url)
                            webViewRef = this
                        }
                    },
                )

                val fsView = customFullscreenView
                if (fsView != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize().background(Color.Black),
                        factory = { ctx ->
                            FrameLayout(ctx).apply {
                                (fsView.parent as? ViewGroup)?.removeView(fsView)
                                addView(
                                    fsView,
                                    FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                    ),
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}
