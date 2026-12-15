package com.torn.efficient.ui.browser

import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.torn.efficient.core.data.RefreshScope

/**
 * The single in-app browser destination: top bar, progress, one WebView.
 *
 * It is a *door*, not a browser: there is no address bar, no tabs, no PiP, and
 * the page is never read back. Every link inside Torn stays here; anything
 * else is handed to the system browser (plan §2/§14).
 */
@Composable
fun GameBrowserScreen(
    host: BrowserHost,
    onClose: (Set<RefreshScope>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val session = host.session

    // System back mirrors the top-bar button: page history first, then close.
    BackHandler {
        if (session.canGoBack) session.goBack()
        else host.close(onClose)
    }

    DisposableEffect(Unit) {
        onDispose { session.onDetached() }
    }

    var confirmLogOut by remember { mutableStateOf(false) }
    val title = session.title.ifBlank { host.target?.title ?: "Torn" }

    Surface(modifier = modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().imePadding()) {
            val closeAction = { host.close(onClose) }
            BrowserTopBar(
                title = title,
                canGoBack = session.canGoBack,
                onBack = { if (session.canGoBack) session.goBack() else closeAction() },
                onClose = closeAction,
                onReload = session::reload,
                onLogOut = { confirmLogOut = true },
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    factory = { ctx -> FrameLayout(ctx).also { session.attachTo(it) } },
                    modifier = Modifier.fillMaxSize(),
                )

                if (session.loading) {
                    LinearProgressIndicator(
                        progress = { session.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .align(Alignment.TopCenter),
                    )
                }

                session.error?.let { error ->
                    BrowserErrorCard(
                        error = error,
                        onRetry = session::reload,
                        onOpenInBrowser = session::openInBrowser,
                    )
                }
            }
        }
    }

    if (confirmLogOut) {
        AlertDialog(
            onDismissRequest = { confirmLogOut = false },
            title = { Text("Log out of Torn?") },
            text = {
                Text(
                    "This clears the Torn session stored in the app. You will need to log in " +
                        "again the next time you open a page."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLogOut = false
                        session.clearTornCookies()
                    },
                ) {
                    Text("Log out")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmLogOut = false }) { Text("Cancel") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserTopBar(
    title: String,
    canGoBack: Boolean,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onReload: () -> Unit,
    onLogOut: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }

    TopAppBar(
        title = {
            Text(
                text = title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        navigationIcon = {
            // The door's primary action: leave the browser, always one tap.
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close")
            }
        },
        actions = {
            // History back is secondary; it only appears when there is a page
            // to go back to, and never replaces the close button.
            if (canGoBack) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
            }
            IconButton(onClick = onReload) {
                Icon(Icons.Filled.Refresh, contentDescription = "Reload")
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Filled.MoreVert, contentDescription = "More options")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Reload") },
                        onClick = {
                            menuOpen = false
                            onReload()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Log out of Torn") },
                        onClick = {
                            menuOpen = false
                            onLogOut()
                        },
                    )
                }
            }
        },
    )
}

@Composable
private fun BoxScope.BrowserErrorCard(
    error: BrowserError,
    onRetry: () -> Unit,
    onOpenInBrowser: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .align(Alignment.Center)
            .padding(24.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = when (error) {
                    BrowserError.Offline -> "No connection"
                    is BrowserError.Http -> "Torn returned HTTP ${error.code}"
                    is BrowserError.Other -> "Could not load the page"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = when (error) {
                    BrowserError.Offline -> "Check your connection and try again."
                    is BrowserError.Http ->
                        "Torn's servers may be busy. Wait a moment and retry, " +
                            "or open this page in your browser."
                    is BrowserError.Other -> error.description ?: "Try again."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onRetry) { Text("Retry") }
            TextButton(onClick = onOpenInBrowser) { Text("Open in browser") }
        }
    }
}
