package com.example.ui.components

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.StudioMonoFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream

enum class ArtifactMimeType(
    val mimeType: String,
    val displayLabel: String,
    val fileExtension: String
) {
    REACT("application/vnd.react", "React JSX", "jsx"),
    HTML("text/html", "HTML App", "html"),
    SVG("image/svg+xml", "SVG Vector", "svg"),
    MERMAID("application/vnd.mermaid", "Mermaid Diagram", "mmd"),
    MARKDOWN("text/markdown", "Markdown", "md"),
    TEXT("text/plain", "Code", "txt")
}

fun classifyArtifactMimeType(language: String, code: String): ArtifactMimeType {
    val normLang = language.trim().lowercase()
    return when {
        normLang == "mermaid" || normLang == "mmd" -> ArtifactMimeType.MERMAID
        normLang == "svg" || ((normLang.isBlank() || normLang == "xml") && code.contains("<svg", ignoreCase = true) && !code.contains("<html", ignoreCase = true)) -> ArtifactMimeType.SVG
        normLang in setOf("jsx", "tsx", "react") ||
            (normLang in setOf("js", "javascript", "ts", "typescript") &&
                (code.contains("React") || code.contains("export default") || Regex("""<[A-Za-z][A-Za-z0-9]*[\s>]""").containsMatchIn(code))) -> ArtifactMimeType.REACT
        normLang in setOf("html", "htm") ||
            code.contains("<!DOCTYPE html", ignoreCase = true) ||
            code.contains("<html", ignoreCase = true) -> ArtifactMimeType.HTML
        normLang in setOf("markdown", "md") -> ArtifactMimeType.MARKDOWN
        else -> ArtifactMimeType.TEXT
    }
}

fun buildArtifactPreviewHtml(
    mimeType: ArtifactMimeType,
    sourceCode: String,
    extraCss: String = "",
    extraJs: String = ""
): String? = when (mimeType) {
    ArtifactMimeType.HTML -> buildString {
        append(sourceCode)
        if (extraCss.isNotBlank()) append("\n<style>\n$extraCss\n</style>")
        if (extraJs.isNotBlank()) append("\n<script>\n$extraJs\n</script>")
    }
    ArtifactMimeType.SVG -> """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            * { box-sizing: border-box; }
            html, body { margin: 0; padding: 16px; min-height: 100vh; background: #141312; display: flex; align-items: center; justify-content: center; }
            svg { max-width: 100%; height: auto; }
          </style>
        </head>
        <body>$sourceCode</body>
        </html>
    """.trimIndent()
    ArtifactMimeType.MERMAID -> {
        val escaped = JSONObject.quote(sourceCode.trim())
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <script src="https://cdn.jsdelivr.net/npm/mermaid@11/dist/mermaid.min.js"></script>
          <style>
            * { box-sizing: border-box; }
            html, body { margin: 0; padding: 16px; min-height: 100vh; background: #141312; color: #EDEAE4; font-family: system-ui, sans-serif; display: flex; flex-direction: column; align-items: center; justify-content: center; }
            #diagram-wrap { width: 100%; overflow: auto; display: flex; justify-content: center; }
            #diagram-wrap svg { max-width: 100%; height: auto; }
            #err { color: #F87171; font-size: 13px; white-space: pre-wrap; margin-top: 12px; }
          </style>
        </head>
        <body>
          <div id="diagram-wrap"></div>
          <div id="err"></div>
          <script>
            (async function() {
              try {
                if (!window.mermaid) throw new Error("Mermaid renderer could not load offline.");
                mermaid.initialize({ startOnLoad: false, theme: 'dark', securityLevel: 'loose' });
                const def = $escaped;
                const { svg } = await mermaid.render('mermaidSvg_' + Date.now(), def);
                document.getElementById('diagram-wrap').innerHTML = svg;
              } catch (e) {
                document.getElementById('err').textContent = String(e && e.message ? e.message : e);
              }
            })();
          </script>
        </body>
        </html>
        """.trimIndent()
    }
    ArtifactMimeType.REACT -> {
        val cleanedCode = sourceCode
            .replace(Regex("""^\s*import\s+[\s\S]*?;\s*$""", RegexOption.MULTILINE), "")
            .replace(Regex("""^\s*import\s+.*?from\s+['"][^'"]+['"]\s*$""", RegexOption.MULTILINE), "")
            .replace("export default function ", "function ")
            .replace("export default class ", "class ")
            .replace(Regex("""export\s+default\s+([A-Za-z0-9_]+)\s*;?"""), "window.__ExportedApp = $1;")
        val jsonCode = JSONObject.quote(cleanedCode)
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <script src="https://cdn.tailwindcss.com"></script>
          <script src="https://unpkg.com/react@18/umd/react.production.min.js" crossorigin></script>
          <script src="https://unpkg.com/react-dom@18/umd/react-dom.production.min.js" crossorigin></script>
          <script src="https://unpkg.com/@babel/standalone/babel.min.js"></script>
          <style>
            * { box-sizing: border-box; }
            html, body { margin: 0; padding: 14px; min-height: 100vh; background: #141312; color: #F5F2EC; font-family: system-ui, sans-serif; }
            #err { color: #F87171; font-family: monospace; font-size: 12px; white-space: pre-wrap; padding: 10px; background: #221515; border-radius: 8px; display: none; }
          </style>
        </head>
        <body>
          <div id="root"></div>
          <pre id="err"></pre>
          <script>
            (function() {
              const showErr = (e) => {
                const el = document.getElementById('err');
                el.style.display = 'block';
                el.textContent = String(e && e.stack ? e.stack : e);
              };
              window.onerror = function(msg, url, line, col, err) { showErr(err || msg); };
              try {
                if (!window.React || !window.ReactDOM || !window.Babel) {
                  throw new Error("React/Babel CDN libraries are unavailable offline.");
                }
                const { useState, useEffect, useMemo, useRef, useCallback, Fragment } = React;
                const src = $jsonCode;
                const compiled = Babel.transform(src, { presets: ['react', 'typescript'], filename: 'Artifact.tsx' }).code;
                const fn = new Function('React', 'useState', 'useEffect', 'useMemo', 'useRef', 'useCallback', 'Fragment',
                  compiled + '\nreturn window.__ExportedApp || (typeof App !== "undefined" ? App : (typeof Main !== "undefined" ? Main : null));'
                );
                const Comp = fn(React, useState, useEffect, useMemo, useRef, useCallback, Fragment);
                if (!Comp) throw new Error("No React App/default component exported.");
                ReactDOM.createRoot(document.getElementById('root')).render(React.createElement(Comp));
              } catch (e) {
                showErr(e);
              }
            })();
          </script>
        </body>
        </html>
        """.trimIndent()
    }
    ArtifactMimeType.MARKDOWN -> {
        val escapedMd = JSONObject.quote(sourceCode)
        """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <style>
            * { box-sizing: border-box; }
            body { margin: 0; padding: 18px; background: #141312; color: #EDEAE4; font-family: system-ui, -apple-system, sans-serif; line-height: 1.6; }
            h1, h2, h3 { color: #FFFFFF; margin-top: 1.2em; margin-bottom: 0.4em; }
            pre { background: #1E1C1A; padding: 12px; border-radius: 10px; overflow-x: auto; font-family: monospace; font-size: 13px; }
            code { background: #262320; padding: 2px 5px; border-radius: 4px; color: #F59E0B; font-family: monospace; }
            blockquote { border-left: 3px solid #D97706; margin: 10px 0; padding-left: 12px; color: #C2BCB2; }
            a { color: #60A5FA; }
          </style>
        </head>
        <body>
          <div id="md"></div>
          <script>
            (function() {
              const esc = (s) => s.replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
              const lines = $escapedMd.split('\n');
              let out = '', inCode = false;
              for (const l of lines) {
                if (l.trim().startsWith('```')) {
                  out += inCode ? '</code></pre>' : '<pre><code>';
                  inCode = !inCode;
                  continue;
                }
                if (inCode) { out += esc(l) + '\n'; continue; }
                let h = esc(l)
                  .replace(/\*\*(.+?)\*\*/g, '<strong>$1</strong>')
                  .replace(/`([^`]+)`/g, '<code>$1</code>');
                if (/^###\s+/.test(l)) out += '<h3>' + h.replace(/^###\s+/, '') + '</h3>';
                else if (/^##\s+/.test(l)) out += '<h2>' + h.replace(/^##\s+/, '') + '</h2>';
                else if (/^#\s+/.test(l)) out += '<h1>' + h.replace(/^#\s+/, '') + '</h1>';
                else if (/^>\s+/.test(l)) out += '<blockquote>' + h.replace(/^&gt;\s+/, '') + '</blockquote>';
                else if (/^[-*]\s+/.test(l)) out += '<div>• ' + h.replace(/^[-*]\s+/, '') + '</div>';
                else if (l.trim() === '') out += '<br/>';
                else out += '<p>' + h + '</p>';
              }
              document.getElementById('md').innerHTML = out;
            })();
          </script>
        </body>
        </html>
        """.trimIndent()
    }
    ArtifactMimeType.TEXT -> null
}

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtifactSidePanel(
    artifact: ArtifactPayload,
    versions: List<ArtifactPayload>,
    isStreaming: Boolean = false,
    onSelectVersion: (ArtifactPayload) -> Unit,
    onCreateEditedVersion: (ArtifactPayload, String) -> Unit,
    onExportBytes: (fileName: String, mimeType: String, bytes: ByteArray) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mimeType = remember(artifact.language, artifact.sourceCode, artifact.mimeType) {
        ArtifactMimeType.entries.firstOrNull { it.mimeType == artifact.mimeType }
            ?: classifyArtifactMimeType(artifact.language, artifact.sourceCode)
    }
    val hasPreview = !artifact.previewHtml.isNullOrBlank()
    var selectedTab by remember(artifact.id, artifact.version, hasPreview) {
        mutableIntStateOf(if (hasPreview) 0 else 1)
    }
    var editedSource by remember(artifact.id, artifact.version) {
        mutableStateOf(artifact.sourceCode)
    }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var copied by remember { mutableStateOf(false) }
    var versionMenuExpanded by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    val safeBaseName = remember(artifact.title) {
        artifact.title.replace(Regex("[^A-Za-z0-9._\\-]"), "_").ifBlank { "firechat_artifact" }
    }
    val supportsSvgExport = mimeType in setOf(
        ArtifactMimeType.SVG,
        ArtifactMimeType.MERMAID,
        ArtifactMimeType.HTML,
        ArtifactMimeType.REACT
    )

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxSize()
            .testTag("artifact_side_panel")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header with Title, Type Badge, Version Switcher, Close
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BrandLogoImage(
                    resId = R.drawable.ic_brand_claude,
                    contentDescription = "Artifact",
                    size = 24.dp
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = artifact.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${mimeType.displayLabel} · v${artifact.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                if (versions.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { versionMenuExpanded = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("artifact_version_switcher")
                        ) {
                            Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("v${artifact.version}/${versions.size}", style = MaterialTheme.typography.labelSmall)
                        }
                        DropdownMenu(
                            expanded = versionMenuExpanded,
                            onDismissRequest = { versionMenuExpanded = false }
                        ) {
                            versions.forEach { ver ->
                                DropdownMenuItem(
                                    text = { Text("v${ver.version} · ${ver.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    onClick = {
                                        versionMenuExpanded = false
                                        onSelectVersion(ver)
                                    }
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("artifact_side_panel_close")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Artifact")
                }
            }

            // Action bar: Refresh, Copy, Download Source, Export SVG, Export PNG
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasPreview) {
                    OutlinedButton(
                        onClick = { reloadNonce++ },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reload", style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText(artifact.title, editedSource))
                        copied = true
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = if (copied) EmeraldSuccess else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (copied) "Copied" else "Copy",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                OutlinedButton(
                    onClick = {
                        onExportBytes(
                            "${safeBaseName}_v${artifact.version}.${mimeType.fileExtension}",
                            mimeType.mimeType,
                            editedSource.toByteArray(Charsets.UTF_8)
                        )
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Source", style = MaterialTheme.typography.labelSmall)
                }
                if (supportsSvgExport) {
                    OutlinedButton(
                        onClick = {
                            if (mimeType == ArtifactMimeType.SVG) {
                                onExportBytes(
                                    "${safeBaseName}_v${artifact.version}.svg",
                                    "image/svg+xml",
                                    editedSource.toByteArray(Charsets.UTF_8)
                                )
                            } else {
                                val wv = webViewRef ?: return@OutlinedButton
                                wv.evaluateJavascript(
                                    "(function(){var s=document.querySelector('svg');return s?s.outerHTML:'';})()"
                                ) { raw ->
                                    val unquoted = runCatching {
                                        org.json.JSONTokener(raw).nextValue()?.toString()
                                    }.getOrNull().orEmpty()
                                    if (unquoted.contains("<svg", ignoreCase = true)) {
                                        onExportBytes(
                                            "${safeBaseName}_v${artifact.version}.svg",
                                            "image/svg+xml",
                                            unquoted.toByteArray(Charsets.UTF_8)
                                        )
                                    }
                                }
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("export_artifact_svg")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("SVG", style = MaterialTheme.typography.labelSmall)
                    }
                }
                if (hasPreview) {
                    OutlinedButton(
                        onClick = {
                            val wv = webViewRef ?: return@OutlinedButton
                            if (wv.width <= 0 || wv.height <= 0) return@OutlinedButton
                            val bmp = Bitmap.createBitmap(wv.width, wv.height, Bitmap.Config.ARGB_8888)
                            val canvas = Canvas(bmp)
                            wv.draw(canvas)
                            scope.launch {
                                val bytes = withContext(Dispatchers.Default) {
                                    ByteArrayOutputStream().use { bos ->
                                        bmp.compress(Bitmap.CompressFormat.PNG, 100, bos)
                                        bmp.recycle()
                                        bos.toByteArray()
                                    }
                                }
                                onExportBytes("${safeBaseName}_v${artifact.version}.png", "image/png", bytes)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("export_artifact_png")
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("PNG", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            if (hasPreview) {
                PrimaryTabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("Preview")
                            }
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(Icons.Rounded.Code, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("Code")
                            }
                        }
                    )
                }
            } else {
                HorizontalDivider(thickness = 0.6.dp, color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
            }

            if (selectedTab == 0 && hasPreview && !artifact.previewHtml.isNullOrBlank()) {
                val htmlToRender = artifact.previewHtml
                val renderKey = "${artifact.id}_${artifact.version}_$reloadNonce"
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            setBackgroundColor(android.graphics.Color.parseColor("#141312"))
                            webViewClient = WebViewClient()
                            tag = renderKey
                            loadDataWithBaseURL("https://firechat.local/", htmlToRender, "text/html", "UTF-8", null)
                            webViewRef = this
                        }
                    },
                    update = { wv ->
                        webViewRef = wv
                        if (wv.tag != renderKey) {
                            wv.tag = renderKey
                            wv.loadDataWithBaseURL("https://firechat.local/", htmlToRender, "text/html", "UTF-8", null)
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("artifact_preview_webview")
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color(0xFF141312))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isStreaming) {
                        OutlinedTextField(
                            value = editedSource,
                            onValueChange = { editedSource = it },
                            textStyle = TextStyle(
                                fontFamily = StudioMonoFamily,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = Color(0xFFEDEAE4)
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .testTag("artifact_code_editor")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { editedSource = artifact.sourceCode },
                                enabled = editedSource != artifact.sourceCode
                            ) {
                                Text("Revert")
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onCreateEditedVersion(artifact, editedSource)
                                    if (hasPreview) selectedTab = 0
                                },
                                enabled = editedSource.isNotBlank() && editedSource != artifact.sourceCode,
                                modifier = Modifier.testTag("artifact_apply_changes")
                            ) {
                                Text("Apply Changes (New Version)")
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .horizontalScroll(rememberScrollState())
                        ) {
                            Text(
                                text = artifact.sourceCode,
                                fontFamily = StudioMonoFamily,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp,
                                color = Color(0xFFEDEAE4)
                            )
                        }
                    }
                }
            }
        }
    }
}
