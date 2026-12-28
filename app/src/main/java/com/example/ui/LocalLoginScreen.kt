package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.example.R
import com.example.auth.BiometricAuthHelper
import com.example.auth.BiometricAuthHelper.findActivity
import com.example.local.LocalAccount
import com.example.local.UserRole
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.MintEmeraldGlow
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.WarmAmberGlow

private fun loginDisplayLabel(acc: LocalAccount, isMl: Boolean): String {
    val raw = acc.displayName.trim()
    val inParens = Regex("\\(([^)]+)\\)").find(raw)?.groupValues?.getOrNull(1)?.trim()
    val beforeParens = raw.substringBefore("(").trim()
    return when {
        isMl && beforeParens.isNotBlank() -> beforeParens
        !isMl && !inParens.isNullOrBlank() -> inParens
        else -> raw.ifBlank { acc.username }
    }
}

@Composable
fun LocalLoginScreen(
    salonName: String,
    language: String,
    accounts: List<LocalAccount>,
    savedAccount: LocalAccount? = null,
    biometricEnabled: Boolean = true,
    rememberLoginDefault: Boolean = true,
    onToggleLanguage: () -> Unit,
    onLogin: (username: String, password: String, rememberLogin: Boolean) -> Result<LocalAccount>,
    onUnlockSaved: () -> Result<LocalAccount> = { Result.failure(IllegalStateException("Unavailable")) },
    onForgetSaved: () -> Unit = {}
) {
    val isMl = language != "en"
    val context = LocalContext.current
    val canAuth = remember(context) { BiometricAuthHelper.canAuthenticate(context) }
    val hasBio = remember(context) { BiometricAuthHelper.hasBiometricHardware(context) }

    val sortedAccounts = remember(accounts) {
        accounts.sortedWith(
            compareBy<LocalAccount> { it.role != UserRole.ADMIN }
                .thenBy { it.cabinNumber.toIntOrNull() ?: 999 }
                .thenBy { it.cabinNumber }
                .thenBy { it.displayName }
        )
    }

    var selectedAccountId by remember(sortedAccounts) { mutableStateOf<String?>(null) }
    var useManualUsername by remember { mutableStateOf(false) }
    var manualUsername by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var rememberMe by remember(rememberLoginDefault) { mutableStateOf(rememberLoginDefault) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var bioSignal by remember { mutableStateOf<android.os.CancellationSignal?>(null) }
    var autoPrompted by remember(savedAccount?.id) { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { bioSignal?.cancel() }
    }

    val legacyCredentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onUnlockSaved().onFailure { errorMsg = it.message }
        }
    }

    fun triggerBiometricUnlock() {
        val activity = context.findActivity() ?: return
        bioSignal?.cancel()
        bioSignal = BiometricAuthHelper.showBiometricPrompt(
            activity = activity,
            title = if (isMl) "സൂപ്പർ ഒയാസിസ് അൺലോക്ക്" else "Unlock $salonName",
            subtitle = savedAccount?.let { loginDisplayLabel(it, isMl) }.orEmpty(),
            cancelLabel = if (isMl) "പാസ്‌വേഡ് നൽകുക" else "Use password",
            onSuccess = {
                onUnlockSaved().onFailure { errorMsg = it.message }
            },
            onFallbackLegacy = {
                val km = activity.getSystemService(KeyguardManager::class.java)
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent(
                    if (isMl) "സൂപ്പർ ഒയാസിസ് അൺലോക്ക്" else "Unlock $salonName",
                    savedAccount?.let { loginDisplayLabel(it, isMl) }
                )
                if (intent != null) {
                    legacyCredentialLauncher.launch(intent)
                } else {
                    onUnlockSaved().onFailure { errorMsg = it.message }
                }
            },
            onError = { msg ->
                if (msg.isNotBlank()) errorMsg = msg
            }
        )
    }

    LaunchedEffect(savedAccount?.id, biometricEnabled, canAuth) {
        if (savedAccount != null && biometricEnabled && canAuth && !autoPrompted) {
            autoPrompted = true
            triggerBiometricUnlock()
        }
    }

    val selectedAccount = remember(sortedAccounts, selectedAccountId) {
        sortedAccounts.firstOrNull { it.id == selectedAccountId }
    }
    val effectiveUsername = if (useManualUsername) manualUsername else selectedAccount?.username.orEmpty()

    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_salon_hero)
    } else null

    val darkFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color(0xFFF5F7FB),
        unfocusedTextColor = Color(0xFFF5F7FB),
        focusedBorderColor = WarmAmberGlow,
        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
        focusedLabelColor = WarmAmberGlow,
        unfocusedLabelColor = Color(0xFF9BA4B8),
        cursorColor = WarmAmberGlow,
        focusedLeadingIconColor = WarmAmberGlow,
        unfocusedLeadingIconColor = Color(0xFF9BA4B8),
        focusedTrailingIconColor = WarmAmberGlow,
        unfocusedTrailingIconColor = Color(0xFF9BA4B8),
        focusedContainerColor = Color.White.copy(alpha = 0.06f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
    )

    LiquidGlassBackground(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_salon_hero,
                    contentDescription = salonName,
                    placeholder = previewPainter,
                    error = previewPainter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8.5f),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Transparent,
                                    EspressoDark.copy(alpha = 0.88f),
                                    EspressoDark
                                )
                            )
                        )
                )
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EspressoDark.copy(alpha = 0.72f))
                        .testTag("login_language_toggle")
                ) {
                    Text(
                        text = if (isMl) "EN" else "മലയാളം",
                        color = BurnishedBrass,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1F2638).copy(alpha = 0.76f), Color(0xFF121622).copy(alpha = 0.72f))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.28f), WarmAmberGlow.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f))
                        ),
                        shape = RoundedCornerShape(26.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(R.drawable.brand_logo_round),
                            contentDescription = salonName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = salonName,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color(0xFFF5F7FB),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isMl) "നിങ്ങളുടെ പേര് തിരഞ്ഞെടുത്ത് പാസ്‌വേഡ് നൽകുക" else "Select your name & enter password",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9BA4B8)
                            )
                        }
                    }

                    if (savedAccount != null) {
                        Surface(
                            color = MintEmeraldGlow.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.2.dp, MintEmeraldGlow.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("saved_login_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MintEmeraldGlow.copy(alpha = 0.25f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Filled.Fingerprint, null, tint = MintEmeraldGlow, modifier = Modifier.size(22.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isMl) "സ്വാഗതം, ${loginDisplayLabel(savedAccount, true)}" else "Welcome back, ${loginDisplayLabel(savedAccount, false)}",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFF5F7FB),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (canAuth && biometricEnabled) {
                                                if (isMl) "ഫിംഗർപ്രിന്റ് / ഫേസ് ഐഡി ഉപയോഗിച്ച് തുറക്കുക" else "Unlock with Fingerprint / Face ID"
                                            } else {
                                                if (isMl) "സേവ് ചെയ്ത ലോഗിൻ തയ്യാറാണ്" else "Saved login ready"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB8C1D6)
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        errorMsg = null
                                        if (canAuth && biometricEnabled) {
                                            triggerBiometricUnlock()
                                        } else {
                                            onUnlockSaved().onFailure { errorMsg = it.message }
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MintEmeraldGlow, contentColor = EspressoDark),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("saved_login_biometric_button")
                                ) {
                                    Icon(Icons.Filled.Fingerprint, null, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            hasBio && biometricEnabled -> if (isMl) "ഫിംഗർപ്രിന്റ് / ഫേസ് ഐഡി" else "Fingerprint / Face ID"
                                            canAuth && biometricEnabled -> if (isMl) "ഫോൺ ലോക്ക് ഉപയോഗിച്ച് തുറക്കുക" else "Unlock with Screen Lock"
                                            else -> if (isMl) "വേഗം തുടരുക" else "Quick Continue"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                                    )
                                }
                                TextButton(
                                    onClick = onForgetSaved,
                                    modifier = Modifier
                                        .align(Alignment.CenterHorizontally)
                                        .testTag("forget_saved_login_button")
                                ) {
                                    Text(
                                        text = if (isMl) "സേവ് ചെയ്ത ലോഗിൻ മാറ്റുക" else "Forget saved login",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFB8C1D6)
                                    )
                                }
                            }
                        }
                    }

                    if (!useManualUsername) {
                        // All users listed as selectable glass tiles (updates live when Admin adds/edits staff)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sortedAccounts.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    rowItems.forEach { acc ->
                                        val isSelected = acc.id == selectedAccountId
                                        val isAdmin = acc.role == UserRole.ADMIN
                                        val label = loginDisplayLabel(acc, isMl)
                                        val subLabel = if (isAdmin) {
                                            "ADMIN"
                                        } else if (acc.cabinNumber.isNotBlank()) {
                                            if (isMl) "ക്യാബിൻ ${acc.cabinNumber}" else "Cabin ${acc.cabinNumber}"
                                        } else {
                                            "@${acc.username}"
                                        }
                                        val accent = if (isAdmin) WarmAmberGlow else MintEmeraldGlow
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isSelected) {
                                                accent.copy(alpha = 0.22f)
                                            } else {
                                                Color.White.copy(alpha = 0.06f)
                                            },
                                            border = BorderStroke(
                                                width = if (isSelected) 1.6.dp else 1.dp,
                                                color = if (isSelected) accent else Color.White.copy(alpha = 0.14f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(56.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                                .clickable {
                                                    selectedAccountId = acc.id
                                                    password = ""
                                                    errorMsg = null
                                                }
                                                .testTag("login_select_${acc.username}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(horizontal = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            if (isSelected) accent else accent.copy(alpha = 0.20f)
                                                        ),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isAdmin) {
                                                        Icon(
                                                            imageVector = Icons.Filled.AdminPanelSettings,
                                                            contentDescription = null,
                                                            tint = if (isSelected) Color.White else accent,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = initialsOf(acc.displayName),
                                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                            color = if (isSelected) Color.White else accent
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = label,
                                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = Color(0xFFF5F7FB),
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = subLabel,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (isSelected) accent else Color(0xFF9BA4B8),
                                                        maxLines = 1
                                                    )
                                                }
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CheckCircle,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = manualUsername,
                            onValueChange = { manualUsername = it; errorMsg = null },
                            label = { Text(if (isMl) "യൂസർനെയിം" else "Username") },
                            leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                            singleLine = true,
                            colors = darkFieldColors,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("login_username_input")
                        )
                    }

                    AnimatedVisibility(visible = useManualUsername || selectedAccount != null) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!useManualUsername && selectedAccount != null) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.08f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Filled.Person, null, tint = WarmAmberGlow, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${loginDisplayLabel(selectedAccount, isMl)} (@${selectedAccount.username})",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = Color(0xFFF5F7FB),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it; errorMsg = null },
                                label = { Text(if (isMl) "പാസ്‌വേഡ് നൽകുക" else "Enter Password") },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showPassword = !showPassword }) {
                                        Icon(
                                            imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = "Toggle password"
                                        )
                                    }
                                },
                                singleLine = true,
                                visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                colors = darkFieldColors,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("login_password_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (isMl) "ലോഗിൻ സേവ് ചെയ്യുക (Fingerprint / Face ID)" else "Remember login (Fingerprint / Face ID)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFB8C1D6),
                                    modifier = Modifier.weight(1f)
                                )
                                Switch(
                                    checked = rememberMe,
                                    onCheckedChange = { rememberMe = it },
                                    colors = SwitchDefaults.colors(checkedTrackColor = MintEmeraldGlow),
                                    modifier = Modifier.testTag("remember_login_switch")
                                )
                            }

                            if (errorMsg != null) {
                                Surface(
                                    color = TerracottaRose.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = errorMsg ?: "",
                                        color = Color(0xFFFFCBC3),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }

                            Button(
                                onClick = {
                                    val res = onLogin(effectiveUsername, password, rememberMe)
                                    res.onFailure { errorMsg = it.message ?: "Login failed" }
                                },
                                enabled = effectiveUsername.isNotBlank() && password.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = BurnishedBrass,
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .testTag("login_submit_button")
                            ) {
                                Text(
                                    text = if (isMl) "ലോഗിൻ ചെയ്യുക" else "Sign In",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    TextButton(
                        onClick = {
                            useManualUsername = !useManualUsername
                            errorMsg = null
                        },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .testTag("login_mode_toggle")
                    ) {
                        Text(
                            text = if (useManualUsername) {
                                if (isMl) "← പേരുകൾ ലിസ്റ്റിൽ നിന്ന് തിരഞ്ഞെടുക്കുക" else "← Choose from name list"
                            } else {
                                if (isMl) "യൂസർനെയിം ടൈപ്പ് ചെയ്യണോ?" else "Type username manually"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF9BA4B8)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
