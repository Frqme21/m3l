package frqme.isa.m3l

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

private const val PREFS_NAME = "m3l_settings"
private const val KEY_THEMED_ICONS = "themed_icons"

internal fun loadThemedIcons(context: Context): Boolean =
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getBoolean(KEY_THEMED_ICONS, false)

internal fun saveThemedIcons(context: Context, enabled: Boolean) {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_THEMED_ICONS, enabled)
        .apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeSettingsSheet(
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    onUseThemedIconsChange: (Boolean) -> Unit,
    onOpenWallpaperManager: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.containerColor,
        contentColor = theme.inkColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Home settings",
                style = MaterialTheme.typography.headlineSmall,
                color = theme.inkColor,
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Wallpaper",
                style = MaterialTheme.typography.titleSmall,
                color = theme.accentColor,
            )

            Spacer(Modifier.height(8.dp))

            IconPackOption(
                label = "Manage wallpapers",
                theme = theme,
                selected = false,
                showRadio = false,
                onClick = onOpenWallpaperManager,
            )

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Style",
                style = MaterialTheme.typography.titleSmall,
                color = theme.accentColor,
            )

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.rowColor.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Theme, icons and shape options are coming soon.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = theme.inkColor.copy(alpha = 0.55f),
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "Icon pack",
                style = MaterialTheme.typography.titleSmall,
                color = theme.accentColor,
            )

            Spacer(Modifier.height(8.dp))

            IconPackOption(
                label = "Android system icons",
                theme = theme,
                selected = !useThemedIcons,
                onClick = { onUseThemedIconsChange(false) },
            )

            Spacer(Modifier.height(4.dp))

            IconPackOption(
                label = "Themed system icons",
                theme = theme,
                selected = useThemedIcons,
                onClick = { onUseThemedIconsChange(true) },
            )
        }
    }
}

@Composable
private fun IconPackOption(
    label: String,
    theme: WallpaperTheme,
    selected: Boolean,
    showRadio: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (selected) {
                    theme.accentColor.copy(alpha = 0.14f)
                } else {
                    theme.rowColor.copy(alpha = 0.55f)
                },
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = theme.inkColor,
            modifier = Modifier.weight(1f),
        )
        if (showRadio) {
            RadioButton(
                selected = selected,
                onClick = onClick,
                colors = RadioButtonDefaults.colors(
                    selectedColor = theme.accentColor,
                    unselectedColor = theme.inkColor.copy(alpha = 0.4f),
                ),
            )
        } else {
            Text(
                text = "Manage",
                style = MaterialTheme.typography.labelLarge,
                color = theme.accentColor,
            )
        }
    }
}
