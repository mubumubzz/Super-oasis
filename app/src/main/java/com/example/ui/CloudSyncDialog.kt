package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.cloud.ShopCloudMeta
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose

@Composable
fun CloudSyncDialog(
    isMl: Boolean,
    connectedEmail: String,
    meta: ShopCloudMeta?,
    isSyncing: Boolean,
    lastSyncedAtMs: Long,
    syncError: String?,
    onDismiss: () -> Unit,
    onAddApprovedEmail: (String, (Result<Unit>) -> Unit) -> Unit,
    onRemoveApprovedEmail: (String) -> Unit,
    onSyncNow: () -> Unit,
    onSignOutCloud: () -> Unit
) {
    var newEmail by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    val isOwner = meta?.isShopOwner == true

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.CloudDone, null, tint = SageEmerald)
                Text(if (isMl) "റിയൽ-ടൈം ക്ലൗഡ് സിങ്ക്" else "Real-Time Cloud Sync")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = SageEmerald.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (isMl) "കണക്റ്റ് ചെയ്തു ✓ • മെയിൻ ഷോപ്പ്" else "Connected ✓ • Main Shop",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = SageEmerald
                        )
                        Text(
                            text = connectedEmail.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (lastSyncedAtMs > 0L) {
                            Text(
                                text = (if (isMl) "അവസാന സിങ്ക്: " else "Last synced: ") + formatEpochShort(lastSyncedAtMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (isMl) {
                                "അംഗീകരിച്ച ഫോണുകൾ: ${meta?.memberUids?.size ?: 0}"
                            } else {
                                "Connected devices: ${meta?.memberUids?.size ?: 0}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (!syncError.isNullOrBlank()) {
                    Surface(
                        color = TerracottaRose.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = syncError,
                            style = MaterialTheme.typography.labelSmall,
                            color = TerracottaRose,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = onSyncNow,
                    enabled = !isSyncing,
                    colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_sync_now_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Filled.Sync, null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isMl) "ഇപ്പോൾ സിങ്ക് ചെയ്യുക" else "Sync All Data Now")
                }

                if (isOwner) {
                    Text(
                        text = if (isMl) "സ്റ്റാഫ് Google ഇമെയിലുകൾ ചേർക്കുക" else "Approve Staff Google Emails",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = if (isMl) {
                            "ചേർത്ത ഇമെയിലുകൾ ഉപയോഗിച്ച് മറ്റ് ഫോണുകളിൽ സൈൻ ഇൻ ചെയ്താൽ ഈ മെയിൻ ഷോപ്പിലേക്ക് താനെ സിങ്ക് ആകും."
                        } else {
                            "Staff signing in with these verified Google emails will join this main shop automatically."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newEmail,
                            onValueChange = { newEmail = it; emailError = null },
                            label = { Text("Email") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_approve_email_input")
                        )
                        Button(
                            onClick = {
                                onAddApprovedEmail(newEmail) { res ->
                                    res.onSuccess {
                                        newEmail = ""
                                        emailError = null
                                    }.onFailure { err ->
                                        emailError = err.message ?: "Invalid email"
                                    }
                                }
                            },
                            enabled = !isSyncing && newEmail.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("cloud_approve_email_add_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add email", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (emailError != null) {
                        Text(emailError.orEmpty(), style = MaterialTheme.typography.labelSmall, color = TerracottaRose)
                    }

                    val emails = meta?.memberEmails.orEmpty()
                    emails.forEach { email ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (email != connectedEmail.trim().lowercase()) {
                                    IconButton(onClick = { onRemoveApprovedEmail(email) }) {
                                        Icon(Icons.Filled.DeleteOutline, "Remove", tint = TerracottaRose, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onSignOutCloud,
                    border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.6f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("cloud_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, null, tint = TerracottaRose, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isMl) "Google ക്ലൗഡ് സൈൻ ഔട്ട്" else "Sign Out from Cloud", color = TerracottaRose)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "അടയ്ക്കുക" else "Close")
            }
        }
    )
}
