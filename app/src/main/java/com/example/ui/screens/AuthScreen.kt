package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.attemptAutoSignIn
import com.example.core.onGoogleSignInClicked
import com.example.data.model.ByokSettings
import com.example.data.model.SharedAdminConfig
import com.example.data.repository.ByokVaultRepository
import com.example.ui.components.BrandLogoImage
import com.example.ui.components.StarburstFlameEmblem
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.io.File

@OptIn(UnstableApi::class)
@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vault = remember(context) { ByokVaultRepository(context) }
    val localSettings by vault.settingsFlow.collectAsStateWithLifecycle(initialValue = ByokSettings())

    var remoteVideoUrl by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val dbId = runCatching { context.getString(R.string.firestore_database_id) }.getOrNull()
        if (!dbId.isNullOrBlank()) {
            runCatching {
                val snap = FirebaseFirestore.getInstance(dbId)
                    .collection(SharedAdminConfig.CONFIG_COLLECTION)
                    .document(SharedAdminConfig.CONFIG_DOC_ID)
                    .get()
                    .await()
                val overrides = snap.get("defaultModelOverrides") as? Map<*, *>
                val fetched = overrides?.get(SharedAdminConfig.LOGIN_BG_VIDEO_URL_META) as? String
                if (!fetched.isNullOrBlank()) {
                    remoteVideoUrl = fetched.trim()
                }
            }
        }
    }

    val rawBgVideo = localSettings.sharedAdminConfig.loginBackgroundVideoUrl.trim()
        .ifBlank { remoteVideoUrl }
    val resolvedVideoUri = remember(rawBgVideo) {
        when {
            rawBgVideo.isBlank() -> null
            rawBgVideo.startsWith("http://", ignoreCase = true) ||
                rawBgVideo.startsWith("https://", ignoreCase = true) ||
                rawBgVideo.startsWith("content://", ignoreCase = true) ||
                rawBgVideo.startsWith("file://", ignoreCase = true) -> Uri.parse(rawBgVideo)
            else -> File(rawBgVideo).takeIf { it.exists() }?.let { Uri.fromFile(it) }
        }
    }

    var videoReady by remember(resolvedVideoUri) { mutableStateOf(false) }
    var videoFailed by remember(resolvedVideoUri) { mutableStateOf(false) }

    val bgExoPlayer = remember(resolvedVideoUri) {
        resolvedVideoUri?.let { uri ->
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(uri))
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
                playWhenReady = true
                prepare()
            }
        }
    }

    DisposableEffect(bgExoPlayer) {
        val player = bgExoPlayer
        if (player != null) {
            val listener = object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    videoReady = true
                    videoFailed = false
                }

                override fun onPlayerError(error: PlaybackException) {
                    videoFailed = true
                    videoReady = false
                }
            }
            player.addListener(listener)
            onDispose {
                player.removeListener(listener)
                player.release()
            }
        } else {
            onDispose { }
        }
    }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        if (bgExoPlayer != null && !videoFailed) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        keepScreenOn = false
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view ->
                    if (view.player !== bgExoPlayer) {
                        view.player = bgExoPlayer
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("login_background_video")
            )
        }

        // High-contrast dark editorial scrim so ✳, title, and button always stay legible
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = if (bgExoPlayer != null && videoReady && !videoFailed) {
                            listOf(
                                Color(0x99090B10),
                                Color(0xAA090B10),
                                Color(0xD6090B10)
                            )
                        } else {
                            listOf(
                                Color.Transparent,
                                Color.Transparent
                            )
                        }
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StarburstFlameEmblem(size = 72.dp)

                    Text(
                        text = "Firechat ai",
                        style = MaterialTheme.typography.displaySmall,
                        color = if (bgExoPlayer != null && videoReady && !videoFailed) {
                            Color.White
                        } else {
                            MaterialTheme.colorScheme.onBackground
                        },
                        textAlign = TextAlign.Center
                    )
                }

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess()
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.2.dp
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.95f),
                                modifier = Modifier.size(26.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    BrandLogoImage(
                                        resId = R.drawable.ic_brand_google,
                                        contentDescription = null,
                                        size = 18.dp,
                                        isCircular = true
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign in with Google",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
