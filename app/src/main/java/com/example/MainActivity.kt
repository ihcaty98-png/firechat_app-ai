package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.media3.common.util.UnstableApi
import com.example.core.resolvePrimaryUserEmail
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.data.repository.ByokVaultRepository
import com.example.data.repository.GeminiStudioRepository
import com.example.data.repository.StudioRepository
import com.example.media.BurmeseDubbingEngine
import com.example.media.Media3VideoStudioEngine
import com.example.media.VideoLinkDownloader
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainStudioScreen
import com.example.ui.theme.FirechatTheme
import com.example.ui.viewmodel.StudioViewModel
import com.example.voice.LiveVoiceController
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    private var incomingShareUri by mutableStateOf<String?>(null)
    private var incomingOAuthRedirectUri by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        try {
            if (FirebaseApp.getApps(this).isEmpty()) {
                FirebaseApp.initializeApp(this)
            }
        } catch (_: Exception) {
            // Do not block UI if Firebase default init fails offline
        }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            if (thread.name != "main") {
                android.util.Log.e("FirechatCrashGuard", "Absorbed uncaught background error on ${thread.name}", throwable)
            } else {
                previousHandler?.uncaughtException(thread, throwable)
            }
        }

        incomingShareUri = extractShareUriFromIntent(intent)
        incomingOAuthRedirectUri = extractOAuthRedirectUri(intent)

        enableEdgeToEdge()
        setContent {
            FirechatAppRoot(
                pendingShareUri = incomingShareUri,
                onShareUriConsumed = { incomingShareUri = null },
                pendingOAuthRedirectUri = incomingOAuthRedirectUri,
                onOAuthRedirectConsumed = { incomingOAuthRedirectUri = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractShareUriFromIntent(intent)?.let { uri ->
            incomingShareUri = uri
        }
        extractOAuthRedirectUri(intent)?.let { uri ->
            incomingOAuthRedirectUri = uri
        }
    }

    private fun extractShareUriFromIntent(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val uriStr = data.toString()
        return if (uriStr.contains("firechatai://share", ignoreCase = true) ||
            uriStr.contains("firechat.ai/m/", ignoreCase = true)
        ) uriStr else null
    }

    private fun extractOAuthRedirectUri(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val uriStr = data.toString()
        return if (uriStr.contains("oauth2redirect", ignoreCase = true)) uriStr else null
    }
}

@OptIn(UnstableApi::class)
@Composable
fun FirechatAppRoot(
    pendingShareUri: String? = null,
    onShareUriConsumed: () -> Unit = {},
    pendingOAuthRedirectUri: String? = null,
    onOAuthRedirectConsumed: () -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var authEpoch by remember { mutableStateOf(0) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        FirechatTheme {
            Surface(modifier = Modifier.fillMaxSize()) {
                AuthScreen(
                    onAuthSuccess = {
                        currentUser = Firebase.auth.currentUser
                        authEpoch++
                    }
                )
            }
        }
    } else {
        val ctx = LocalContext.current
        val uid = user.uid
        val displayName = user.displayName ?: "Ko"
        val resolvedEmail = remember(uid, authEpoch, user.email) {
            resolvePrimaryUserEmail(ctx, user)
        }
        val accountVmKey = "$uid:${resolvedEmail.lowercase()}"
        key(accountVmKey) {
            val viewModel: StudioViewModel = viewModel(
                key = accountVmKey,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        StudioViewModel(
                            currentUserId = uid,
                            currentUserEmail = resolvedEmail,
                            defaultDisplayName = displayName,
                            studioRepository = StudioRepository(db = db, appContext = app),
                            byokVault = ByokVaultRepository(app),
                            geminiRepo = GeminiStudioRepository(),
                            linkDownloader = VideoLinkDownloader(app),
                            dubbingEngine = BurmeseDubbingEngine(app),
                            videoEngine = Media3VideoStudioEngine(app),
                            voiceController = LiveVoiceController(app),
                            appContext = app
                        )
                    }
                }
            )

            LaunchedEffect(pendingShareUri) {
                val targetUri = pendingShareUri?.trim().orEmpty()
                if (targetUri.isNotBlank()) {
                    viewModel.openSharedMessageLink(targetUri)
                    onShareUriConsumed()
                }
            }

            LaunchedEffect(pendingOAuthRedirectUri) {
                val redirectUri = pendingOAuthRedirectUri?.trim().orEmpty()
                if (redirectUri.isNotBlank()) {
                    viewModel.handleGoogleOAuthRedirectUri(redirectUri)
                    onOAuthRedirectConsumed()
                }
            }

            val profileState by viewModel.userProfile.collectAsStateWithLifecycle()
            val themePref = ThemePreference.fromRaw(
                (profileState as? UiState.Success)?.data?.darkThemeMode
            )
            val isDark = when (themePref) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
            }

            FirechatTheme(darkTheme = isDark) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MainStudioScreen(
                        viewModel = viewModel,
                        onSignedOut = {
                            currentUser = Firebase.auth.currentUser
                        }
                    )
                }
            }
        }
    }
}
