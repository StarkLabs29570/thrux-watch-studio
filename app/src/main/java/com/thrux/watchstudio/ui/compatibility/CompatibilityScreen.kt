package com.thrux.watchstudio.ui.compatibility

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.core.design.AccentCyan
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
import com.thrux.watchstudio.core.model.SupportStatus
import com.thrux.watchstudio.core.model.ThruxCompatibilityCatalog

@Composable
fun CompatibilityScreen() {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("VERIFICATION MATRIX", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                Text("GOBOULT Thrux Compatibility", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Confirmed facts are strictly separated from unverified hardware details and unsupported firmware actions.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        items(ThruxCompatibilityCatalog.items) { item ->
            val badgeColor = when (item.status) {
                SupportStatus.CONFIRMED -> StatusConfirmed
                SupportStatus.PARTIAL -> StatusPartial
                SupportStatus.UNSUPPORTED -> StatusUnsupported
                SupportStatus.REQUIRES_HARDWARE -> StatusUnknown
            }
            PanelCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(item.category.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    StatusBadge(item.status.label, badgeColor)
                }
                Text(item.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(item.detail, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                Text("Basis: ${item.evidence}", style = MaterialTheme.typography.labelSmall, color = AccentCyan)
            }
        }

        item {
            PanelCard {
                SectionHeader(title = "Manual Workflow via GOBOULT Fit")
                val steps = listOf(
                    "1. Design your watch face in the 360×360 Watch Face Editor.",
                    "2. Tap Export → \"360×360 PNG/JPEG (GOBOULT Fit Wallpaper)\".",
                    "3. Open the official GOBOULT Fit app on your Android phone.",
                    "4. Go to Device → Dial Library → Custom / DIY Watch Face.",
                    "5. Choose the exported 360×360 image from your gallery.",
                    "6. Position the watch's built-in clock overlay and tap Sync / Apply."
                )
                steps.forEach { step ->
                    Text(step, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                }
            }
        }
    }
}
