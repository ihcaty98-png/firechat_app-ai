package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.BrowserSessionState
import com.example.data.model.detectManualCheckpointReason
import com.example.data.model.isAllowedBrowserUrl
import com.example.data.model.normalizeBrowserUrl
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldSuccess

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun EmbeddedBrowserPanel(
    state: BrowserSessionState,
    onUpdateState: (BrowserSessionState) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var urlDraft by remember(state.currentUrl) { mutableStateOf(state.currentUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    fun navigateTo(raw: String) {
        if (!isAllowedBrowserUrl(raw)) {
            onUpdateState(
                state.copy(
                    errorMessage = "Blocked unsafe URL scheme. Only http:// and https:// pages are allowed."
                )
            )
            return
        }
        val normalized = normalizeBrowserUrl(raw)
        urlDraft = normalized
        val checkpoint = detectManualCheckpointReason(normalized, "")
        onUpdateState(
            state.copy(
                currentUrl = normalized,
                isLoading = true,
                errorMessage = null,
                requiresManualCheckpoint = checkpoint != null,
                checkpointReason = checkpoint.orEmpty()
            )
        )
        webViewRef?.loadUrl(normalized)
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("embedded_browser_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Row 1: Spacious URL bar + Close
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        singleLine = true,
                        placeholder = { Text("https://...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (state.currentUrl.startsWith("https://")) EmeraldSuccess else AmberWarning,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { navigateTo(urlDraft) }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("browser_url_input")
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("browser_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close embedded browser")
                    }
                }
                // Row 2: Back / Forward / Reload / Page Title / Open External
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { webViewRef?.takeIf { it.canGoBack() }?.goBack() },
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Browser back")
                    }
                    IconButton(
                        onClick = { webViewRef?.takeIf { it.canGoForward() }?.goForward() },
                        modifier = Modifier.testTag("browser_forward_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Browser forward")
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.testTag("browser_reload_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reload page")
                    }
                    Text(
                        text = state.pageTitle.ifBlank { "Browser" },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = {
                            if (isAllowedBrowserUrl(state.currentUrl)) {
                                runCatching {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(normalizeBrowserUrl(state.currentUrl)))
                                    context.startActivity(intent)
                                }
                            }
                        },
                        modifier = Modifier.testTag("browser_open_external_button")
                    ) {
                        Icon(Icons.Rounded.OpenInBrowser, contentDescription = "Open in external browser")
                    }
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    progress = { (state.progress / 100f).coerceIn(0.05f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = state.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (state.requiresManualCheckpoint) {
                Surface(
                    color = AmberWarning.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, AmberWarning.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("browser_checkpoint_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = "Manual verification required",
                            tint = AmberWarning,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Manual Sign-In / Verification Checkpoint",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.checkpointReason.ifBlank {
                                    "Complete sign-in or CAPTCHA directly below. Passwords are never saved or auto-filled."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.javaScriptCanOpenWindowsAutomatically = false
                        settings.allowFileAccess = false
                        settings.allowContentAccess = false
                        settings.allowFileAccessFromFileURLs = false
                        settings.allowUniversalAccessFromFileURLs = false
                        @Suppress("DEPRECATION")
                        settings.saveFormData = false
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        settings.setSupportMultipleWindows(false)

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                onUpdateState(state.copy(progress = newProgress, isLoading = newProgress < 100))
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                val nextUrl = view?.url ?: state.currentUrl
                                val reason = detectManualCheckpointReason(nextUrl, title.orEmpty())
                                onUpdateState(
                                    state.copy(
                                        currentUrl = nextUrl,
                                        pageTitle = title.orEmpty().ifBlank { "Browser" },
                                        requiresManualCheckpoint = reason != null,
                                        checkpointReason = reason.orEmpty()
                                    )
                                )
                            }
                        }

                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): Boolean {
                                val target = request?.url?.toString().orEmpty()
                                if (!isAllowedBrowserUrl(target)) {
                                    onUpdateState(
                                        state.copy(
                                            errorMessage = "Blocked non-HTTP/HTTPS navigation ($target)."
                                        )
                                    )
                                    return true
                                }
                                return false
                            }

                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                val nextUrl = url ?: state.currentUrl
                                urlDraft = nextUrl
                                val reason = detectManualCheckpointReason(nextUrl, state.pageTitle)
                                onUpdateState(
                                    state.copy(
                                        currentUrl = nextUrl,
                                        isLoading = true,
                                        errorMessage = null,
                                        requiresManualCheckpoint = reason != null,
                                        checkpointReason = reason.orEmpty()
                                    )
                                )
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                val nextUrl = url ?: state.currentUrl
                                urlDraft = nextUrl
                                val title = view?.title.orEmpty().ifBlank { "Browser" }
                                val reason = detectManualCheckpointReason(nextUrl, title)
                                onUpdateState(
                                    state.copy(
                                        currentUrl = nextUrl,
                                        pageTitle = title,
                                        isLoading = false,
                                        progress = 100,
                                        requiresManualCheckpoint = reason != null,
                                        checkpointReason = reason.orEmpty()
                                    )
                                )
                            }
                        }

                        val startUrl = normalizeBrowserUrl(state.currentUrl)
                        if (isAllowedBrowserUrl(startUrl)) {
                            loadUrl(startUrl)
                        }
                        webViewRef = this
                    }
                },
                update = { wv ->
                    webViewRef = wv
                },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
        }
    }
}
