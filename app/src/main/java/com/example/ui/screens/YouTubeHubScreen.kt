package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.EmbeddedWebPlayer
import com.example.ui.theme.YouTubeRed

/**
 * Frameless, app-like YouTube & YouTube Music experience with true immersive fullscreen
 * toggle, internal back-history handling, and one-tap launch into the installed native app.
 */
@Composable
fun YouTubeHubScreen(
    isMusic: Boolean,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {},
    onSetFullscreen: (Boolean) -> Unit = {},
    onBackToDashboard: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val url = if (isMusic) "https://music.youtube.com" else "https://m.youtube.com"
    val title = if (isMusic) "YouTube Music" else "YouTube"
    val pkg = if (isMusic) "com.google.android.apps.youtube.music" else "com.google.android.youtube"
    val bgColor = if (isMusic) Color(0xFF030303) else Color(0xFF0F0F0F)

    var webGoBack by remember { mutableStateOf<(() -> Boolean)?>(null) }
    var webCurrentUrl by remember { mutableStateOf<(() -> String)?>(null) }

    val openNativeApp: () -> Unit = {
        val current = webCurrentUrl?.invoke()?.ifBlank { url } ?: url
        val targetUri = Uri.parse(current)
        val viewIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            setPackage(pkg)
        }
        val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(viewIntent)
        }.recoverCatching {
            if (launchIntent != null) {
                context.startActivity(launchIntent)
            } else {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, targetUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    // Back navigates inside YouTube feed/video history first, then exits fullscreen, then returns to cockpit
    BackHandler(enabled = true) {
        val handledInsideWeb = webGoBack?.invoke() == true
        if (!handledInsideWeb) {
            if (isFullscreen) {
                onSetFullscreen(false)
            } else {
                onBackToDashboard()
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .let {
                if (isFullscreen) {
                    it
                } else {
                    it
                }
            },
    ) {
        EmbeddedWebPlayer(
            url = url,
            title = title,
            showToolbar = false,
            framelessAppMode = true,
            backgroundColor = bgColor,
            externalPackageName = pkg,
            onHtmlFullscreenChanged = { entered -> onSetFullscreen(entered) },
            onWebControllerReady = { goBack, _, urlGetter ->
                webGoBack = goBack
                webCurrentUrl = urlGetter
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Subtle, unobtrusive floating app pill (no browser toolbar!)
        Surface(
            shape = CircleShape,
            color = Color(0xCC0D1117),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .let {
                    if (isFullscreen) {
                        it.windowInsetsPadding(WindowInsets.navigationBars)
                    } else {
                        it
                    }
                }
                .padding(end = 12.dp, bottom = 68.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.padding(horizontal = 4.dp),
            ) {
                if (isFullscreen) {
                    IconButton(
                        onClick = { onSetFullscreen(false) },
                        modifier = Modifier.testTag("yt_exit_fullscreen_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Tam ekrandan çık",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFullscreen,
                    modifier = Modifier.testTag("yt_fullscreen_toggle_btn"),
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (isFullscreen) "Tam ekrandan çık" else "Tam ekran",
                        tint = if (isFullscreen) YouTubeRed else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }

                IconButton(
                    onClick = openNativeApp,
                    modifier = Modifier.testTag("yt_open_native_app_btn"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "$title uygulamasında aç",
                        tint = YouTubeRed,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        // Tiny top-left back button only when in fullscreen so returning is always obvious
        if (isFullscreen) {
            Surface(
                shape = CircleShape,
                color = Color(0xBB0D1117),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(start = 10.dp, top = 8.dp),
            ) {
                IconButton(
                    onClick = { onSetFullscreen(false) },
                    modifier = Modifier.testTag("yt_fullscreen_top_exit"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Tam ekrandan çık",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
