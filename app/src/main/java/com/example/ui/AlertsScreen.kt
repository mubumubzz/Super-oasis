package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.local.AlertKind
import com.example.local.LocalAccount
import com.example.local.LocalAlert
import com.example.local.LocalService
import com.example.local.SalonConfig
import com.example.local.UserRole
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.EspressoDark
import com.example.ui.theme.LiquidGlassCard
import com.example.ui.theme.LiquidGlassMiniBox
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose

@Composable
fun AlertsScreen(
    config: SalonConfig,
    currentUser: LocalAccount,
    alerts: List<LocalAlert>,
    services: List<LocalService>,
    biometricEnabled: Boolean = true,
    hasSavedLogin: Boolean = false,
    cloudConnectedEmail: String = "",
    onToggleBiometric: (Boolean) -> Unit = {},
    onClearSavedLogin: () -> Unit = {},
    onOpenCloudSync: () -> Unit = {},
    onAcknowledge: (String) -> Unit,
    onToggleLanguage: () -> Unit,
    onToggleDarkTheme: () -> Unit,
    onToggleNotifyAll: (Boolean) -> Unit,
    onOpenAddService: () -> Unit,
    onEditService: (LocalService) -> Unit,
    onDeleteService: (String) -> Unit,
    onOpenBillingSettings: () -> Unit,
    onResetSampleData: () -> Unit,
    onLogout: () -> Unit
) {
    val isMl = config.language != "en"
    val isAdmin = currentUser.role == UserRole.ADMIN
    val visibleAlerts = if (isAdmin) alerts else alerts.filter { it.targetStaffId == currentUser.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = if (isMl) "ടേൺ നോട്ടിഫിക്കേഷനുകൾ" else "Turn Alerts",
                style = MaterialTheme.typography.titleMedium
            )
        }

        if (visibleAlerts.isEmpty()) {
            item {
                LiquidGlassCard(shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.NotificationsOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if (isMl) "പുതിയ അലേർട്ടുകൾ ഒന്നുമില്ല" else "No turn alerts yet", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(visibleAlerts.take(20), key = { it.id }) { alert ->
                val isForMe = alert.targetStaffId == currentUser.id
                val isReg = alert.kind == AlertKind.REGULAR_ASSIGNED
                val badge = when {
                    isForMe -> BurnishedBrass
                    isReg -> TerracottaRose
                    else -> SageEmerald
                }
                LiquidGlassCard(
                    shape = RoundedCornerShape(18.dp),
                    tintColor = if (isForMe && !alert.acknowledged) MaterialTheme.colorScheme.primaryContainer else null,
                    accentBorderColor = if (isForMe && !alert.acknowledged) BurnishedBrass else null,
                    borderWidth = if (isForMe && !alert.acknowledged) 1.5.dp else 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(modifier = Modifier.size(38.dp).clip(CircleShape).background(badge.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                            Icon(if (isReg) Icons.Filled.Star else Icons.Filled.NotificationsActive, null, tint = badge, modifier = Modifier.size(18.dp))
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(color = badge.copy(alpha = 0.2f), shape = RoundedCornerShape(50)) {
                                    Text(
                                        text = if (isForMe) (if (isMl) "നിങ്ങൾക്ക്" else "For You") else alert.targetStaffName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badge,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(formatEpochShort(alert.createdAtMs), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(if (isMl) alert.titleMl else alert.titleEn, style = MaterialTheme.typography.titleSmall)
                            Text(if (isMl) alert.messageMl else alert.messageEn, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!alert.acknowledged) {
                            TextButton(onClick = { onAcknowledge(alert.id) }) {
                                Text(if (isMl) "കണ്ടു" else "OK", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (isMl) "സെറ്റിംഗുകൾ" else "Settings",
                style = MaterialTheme.typography.titleMedium
            )
        }

        // Settings Card
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(currentUser.displayName, style = MaterialTheme.typography.titleSmall)
                            Text("@${currentUser.username} • ${currentUser.role.name}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Surface(
                            color = if (cloudConnectedEmail.isNotBlank()) SageEmerald.copy(alpha = 0.18f) else BurnishedBrass.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (cloudConnectedEmail.isNotBlank()) {
                                    if (isMl) "ലൈവ് സിങ്ക് ✓" else "Live Sync ✓"
                                } else {
                                    if (isMl) "ലോക്കൽ മോഡ്" else "Local Mode"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cloudConnectedEmail.isNotBlank()) SageEmerald else BurnishedBrass,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenCloudSync,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SageEmerald.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("open_cloud_sync_button")
                    ) {
                        Icon(Icons.Filled.CloudDone, null, tint = SageEmerald, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isMl) "ക്ലൗഡ് സിങ്ക് / Google അക്കൗണ്ടുകൾ" else "Cloud Sync / Connected Phones",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.Fingerprint, null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isMl) "ഫിംഗർപ്രിന്റ് / ഫേസ് ഐഡി ലോഗിൻ" else "Fingerprint / Face ID Login", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (hasSavedLogin) {
                                    if (isMl) "ലോഗിൻ സേവ് ചെയ്തിട്ടുണ്ട്" else "Login saved on this device"
                                } else {
                                    if (isMl) "അടുത്ത ലോഗിൻ സമയത്ത് സേവ് ചെയ്യാം" else "Save on next password sign-in"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = biometricEnabled, onCheckedChange = onToggleBiometric, modifier = Modifier.testTag("biometric_toggle_switch"))
                    }
                    if (hasSavedLogin) {
                        TextButton(onClick = onClearSavedLogin, modifier = Modifier.testTag("settings_clear_saved_login_button")) {
                            Text(if (isMl) "സേവ് ചെയ്ത ലോഗിൻ നീക്കം ചെയ്യുക" else "Forget saved login", color = TerracottaRose)
                        }
                    }

                    if (isAdmin) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(if (isMl) "എല്ലാ ടേൺ അലേർട്ടുകളും അഡ്മിന് കാണിക്കുക" else "Notify admin for all turns", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (isMl) "ഓഫ് ചെയ്താൽ അലേർട്ട് ലിസ്റ്റിൽ മാത്രം കാണാം" else "Turn off to mute floor-wide popup alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = config.notifyAllTurnsForAdmin, onCheckedChange = onToggleNotifyAll)
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.Language, null, tint = MaterialTheme.colorScheme.primary)
                            Text(if (isMl) "ഭാഷ" else "Language", style = MaterialTheme.typography.titleSmall)
                        }
                        OutlinedButton(onClick = onToggleLanguage, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                            Text(if (isMl) "മലയാളം → EN" else "English → മലയാളം")
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isMl) "ഡാർക്ക് തീം" else "Dark Theme", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = if (config.darkTheme) {
                                    if (isMl) "ലിക്വിഡ് ഗ്ലാസ് • ഡാർക്ക്" else "Liquid Glass • Dark Obsidian"
                                } else {
                                    if (isMl) "ലിക്വിഡ് ഗ്ലാസ് • ലൈറ്റ്" else "Liquid Glass • Pearl Frost"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = config.darkTheme, onCheckedChange = { onToggleDarkTheme() })
                    }

                    if (isAdmin) {
                        OutlinedButton(
                            onClick = onOpenBillingSettings,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("billing_settings_button")
                        ) {
                            Text(
                                text = if (isMl) {
                                    "ഷോപ്പ് പേര് / UAE 5% VAT & TRN (EN/AR)"
                                } else {
                                    "Edit Shop Name / UAE 5% VAT & TRN"
                                },
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = onResetSampleData,
                            colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = androidx.compose.ui.graphics.Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("reset_demo_button")
                        ) {
                            Icon(Icons.Filled.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isMl) "ടെസ്റ്റ് ഡാറ്റ റീസെറ്റ് ചെയ്യുക" else "Reset Sample Data")
                        }
                    }
                }
            }
        }

        // Service menu (Admin can add/delete)
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isMl) "സർവീസ് നിരക്കുകൾ" else "Service Menu", style = MaterialTheme.typography.titleMedium)
                if (isAdmin) {
                    TextButton(onClick = onOpenAddService) {
                        Icon(Icons.Filled.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isMl) "ചേർക്കുക" else "Add")
                    }
                }
            }
        }

        items(services, key = { it.id }) { svc ->
            LiquidGlassCard(shape = RoundedCornerShape(16.dp), shadowElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (isMl && svc.nameMl.isNotBlank()) svc.nameMl else svc.nameEn, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = buildString {
                                append(svc.nameEn)
                                if (svc.nameAr.isNotBlank()) append(" • ${svc.nameAr}")
                                append(" • ${svc.durationMin} min")
                            },
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = com.example.ui.theme.ArabicFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LiquidGlassMiniBox(tintColor = BurnishedBrass, accentBorderColor = BurnishedBrass.copy(alpha = 0.4f), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            formatCurrency(svc.price, config.currencySymbol),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = BurnishedBrass,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    if (isAdmin) {
                        Row {
                            IconButton(onClick = { onEditService(svc) }, modifier = Modifier.testTag("edit_service_${svc.id}")) {
                                Icon(Icons.Filled.Edit, "Edit service", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onDeleteService(svc.id) }) {
                                Icon(Icons.Filled.DeleteOutline, "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                border = BorderStroke(1.dp, TerracottaRose.copy(alpha = 0.6f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("logout_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, null, tint = TerracottaRose)
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isMl) "ലോഗ് ഔട്ട് / അക്കൗണ്ട് മാറ്റുക" else "Logout / Switch User", color = TerracottaRose)
            }
        }
    }
}
