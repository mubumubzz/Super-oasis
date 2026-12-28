package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.local.LocalSalonStore
import com.example.notifications.TurnNotificationHelper
import com.example.ui.LocalLoginScreen
import com.example.ui.SalonAppShell
import com.example.ui.theme.SalonTurnTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        TurnNotificationHelper.ensureChannel(this)

        setContent {
            val store = remember { LocalSalonStore(applicationContext) }
            val config by store.config.collectAsStateWithLifecycle()
            val currentUser by store.currentUser.collectAsStateWithLifecycle()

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
                isMalayalam = config.language != "en"
            ) {
                val user = currentUser
                if (user == null) {
                    LocalLoginScreen(
                        salonName = config.salonName,
                        language = config.language,
                        onToggleLanguage = { store.toggleLanguage() },
                        onLogin = { username, password -> store.login(username, password) }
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
                        onLogout = { store.logout() }
                    )
                }
            }
        }
    }
}
