package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.local.SalonConfig
import com.example.location.ShopLocationHelper
import com.example.location.ShopLocationResult
import com.example.ui.theme.BurnishedBrass
import com.example.ui.theme.SageEmerald
import com.example.ui.theme.TerracottaRose
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Reusable Compose guard that enforces the shop GPS geofence before allowing
 * non-admin staff to check in. Returns (isChecking, errorMessage, triggerCheckIn).
 */
class GpsCheckInGuard(
    val isChecking: Boolean,
    val errorMessage: String?,
    val clearError: () -> Unit,
    val verifyAndProceed: () -> Unit
)

@Composable
fun rememberGpsCheckInGuard(
    isMl: Boolean,
    isAdmin: Boolean,
    config: SalonConfig,
    onAllowed: (distanceMeters: Int?) -> Unit
): GpsCheckInGuard {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isChecking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun runVerification() {
        if (isChecking) return
        if (isAdmin || !config.hasShopLocation) {
            errorMessage = null
            onAllowed(null)
            return
        }
        isChecking = true
        errorMessage = null
        scope.launch {
            when (val res = ShopLocationHelper.fetchCurrentLocation(context)) {
                is ShopLocationResult.Success -> {
                    val dist = ShopLocationHelper.distanceMeters(
                        lat1 = res.latitude,
                        lon1 = res.longitude,
                        lat2 = config.shopLatitude,
                        lon2 = config.shopLongitude
                    )
                    val rounded = dist.roundToInt()
                    val allowed = config.geofenceRadiusMeters
                    if (dist <= allowed.toFloat()) {
                        errorMessage = null
                        isChecking = false
                        onAllowed(rounded)
                    } else {
                        errorMessage = if (isMl) {
                            "നിങ്ങൾ ഷോപ്പിൽ നിന്ന് ${rounded}m അകലെയാണ്. ചെക്ക് ഇൻ ചെയ്യാൻ ${allowed}m ഉള്ളിൽ എത്തണം."
                        } else {
                            "You are ${rounded}m away from the shop. Move within ${allowed}m to check in."
                        }
                        isChecking = false
                    }
                }

                ShopLocationResult.PermissionMissing -> {
                    errorMessage = if (isMl) {
                        "ചെക്ക് ഇൻ ചെയ്യാൻ ലൊക്കേഷൻ പെർമിഷൻ അനുവദിക്കുക."
                    } else {
                        "Allow Location permission to verify you are at the shop."
                    }
                    isChecking = false
                }

                ShopLocationResult.LocationDisabled -> {
                    errorMessage = if (isMl) {
                        "ഫോണിലെ GPS / ലൊക്കേഷൻ ഓൺ ചെയ്ത് വീണ്ടും ശ്രമിക്കുക."
                    } else {
                        "Turn ON your device GPS / Location and try again."
                    }
                    isChecking = false
                }

                is ShopLocationResult.Unavailable -> {
                    errorMessage = if (isMl) {
                        "GPS സിഗ്നൽ ലഭിച്ചില്ല. ഷോപ്പിനടുത്ത് തുറന്ന സ്ഥലത്തുനിന്ന് വീണ്ടും ശ്രമിക്കുക."
                    } else {
                        res.reason
                    }
                    isChecking = false
                }
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            runVerification()
        } else {
            errorMessage = if (isMl) {
                "ചെക്ക് ഇൻ ചെയ്യാൻ GPS ലൊക്കേഷൻ പെർമിഷൻ നിർബന്ധമാണ്."
            } else {
                "Location permission is required to check in at the shop."
            }
        }
    }

    val trigger = {
        if (isAdmin || !config.hasShopLocation) {
            errorMessage = null
            onAllowed(null)
        } else if (!ShopLocationHelper.hasLocationPermission(context)) {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else {
            runVerification()
        }
    }

    return GpsCheckInGuard(
        isChecking = isChecking,
        errorMessage = errorMessage,
        clearError = { errorMessage = null },
        verifyAndProceed = trigger
    )
}

@Composable
fun ShopLocationDialog(
    isMl: Boolean,
    config: SalonConfig,
    onDismiss: () -> Unit,
    onSave: (enabled: Boolean, latitude: Double, longitude: Double, radiusMeters: Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(config.geofenceEnabled) }
    var latText by remember {
        mutableStateOf(
            if (config.shopLatitude != 0.0) String.format(Locale.US, "%.6f", config.shopLatitude) else ""
        )
    }
    var lonText by remember {
        mutableStateOf(
            if (config.shopLongitude != 0.0) String.format(Locale.US, "%.6f", config.shopLongitude) else ""
        )
    }
    var radiusText by remember { mutableStateOf(config.geofenceRadiusMeters.coerceIn(5, 500).toString()) }
    var isFetching by remember { mutableStateOf(false) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    fun captureCurrentGps() {
        if (isFetching) return
        isFetching = true
        statusMsg = null
        isError = false
        scope.launch {
            when (val res = ShopLocationHelper.fetchCurrentLocation(context)) {
                is ShopLocationResult.Success -> {
                    latText = String.format(Locale.US, "%.6f", res.latitude)
                    lonText = String.format(Locale.US, "%.6f", res.longitude)
                    enabled = true
                    isError = false
                    statusMsg = if (isMl) {
                        "ലൊക്കേഷൻ ലഭിച്ചു ✓ (കൃത്യത: ±${res.accuracyMeters.roundToInt()}m)"
                    } else {
                        "GPS captured ✓ (accuracy: ±${res.accuracyMeters.roundToInt()}m)"
                    }
                }

                ShopLocationResult.PermissionMissing -> {
                    isError = true
                    statusMsg = if (isMl) "ലൊക്കേഷൻ പെർമിഷൻ ആവശ്യമാണ്" else "Location permission required"
                }

                ShopLocationResult.LocationDisabled -> {
                    isError = true
                    statusMsg = if (isMl) "ഫോണിലെ GPS / ലൊക്കേഷൻ ഓൺ ചെയ്യുക" else "Turn ON device GPS / Location"
                }

                is ShopLocationResult.Unavailable -> {
                    isError = true
                    statusMsg = if (isMl) "GPS സിഗ്നൽ ലഭിച്ചില്ല. വീണ്ടും ശ്രമിക്കുക." else res.reason
                }
            }
            isFetching = false
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            captureCurrentGps()
        } else {
            isError = true
            statusMsg = if (isMl) "ലൊക്കേഷൻ പെർമിഷൻ അനുവദിച്ചില്ല" else "Location permission denied"
        }
    }

    val parsedLat = latText.trim().toDoubleOrNull()
    val parsedLon = lonText.trim().toDoubleOrNull()
    val parsedRadius = radiusText.trim().toIntOrNull()?.coerceIn(5, 500) ?: 10
    val validCoords = parsedLat != null && parsedLon != null &&
        parsedLat in -90.0..90.0 && parsedLon in -180.0..180.0 &&
        (parsedLat != 0.0 || parsedLon != 0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.LocationOn, null, tint = SageEmerald)
                Text(if (isMl) "ഷോപ്പ് GPS ലൊക്കേഷൻ" else "Shop GPS Location")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (enabled && validCoords) SageEmerald.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, if (enabled && validCoords) SageEmerald.copy(alpha = 0.5f) else Color.Transparent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isMl) "GPS ചെക്ക്-ഇൻ ലോക്ക്" else "GPS Check-In Lock",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (isMl) {
                                    "ഷോപ്പിന്റെ ${parsedRadius}m ഉള്ളിൽ മാത്രമേ സ്റ്റാഫിന് ചെക്ക് ഇൻ ചെയ്യാനാകൂ"
                                } else {
                                    "Staff can check in only within ${parsedRadius}m of shop"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            modifier = Modifier.testTag("geofence_enabled_switch")
                        )
                    }
                }

                Button(
                    onClick = {
                        if (!ShopLocationHelper.hasLocationPermission(context)) {
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            captureCurrentGps()
                        }
                    },
                    enabled = !isFetching,
                    colors = ButtonDefaults.buttonColors(containerColor = SageEmerald, contentColor = Color.White),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("capture_shop_gps_button")
                ) {
                    if (isFetching) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isMl) "GPS എടുക്കുന്നു..." else "Getting GPS...")
                    } else {
                        Icon(Icons.Filled.MyLocation, null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isMl) "നിലവിലെ ലൊക്കേഷൻ സേവ് ചെയ്യുക" else "Use Current GPS Location", maxLines = 1)
                    }
                }

                statusMsg?.let { msg ->
                    Surface(
                        color = (if (isError) TerracottaRose else SageEmerald).copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isError) TerracottaRose else SageEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it.replace(",", ".") },
                        label = { Text("Latitude") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("shop_lat_input")
                    )
                    OutlinedTextField(
                        value = lonText,
                        onValueChange = { lonText = it.replace(",", ".") },
                        label = { Text("Longitude") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f).testTag("shop_lon_input")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isMl) "പരിധി (മീറ്ററിൽ)" else "Allowed Radius (meters)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(10, 15, 25, 50, 100).forEach { r ->
                            FilterChip(
                                selected = parsedRadius == r,
                                onClick = { radiusText = r.toString() },
                                label = { Text("${r}m") },
                                modifier = Modifier.testTag("radius_chip_$r")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = radiusText,
                        onValueChange = { radiusText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(if (isMl) "കസ്റ്റം പരിധി (5–500 m)" else "Custom radius (5–500 m)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth().testTag("shop_radius_input")
                    )
                }

                Text(
                    text = if (isMl) {
                        "ശ്രദ്ധിക്കുക: അഡ്മിന് എപ്പോൾ വേണമെങ്കിലും മാനുവലായി അറ്റൻഡൻസ് ഇടാം. സ്റ്റാഫ് സ്വന്തം ഫോണിൽ ചെക്ക് ഇൻ ചെയ്യുമ്പോൾ മാത്രമാണ് GPS പരിധി പരിശോധിക്കുക."
                    } else {
                        "Note: Admin can always override attendance manually. GPS radius is strictly enforced when staff check in."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (enabled && !validCoords) {
                        isError = true
                        statusMsg = if (isMl) {
                            "ആദ്യം ഷോപ്പിന്റെ GPS ലൊക്കേഷൻ എടുക്കുകയോ Latitude/Longitude നൽകുകയോ ചെയ്യുക."
                        } else {
                            "Capture GPS location or enter valid Latitude/Longitude first."
                        }
                        return@Button
                    }
                    onSave(enabled, parsedLat ?: 0.0, parsedLon ?: 0.0, parsedRadius)
                },
                colors = ButtonDefaults.buttonColors(containerColor = BurnishedBrass, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("save_shop_gps_button")
            ) {
                Text(if (isMl) "സേവ് ചെയ്യുക" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.height(48.dp)) {
                Text(if (isMl) "റദ്ദാക്കുക" else "Cancel")
            }
        }
    )
}
