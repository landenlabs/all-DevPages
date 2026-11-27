package com.landenlabs.all_devpages.app

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.landenlabs.all_devpages.ui.theme.LocalDevColors
import com.landenlabs.all_devpages.ui.theme.Palette
import com.landenlabs.all_devpages.ui.theme.ThemeMode
import com.landenlabs.all_devpages.ui.theme.cardColor
import com.landenlabs.all_devpages.ui.theme.contrastRatio

/** Theme picker: light / dark / system and dynamic / brand / high-contrast palettes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(app: AppState, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 32.dp)) {
            Text("Appearance", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(16.dp))
            Text("Mode", style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(6.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { i, m ->
                    SegmentedButton(
                        selected = app.themeMode == m,
                        onClick = { app.updateTheme(mode = m) },
                        shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                    ) { Text(m.label) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Palette", style = MaterialTheme.typography.labelLarge)
            Palette.entries.forEach { p ->
                val enabled = p != Palette.DYNAMIC || Build.VERSION.SDK_INT >= 31
                Row(
                    Modifier.fillMaxWidth().selectable(app.palette == p, enabled, Role.RadioButton) { app.updateTheme(palette = p) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(app.palette == p, onClick = null, enabled = enabled)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(p.label, style = MaterialTheme.typography.bodyLarge)
                        Text(if (enabled) p.description else "Needs Android 12", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            val ratio = contrastRatio(MaterialTheme.colorScheme.primary, cardColor())
            Text(
                "Value text contrast now: ${"%.1f".format(ratio)}:1 (target ${LocalDevColors.current.minText}:1). " +
                    "Full report: Resources › Theme colors.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
