package com.thrux.watchstudio.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.ble.BleConnectionState
import com.thrux.watchstudio.ble.BleSessionState
import com.thrux.watchstudio.core.design.AccentCyan
import com.thrux.watchstudio.core.design.AccentPlatinum
import com.thrux.watchstudio.core.design.Charcoal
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
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.ui.editor.WatchFaceCanvas

@Composable
fun DashboardScreen(
    selectedDesign: WatchFaceDesign?,
    recentDesigns: List<WatchFaceDesign>,
    bleState: BleSessionState,
    showCircularMask: Boolean,
    onOpenEditor: (String?) -> Unit,
    onCreateNew: () -> Unit,
    onOpenDeviceManager: () -> Unit,
    onOpenCompatibility: () -> Unit
) {
    val profile = SupportedWatchProfiles.GOBOULT_THRUX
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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "THRUX STUDIO",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextTertiary
                )
                Text(
                    text = "Watch Customisation",
                    style = MaterialTheme.typography.displaySmall
                )
            }
        }

        // Device status card
        item {
            PanelCard(onClick = onOpenDeviceManager) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (bleState.connectionState == BleConnectionState.CONNECTED) {
                                Icons.Outlined.BluetoothConnected
                            } else {
                                Icons.Outlined.Bluetooth
                            },
                            contentDescription = null,
                            tint = if (bleState.connectionState == BleConnectionState.CONNECTED) AccentCyan else TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = bleState.connectedName ?: profile.displayName,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "${profile.widthPx}×${profile.heightPx} • ${profile.bluetoothVersion.substringBefore(" (")}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    StatusBadge(
                        label = bleState.connectionState.label,
                        color = statusColor
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.BatteryStd,
                            contentDescription = null,
                            tint = TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = bleState.deviceInfo.batteryLevelPercent?.let { "Battery $it%" }
                                ?: "Battery: Not read",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                    Text(
                        text = bleState.deviceInfo.firmwareRevision?.let { "FW $it" }
                            ?: "FW: Requires BLE read",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextTertiary
                    )
                }
            }
        }

        // Selected watch face hero card
        item {
            SectionHeader(title = "Active Watch Face")
            Spacer(modifier = Modifier.height(8.dp))
            PanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(modifier = Modifier.size(132.dp)) {
                        if (selectedDesign != null) {
                            WatchFaceCanvas(
                                design = selectedDesign,
                                showCircularMask = showCircularMask,
                                liveClock = true,
                                batteryPercent = bleState.deviceInfo.batteryLevelPercent
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(66.dp))
                                    .background(VoidBlack)
                            )
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = selectedDesign?.name ?: "No design selected",
                            style = MaterialTheme.typography.headlineSmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = selectedDesign?.let {
                                "${it.category.label} • ${it.layers.size} layers"
                            } ?: "Create a custom 360×360 dial to get started.",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpenEditor(selectedDesign?.id) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = AccentPlatinum,
                                    contentColor = VoidBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Edit")
                            }
                            OutlinedButton(
                                onClick = onCreateNew,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New")
                            }
                        }
                    }
                }
            }
        }

        // Honest transfer notice
        item {
            PanelCard(onClick = onOpenCompatibility) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.VerifiedUser,
                        contentDescription = null,
                        tint = StatusPartial,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Transfer Mode: Export → GOBOULT Fit",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Direct BLE push is disabled because GOBOULT Thrux uses a closed proprietary protocol. Tap to inspect full compatibility report.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Recently edited themes
        item {
            SectionHeader(title = "Recently Edited")
            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(recentDesigns, key = { it.id }) { design ->
                    Column(
                        modifier = Modifier
                            .width(124.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Charcoal)
                            .clickable { onOpenEditor(design.id) }
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WatchFaceCanvas(
                            design = design,
                            modifier = Modifier.size(92.dp),
                            showCircularMask = showCircularMask,
                            liveClock = false
                        )
                        Text(
                            text = design.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = design.category.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}
