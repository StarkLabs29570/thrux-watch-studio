package com.thrux.watchstudio.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.BuildConfig
import com.thrux.watchstudio.core.design.PanelCard
import com.thrux.watchstudio.core.design.SectionHeader
import com.thrux.watchstudio.core.design.TextPrimary
import com.thrux.watchstudio.core.design.TextSecondary
import com.thrux.watchstudio.core.design.TextTertiary
import com.thrux.watchstudio.core.design.VoidBlack
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import com.thrux.watchstudio.data.repository.AppSettings

@Composable
fun SettingsScreen(
    settings: AppSettings,
    onToggleCircularMask: (Boolean) -> Unit
) {
    val activeProfile = SupportedWatchProfiles.all.firstOrNull { it.id == settings.selectedProfileId }
        ?: SupportedWatchProfiles.GOBOULT_THRUX

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("CONFIGURATION", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                Text("Settings", style = MaterialTheme.typography.headlineSmall)
            }
        }

        item {
            PanelCard {
                SectionHeader(title = "Target Watch Profile")
                Text(activeProfile.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "Canvas: ${activeProfile.widthPx}×${activeProfile.heightPx} px • " +
                        if (activeProfile.isCircular) "Circular" else "Rectangular",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Companion App: ${activeProfile.companionApp}", style = MaterialTheme.typography.bodySmall)
                Text("Bluetooth: ${activeProfile.bluetoothVersion}", style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            PanelCard {
                SectionHeader(title = "Editor Display")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Circular Watch Mask", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Clip previews to a round 1.39\" bezel matching the GOBOULT Thrux.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(
                        checked = settings.showCircularMask,
                        onCheckedChange = onToggleCircularMask
                    )
                }
            }
        }

        item {
            PanelCard {
                SectionHeader(title = "Architecture & Privacy")
                Text("Offline-First Storage", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    "All watch faces, layers, and settings are stored locally using Room Database and DataStore. " +
                        "No cloud account or internet connection is required.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}
