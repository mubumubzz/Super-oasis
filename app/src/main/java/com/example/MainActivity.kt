package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.cloud.CloudSyncController
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.ShopAccessState
import com.example.local.LocalSalonStore
import com.example.notifications.TurnNotificationHelper
import com.example.ui.CloudPendingScreen
import com.example.ui.CloudSignInScreen
import com.example.ui.LocalLoginScreen
import com.example.ui.SalonAppShell
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.SalonTurnTheme
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private fun isFirebaseConfigured(context: Context): Boolean = try {
    FirebaseApp.getApps(context).isNotEmpty()
} catch (_: Throwable) {
    false
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TurnNotificationHelper.ensureChannel(this)

        setContent {
            val store = remember { LocalSalonStore(applicationContext) }
            val config by store.config.collectAsStateWithLifecycle()
            val accounts by store.accounts.collectAsStateWithLifecycle()
            val currentUser by store.currentUser.collectAsStateWithLifecycle()
            val savedLoginUser by store.savedLoginUser.collectAsStateWithLifecycle()
            val biometricEnabled by store.biometricEnabled.collectAsStateWithLifecycle()
            val rememberLoginEnabled by store.rememberLoginEnabled.collectAsStateWithLifecycle()
            val isMl = config.language != "en"

            val scope = rememberCoroutineScope()
            val firebaseReady = remember { isFirebaseConfigured(applicationContext) }
            val credentialManager = remember { CredentialManager.create(this) }
            var firebaseUser by remember {
                mutableStateOf(
                    if (firebaseReady) {
                        try { Firebase.auth.currentUser } catch (_: Throwable) { null }
                    } else {
                        null
                    }
                )
            }
            var triedAutoSignIn by remember { mutableStateOf(false) }

            DisposableEffect(firebaseReady) {
                if (!firebaseReady) {
                    onDispose { }
                } else {
                    val listener = FirebaseAuth.AuthStateListener { auth ->
                        firebaseUser = auth.currentUser
                    }
                    Firebase.auth.addAuthStateListener(listener)
                    onDispose {
                        Firebase.auth.removeAuthStateListener(listener)
                    }
                }
            }

            LaunchedEffect(firebaseReady) {
                if (firebaseReady && firebaseUser == null && !triedAutoSignIn) {
                    triedAutoSignIn = true
                    GoogleAuthHelper.attemptAutoSignIn(
                        context = this@MainActivity,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            firebaseUser = try { Firebase.auth.currentUser } catch (_: Throwable) { null }
                        },
                        onUnauthenticated = { /* Interactive Google Sign-In screen shown */ },
                        scope = scope
                    )
                }
            }

            var hasNotifPermission by remember {
                mutableStateOf(
                    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(
                            this,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                )
            }
            val notifLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotifPermission = granted
            }

            SalonTurnTheme(
                darkTheme = config.darkTheme,
                isMalayalam = isMl
            ) {
                val fbUser = firebaseUser
                val renderLocalApp: @Composable (
                    cloudController: CloudSyncController?,
                    connectedEmail: String,
                    onSignOutCloud: () -> Unit
                ) -> Unit = { controller, email, signOutCloud ->
                    val user = currentUser
                    if (user == null) {
                        LocalLoginScreen(
                            salonName = config.salonName,
                            language = config.language,
                            accounts = accounts,
                            savedAccount = savedLoginUser,
                            biometricEnabled = biometricEnabled,
                            rememberLoginDefault = rememberLoginEnabled,
                            onToggleLanguage = { store.toggleLanguage() },
                            onLogin = { username, password, remember ->
                                store.login(username, password, remember)
                            },
                            onUnlockSaved = { store.unlockWithSavedLogin() },
                            onForgetSaved = { store.clearSavedLogin() }
                        )
                    } else {
                        SalonAppShell(
                            store = store,
                            currentUser = user,
                            showNotifBanner = !hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
                            onRequestNotifPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onLogout = { store.logout() },
                            cloudController = controller,
                            connectedEmail = email,
                            onSignOutCloud = signOutCloud
                        )
                    }
                }

                if (!firebaseReady) {
                    renderLocalApp(null, "", {})
                } else if (fbUser == null) {
                    CloudSignInScreen(
                        salonName = config.salonName,
                        isMl = isMl,
                        onToggleLanguage = { store.toggleLanguage() },
                        onAuthSuccess = {
                            firebaseUser = try { Firebase.auth.currentUser } catch (_: Throwable) { null }
                        }
                    )
                } else {
                    val uid = fbUser.uid
                    key(uid) {
                        val cloudController = remember(uid) { CloudSyncController(applicationContext, store) }
                        val accessState by cloudController.accessState.collectAsStateWithLifecycle()

                        DisposableEffect(uid) {
                            cloudController.connectAndStartSync()
                            onDispose { cloudController.dispose() }
                        }

                        val performCloudSignOut: () -> Unit = {
                            GoogleAuthHelper.signOut(
                                credentialManager = credentialManager,
                                scope = scope,
                                onBeforeSignOut = {
                                    cloudController.stopListeners()
                                },
                                onSignOutComplete = {
                                    firebaseUser = null
                                }
                            )
                        }

                        when (val state = accessState) {
                            ShopAccessState.Loading -> {
                                LiquidGlassBackground(darkTheme = true) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        CircularProgressIndicator(color = BurnishedBrass)
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Text(
                                            text = if (isMl) "മെയിൻ ഷോപ്പിലേക്ക് സിങ്ക് ചെയ്യുന്നു..." else "Syncing with main shop...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color(0xFFF5F7FB)
                                        )
                                    }
                                }
                            }
                            is ShopAccessState.PendingApproval -> {
                                CloudPendingScreen(
                                    salonName = config.salonName,
                                    email = state.email,
                                    message = state.message,
                                    isMl = isMl,
                                    isLoading = false,
                                    onRetry = { cloudController.connectAndStartSync() },
                                    onSignOut = performCloudSignOut
                                )
                            }
                            is ShopAccessState.Error -> {
                                CloudPendingScreen(
                                    salonName = config.salonName,
                                    email = fbUser.email.orEmpty(),
                                    message = state.message,
                                    isMl = isMl,
                                    isLoading = false,
                                    onRetry = { cloudController.connectAndStartSync() },
                                    onSignOut = performCloudSignOut
                                )
                            }
                            is ShopAccessState.Connected -> {
                                renderLocalApp(cloudController, fbUser.email.orEmpty(), performCloudSignOut)
                            }
                        }
                    }
                }
            }
        }
    }
}
