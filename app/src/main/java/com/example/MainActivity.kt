package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.LifeLoopAiService
import com.example.auth.AuthScreen
import com.example.data.LifeLoopRepository
import com.example.data.ThemePreferences
import com.example.data.ThemePreferencesStore
import com.example.data.configureAppCheck
import com.example.ui.navigation.LifeLoopShell
import com.example.ui.theme.LifeLoopTheme
import com.example.viewmodel.LifeLoopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    private var incomingIntent by mutableStateOf<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before setContent, ViewModels, or Firebase calls
        configureAppCheck(this, intent)
        incomingIntent = intent
        enableEdgeToEdge()

        setContent {
            LifeLoopAppRoot(
                pendingIntent = incomingIntent,
                onIntentConsumed = { incomingIntent = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingIntent = intent
    }
}

@Composable
private fun LifeLoopAppRoot(
    pendingIntent: Intent?,
    onIntentConsumed: () -> Unit
) {
    val context = LocalContext.current
    val themeStore = remember(context) { ThemePreferencesStore(context) }
    val initialSyncTheme = remember(themeStore) { themeStore.getCachedThemeSync() }
    val cachedTheme by themeStore.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = initialSyncTheme
    )

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        LifeLoopTheme(
            themeId = cachedTheme.themeId,
            themeMode = cachedTheme.themeMode,
            reducedMotion = cachedTheme.reducedMotion
        ) {
            AuthScreen(
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: LifeLoopViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        LifeLoopViewModel(
                            repository = LifeLoopRepository(db),
                            aiService = LifeLoopAiService(),
                            themeStore = ThemePreferencesStore(app),
                            currentUserId = uid,
                            userDisplayName = user.displayName,
                            userEmail = user.email,
                            appContext = app.applicationContext
                        )
                    }
                }
            )

            LaunchedEffect(pendingIntent, uid) {
                if (pendingIntent != null) {
                    viewModel.handleIncomingIntent(pendingIntent)
                    onIntentConsumed()
                }
            }

            val activeTheme by viewModel.activeTheme.collectAsStateWithLifecycle()
            LifeLoopTheme(
                themeId = activeTheme.themeId,
                themeMode = activeTheme.themeMode,
                reducedMotion = activeTheme.reducedMotion
            ) {
                LifeLoopShell(viewModel = viewModel)
            }
        }
    }
}
