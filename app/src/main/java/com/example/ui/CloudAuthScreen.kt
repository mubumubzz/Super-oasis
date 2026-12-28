package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.cloud.GoogleAuthHelper
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.LiquidGlassBackground
import com.example.ui.theme.MintEmeraldGlow
import com.example.ui.theme.TerracottaRose
import com.example.ui.theme.WarmAmberGlow

@Composable
fun CloudSignInScreen(
    salonName: String,
    isMl: Boolean,
    onToggleLanguage: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LiquidGlassBackground(darkTheme = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onToggleLanguage,
                    modifier = Modifier.testTag("cloud_auth_language_toggle")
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
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF1F2638).copy(alpha = 0.82f), Color(0xFF121622).copy(alpha = 0.80f))
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(Color.White.copy(alpha = 0.28f), WarmAmberGlow.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f))
                        ),
                        shape = RoundedCornerShape(28.dp)
                    )
                    .padding(24.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Image(
                        painter = painterResource(R.drawable.brand_logo_round),
                        contentDescription = salonName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                    )

                    Text(
                        text = salonName,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF5F7FB),
                        textAlign = TextAlign.Center
                    )

                    Surface(
                        color = MintEmeraldGlow.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, MintEmeraldGlow.copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.Sync, null, tint = MintEmeraldGlow, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (isMl) "റിയൽ-ടൈം ക്ലൗഡ് സിങ്ക്" else "Real-Time Cloud Sync",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MintEmeraldGlow
                            )
                        }
                    }

                    Text(
                        text = if (isMl) {
                            "എല്ലാ സ്റ്റാഫ് ഫോണുകളും ഒരൊറ്റ മെയിൻ ഷോപ്പിലേക്ക് സിങ്ക് ചെയ്യാൻ Google അക്കൗണ്ട് വഴി കണക്റ്റ് ചെയ്യുക."
                        } else {
                            "Sign in with Google to sync all staff devices to the main shop database in real time."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFB8C1D6),
                        textAlign = TextAlign.Center
                    )

                    if (errorMsg != null) {
                        Surface(
                            color = TerracottaRose.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = Color(0xFFFFCBC3),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Button(
                        onClick = {
                            isLoading = true
                            errorMsg = null
                            GoogleAuthHelper.onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMsg = msg
                                },
                                scope = scope,
                                onAuthCancelled = { isLoading = false }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = BurnishedBrass,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.CloudQueue, null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isMl) "Google വഴി കണക്റ്റ് ചെയ്യുക" else "Sign in with Google",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }

                    Text(
                        text = if (isMl) {
                            "തുടർന്ന് നിങ്ങളുടെ പേരും പാസ്‌വേഡും (അല്ലെങ്കിൽ ഫിംഗർപ്രിന്റ് / ഫേസ് ഐഡി) ഉപയോഗിച്ച് ലോഗിൻ ചെയ്യാം."
                        } else {
                            "Next, unlock your staff account with password, Fingerprint, or Face ID."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF9BA4B8),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
fun CloudPendingScreen(
    salonName: String,
    email: String,
    message: String,
    isMl: Boolean,
    isLoading: Boolean,
    onRetry: () -> Unit,
    onSignOut: () -> Unit
) {
    LiquidGlassBackground(darkTheme = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xFF1F2638).copy(alpha = 0.85f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(26.dp))
                    .padding(24.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.CloudDone,
                        contentDescription = null,
                        tint = WarmAmberGlow,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = salonName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color(0xFFF5F7FB)
                    )
                    Surface(
                        color = Color.White.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = email.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = WarmAmberGlow,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Text(
                        text = if (isMl) {
                            "ഈ ഇമെയിൽ അഡ്മിൻ Cloud Sync-ൽ അംഗീകരിച്ചിട്ടില്ല. അഡ്മിനോട് ഈ ഇമെയിൽ ചേർക്കാൻ പറയുക, എന്നിട്ട് വീണ്ടും പരിശോധിക്കുക."
                        } else {
                            message
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB8C1D6),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onRetry,
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("cloud_retry_connect_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMl) "വീണ്ടും പരിശോധിക്കുക" else "Check Again")
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("cloud_pending_signout_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, null, tint = TerracottaRose, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isMl) "മറ്റൊരു Google അക്കൗണ്ട്" else "Switch Google Account", color = TerracottaRose)
                    }
                }
            }
        }
    }
}
