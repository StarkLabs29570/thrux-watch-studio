package com.thrux.watchstudio.ui.device

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.ble.BleConnectionState
import com.thrux.watchstudio.ble.BlePermissions
import com.thrux.watchstudio.ble.BleSessionState
import com.thrux.watchstudio.ble.ScannedBleDevice
import com.thrux.watchstudio.ble.TransferValidationResult
import com.thrux.watchstudio.ble.WatchTransferManager
import com.thrux.watchstudio.core.design.AccentCyan
import com.thrux.watchstudio.core.design.AccentPlatinum
import com.thrux.watchstudio.core.design.Charcoal
import com.thrux.watchstudio.core.design.HairlineBorder
import com.thrux.watchstudio.core.design.PanelCard
import com.thrux.watchstudio.core.design.SectionHeader
import com.thrux.watchstudio.core.design.StatusBadge
import com.thrux.watchstudio.core.design.StatusConfirmed
import com.thrux.watchstudio.core.design.StatusPartial
import com.thrux.watchstudio.core.design.StatusUnknown
import com.thrux.watchstudio.core.design.StatusUnsupported
import com.thrux.watchstudio.core.design.TextPrimary
import com.thrux.watchstudio.core.design.TextSecondary
import com.thrux.watchstudio.core.design.TextTertiary
import com.thrux.watchstudio.core.design.VoidBlack
import com.thrux.watchstudio.core.model.WatchFaceDesign

@Composable
fun DeviceManagerScreen(
    isScanning: Boolean,
    scanError: String?,
    knownDevices: List<ScannedBleDevice>,
    scannedDevices: List<ScannedBleDevice>,
    bleState: BleSessionState,
    selectedDesign: WatchFaceDesign?,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onRefreshKnown: () -> Unit,
    onConnect: (ScannedBleDevice) -> Unit,
    onDisconnect: () -> Unit,
    onReadCharacteristic: (String) -> Unit
) {
    val context = LocalContext.current
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var copiedMessage by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            permissionMessage = null
            onRefreshKnown()
            onStartScan()
        } else {
            permissionMessage = "Bluetooth permission denied. Grant permission in Android Settings to scan BLE devices."
        }
    }

    val statusColor = when (bleState.connectionState) {
        BleConnectionState.CONNECTED -> StatusConfirmed
        BleConnectionState.CONNECTING, BleConnectionState.DISCOVERING -> StatusPartial
        BleConnectionState.ERROR -> StatusUnsupported
        BleConnectionState.DISCONNECTED -> StatusUnknown
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("BLUETOOTH LOW ENERGY", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                Text("Device Manager", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Scan nearby BLE devices, connect to GOBOULT Thrux (often advertised as \"Smartwatch RP\"), " +
                        "and inspect real GATT services without modifying firmware.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        // Scan / Disconnect Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isScanning) {
                            onStopScan()
                        } else if (BlePermissions.hasAllPermissions(context)) {
                            permissionMessage = null
                            onStartScan()
                        } else {
                            permissionLauncher.launch(BlePermissions.requiredPermissions())
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentPlatinum,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        if (isScanning) Icons.Outlined.Stop else Icons.Outlined.BluetoothSearching,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isScanning) "Stop Scan" else "Scan BLE")
                }

                if (bleState.connectionState != BleConnectionState.DISCONNECTED) {
                    OutlinedButton(onClick = onDisconnect) {
                        Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Disconnect")
                    }
                }
            }
        }

        val activeError = permissionMessage ?: scanError ?: bleState.errorMessage
        if (activeError != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = StatusUnsupported.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, StatusUnsupported.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusUnsupported,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }

        // Connection status & read Device Information
        item {
            PanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            bleState.connectedName ?: "No device connected",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            bleState.connectedAddress ?: "Tap a scanned device below to inspect GATT.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    StatusBadge(bleState.connectionState.label, statusColor)
                }

                if (bleState.connectionState == BleConnectionState.CONNECTED) {
                    Spacer(modifier = Modifier.height(6.dp))
                    InfoRow("Manufacturer", bleState.deviceInfo.manufacturer ?: "Not exposed")
                    InfoRow("Model", bleState.deviceInfo.modelNumber ?: "Not exposed")
                    InfoRow("Hardware Rev", bleState.deviceInfo.hardwareRevision ?: "Not exposed")
                    InfoRow("Firmware Rev", bleState.deviceInfo.firmwareRevision ?: "Not exposed")
                    InfoRow("Software Rev", bleState.deviceInfo.softwareRevision ?: "Not exposed")
                    InfoRow("Battery (0x2A19)", bleState.deviceInfo.batteryLevelPercent?.let { "$it%" } ?: "Not exposed")
                    if (bleState.services.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                val report = buildGattReport(bleState)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("Thrux GATT Report", report))
                                copiedMessage = "Copied full GATT report (${bleState.services.size} services) to clipboard."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Full GATT Report")
                        }
                        copiedMessage?.let { msg ->
                            Text(msg, style = MaterialTheme.typography.labelSmall, color = StatusConfirmed)
                        }
                    }
                }
            }
        }

        // Paired & already-connected devices
        if (knownDevices.isNotEmpty()) {
            item { SectionHeader(title = "Paired & Connected (${knownDevices.size})") }
            items(knownDevices, key = { "known-${it.address}" }) { device ->
                Surface(
                    onClick = { onConnect(device) },
                    shape = RoundedCornerShape(14.dp),
                    color = Charcoal,
                    border = BorderStroke(
                        1.dp,
                        if (device.isLikelyThrux) AccentCyan else HairlineBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(device.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (device.isLikelyThrux) StatusBadge("Thrux Match", AccentCyan)
                            }
                            Text(device.address, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                        }
                        StatusBadge("Paired", StatusConfirmed)
                    }
                }
            }
        }

        // Transfer validation check
        if (selectedDesign != null) {
            val validation = WatchTransferManager.validate(selectedDesign, bleState)
            item {
                PanelCard {
                    SectionHeader(title = "Direct Transfer Check")
                    when (validation) {
                        TransferValidationResult.Ready -> {
                            Text("Ready for transfer.", color = StatusConfirmed, style = MaterialTheme.typography.bodyMedium)
                        }
                        is TransferValidationResult.Blocked -> {
                            StatusBadge("Export Only", StatusPartial)
                            Text(validation.reason, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                            Text("Recommended: ${validation.recommendedAction}", style = MaterialTheme.typography.bodySmall, color = AccentCyan)
                        }
                    }
                }
            }
        }

        // Scanned devices list
        if (scannedDevices.isNotEmpty()) {
            item { SectionHeader(title = "Nearby BLE Devices (${scannedDevices.size})") }
            items(scannedDevices, key = { it.address }) { device ->
                Surface(
                    onClick = { onConnect(device) },
                    shape = RoundedCornerShape(14.dp),
                    color = Charcoal,
                    border = BorderStroke(
                        1.dp,
                        if (device.isLikelyThrux) AccentCyan else HairlineBorder
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(device.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                if (device.isLikelyThrux) StatusBadge("Thrux Match", AccentCyan)
                            }
                            Text(device.address, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                        }
                        Text("${device.rssi} dBm", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    }
                }
            }
        }

        // Discovered GATT Services
        if (bleState.services.isNotEmpty()) {
            item { SectionHeader(title = "Discovered GATT Services (${bleState.services.size})") }
            items(bleState.services, key = { it.uuid }) { svc ->
                PanelCard {
                    Text(svc.label, style = MaterialTheme.typography.titleMedium)
                    Text(svc.uuid, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    svc.characteristics.forEach { ch ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = VoidBlack,
                            border = BorderStroke(1.dp, HairlineBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ch.label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                                    Text(ch.uuid, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                                    Text(
                                        ch.properties.joinToString(" • ").ifEmpty { "NO PROPS" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AccentCyan
                                    )
                                    ch.lastReadValue?.let { valText ->
                                        Text("Value: $valText", style = MaterialTheme.typography.labelSmall, color = StatusConfirmed)
                                    }
                                }
                                if ("READ" in ch.properties) {
                                    OutlinedButton(
                                        onClick = { onReadCharacteristic(ch.uuid) },
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Text("Read")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Diagnostic log
        if (bleState.diagnosticLog.isNotEmpty()) {
            item {
                PanelCard {
                    SectionHeader(title = "BLE Diagnostic Log (${bleState.diagnosticLog.size})")
                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(
                                ClipData.newPlainText(
                                    "Thrux BLE Log",
                                    bleState.diagnosticLog.joinToString("\n")
                                )
                            )
                            copiedMessage = "Copied ${bleState.diagnosticLog.size} log lines to clipboard."
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy BLE Log")
                    }
                    bleState.diagnosticLog.takeLast(25).forEach { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
        Text(value, style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}

private fun buildGattReport(state: BleSessionState): String = buildString {
    appendLine("Thrux Watch Studio v2.0.0 — GATT Report")
    appendLine("Device: ${state.connectedName ?: "Unknown"} (${state.connectedAddress ?: "N/A"})")
    appendLine("Manufacturer: ${state.deviceInfo.manufacturer ?: "N/A"}")
    appendLine("Model: ${state.deviceInfo.modelNumber ?: "N/A"}")
    appendLine("Hardware Rev: ${state.deviceInfo.hardwareRevision ?: "N/A"}")
    appendLine("Firmware Rev: ${state.deviceInfo.firmwareRevision ?: "N/A"}")
    appendLine("Software Rev: ${state.deviceInfo.softwareRevision ?: "N/A"}")
    appendLine("Battery: ${state.deviceInfo.batteryLevelPercent?.let { "$it%" } ?: "N/A"}")
    appendLine("Services (${state.services.size}):")
    state.services.forEach { svc ->
        appendLine("  - ${svc.uuid} [${svc.label}]")
        svc.characteristics.forEach { ch ->
            val props = ch.properties.joinToString(",")
            val value = ch.lastReadValue?.let { " = $it" } ?: ""
            appendLine("      * ${ch.uuid} ($props)$value")
        }
    }
}
