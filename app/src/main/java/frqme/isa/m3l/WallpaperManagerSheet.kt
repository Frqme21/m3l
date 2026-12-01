package frqme.isa.m3l

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

/**
 * Wallpaper manager: add photos, reorder them, apply one, or drag one onto a
 * slot so it appears in the long-press menu carousel.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WallpaperManagerSheet(
    theme: WallpaperTheme,
    wallpapers: List<HomeWallpaper>,
    slots: List<String>,
    selectedId: String,
    iconShape: HomeIconShape,
    accent: HomeAccent,
    font: HomeFont,
    onSelect: (HomeWallpaper) -> Unit,
    onSlotsChange: (List<String>) -> Unit,
    onImport: (HomeWallpaper) -> Unit,
    onRemove: (HomeWallpaper) -> Unit,
    onMove: (from: Int, to: Int) -> Unit,
    onIconShapeChange: (HomeIconShape) -> Unit,
    onAccentChange: (HomeAccent) -> Unit,
    onFontChange: (HomeFont) -> Unit,
    themeMode: HomeThemeMode,
    onThemeModeChange: (HomeThemeMode) -> Unit,
    dockBackground: Boolean,
    onDockBackgroundChange: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slotBounds = remember { mutableStateMapOf<Int, Rect>() }
    var draggingId by remember { mutableStateOf<String?>(null) }
    var dragPosition by remember { mutableStateOf(Offset.Zero) }
    var importing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) {
            importing = false
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            importPhotoWallpaper(context, uri)?.let(onImport)
            importing = false
        }
    }

    fun assignToSlot(wallpaperId: String, index: Int) {
        val next = slots.toMutableList()
        while (next.size < WallpaperSlotCount) next += wallpaperId
        val existing = next.indexOf(wallpaperId)
        if (existing >= 0) next.removeAt(existing)
        next.add(index.coerceIn(0, WallpaperSlotCount - 1), wallpaperId)
        onSlotsChange(next.distinct().take(WallpaperSlotCount))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = theme.containerColor,
        contentColor = theme.inkColor,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Text(
                text = "Wallpaper & style",
                style = MaterialTheme.typography.headlineSmall,
                color = theme.inkColor,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Drag a wallpaper onto a slot to pin it to the hold menu. " +
                    "Tap one to apply it.",
                style = MaterialTheme.typography.bodySmall,
                color = theme.inkColor.copy(alpha = 0.6f),
            )

            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(WallpaperSlotCount) { index ->
                    val id = slots.getOrNull(index)
                    val wallpaper = wallpapers.firstOrNull { it.id == id }
                    val highlighted = draggingId != null &&
                        slotBounds[index]?.contains(dragPosition) == true
                    val shape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(74.dp)
                            .clip(shape)
                            .background(
                                if (wallpaper != null) {
                                    theme.rowColor
                                } else {
                                    theme.inkColor.copy(alpha = 0.06f)
                                },
                            )
                            .border(
                                width = if (highlighted) 2.dp else 1.dp,
                                color = if (highlighted) {
                                    theme.accentColor
                                } else {
                                    theme.inkColor.copy(alpha = 0.16f)
                                },
                                shape = shape,
                            )
                            .onGloballyPositioned { slotBounds[index] = it.boundsInWindow() }
                            .clickable(enabled = wallpaper != null) {
                                wallpaper?.let(onSelect)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (wallpaper != null) {
                            WallpaperPreview(
                                wallpaper = wallpaper,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(4.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleLarge,
                                color = theme.inkColor.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            WallpaperActionRow(
                theme = theme,
                label = if (importing) "Importing…" else "Add wallpaper",
                leading = {
                    Icon(
                        imageVector = Icons.Outlined.AddPhotoAlternate,
                        contentDescription = null,
                        tint = theme.accentColor,
                        modifier = Modifier.size(20.dp),
                    )
                },
                onClick = {
                    importing = true
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                    )
                },
            )

            Spacer(Modifier.height(10.dp))

            Column {
                wallpapers.forEachIndexed { index, wallpaper ->
                    WallpaperRow(
                        theme = theme,
                        wallpaper = wallpaper,
                        selected = wallpaper.id == selectedId,
                        canMoveUp = index > 0,
                        canMoveDown = index < wallpapers.lastIndex,
                        canRemove = wallpapers.size > 1,
                        onApply = { onSelect(wallpaper) },
                        onMoveUp = { onMove(index, index - 1) },
                        onMoveDown = { onMove(index, index + 1) },
                        onRemove = { onRemove(wallpaper) },
                        onDragStart = { position ->
                            draggingId = wallpaper.id
                            dragPosition = position
                        },
                        onDrag = { amount -> dragPosition += amount },
                        onDragEnd = {
                            val target = slotBounds.entries
                                .firstOrNull { it.value.contains(dragPosition) }
                                ?.key
                            if (target != null) assignToSlot(wallpaper.id, target)
                            draggingId = null
                        },
                    )
                    Spacer(Modifier.height(6.dp))
                }
            }

            Spacer(Modifier.height(18.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(theme.inkColor.copy(alpha = 0.1f)),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Style",
                style = MaterialTheme.typography.titleSmall,
                color = theme.accentColor,
            )
            Spacer(Modifier.height(10.dp))
            StyleSection(
                theme = theme,
                iconShape = iconShape,
                accent = accent,
                font = font,
                themeMode = themeMode,
                onIconShapeChange = onIconShapeChange,
                onAccentChange = onAccentChange,
                onFontChange = onFontChange,
                onThemeModeChange = onThemeModeChange,
                dockBackground = dockBackground,
                onDockBackgroundChange = onDockBackgroundChange,
            )
        }
    }
}

@Composable
private fun StyleSection(
    theme: WallpaperTheme,
    iconShape: HomeIconShape,
    accent: HomeAccent,
    font: HomeFont,
    themeMode: HomeThemeMode,
    onIconShapeChange: (HomeIconShape) -> Unit,
    onAccentChange: (HomeAccent) -> Unit,
    onFontChange: (HomeFont) -> Unit,
    onThemeModeChange: (HomeThemeMode) -> Unit,
    dockBackground: Boolean,
    onDockBackgroundChange: (Boolean) -> Unit,
) {
    StyleLabel("Appearance", theme)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HomeThemeMode.entries.forEach { option ->
            StyleChip(
                label = option.label,
                selected = option == themeMode,
                theme = theme,
                onClick = { onThemeModeChange(option) },
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    StyleLabel("Dock background", theme)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StyleChip(
            label = "On",
            selected = dockBackground,
            theme = theme,
            onClick = { onDockBackgroundChange(true) },
        )
        StyleChip(
            label = "Off",
            selected = !dockBackground,
            theme = theme,
            onClick = { onDockBackgroundChange(false) },
        )
    }

    Spacer(Modifier.height(14.dp))
    StyleLabel("Icon shape", theme)
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        HomeIconShape.entries.forEach { option ->
            StyleChip(
                label = option.label,
                selected = option == iconShape,
                theme = theme,
                onClick = { onIconShapeChange(option) },
            )
        }
    }

    Spacer(Modifier.height(14.dp))
    StyleLabel("Accent", theme)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        HomeAccent.entries.forEach { option ->
            val swatch = option.color ?: if (option == HomeAccent.Matugen) {
                theme.matugenPrimary()
            } else {
                theme.accentColor
            }
            val selected = option == accent
            Column(
                modifier = Modifier
                    .width(58.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = { onAccentChange(option) })
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) {
                                theme.inkColor
                            } else {
                                theme.inkColor.copy(alpha = 0.2f)
                            },
                            shape = CircleShape,
                        ),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        theme.inkColor
                    } else {
                        theme.inkColor.copy(alpha = 0.55f)
                    },
                    maxLines = 1,
                )
            }
        }
    }

    Spacer(Modifier.height(14.dp))
    StyleLabel("Font", theme)
    Spacer(Modifier.height(8.dp))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        HomeFont.entries.forEach { option ->
            StyleChip(
                label = option.label,
                selected = option == font,
                theme = theme,
                onClick = { onFontChange(option) },
            )
        }
    }
}

@Composable
private fun StyleLabel(text: String, theme: WallpaperTheme) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = theme.inkColor.copy(alpha = 0.6f),
    )
}

@Composable
private fun StyleChip(
    label: String,
    selected: Boolean,
    theme: WallpaperTheme,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) theme.accentColor else theme.rowColor,
        border = BorderStroke(
            1.dp,
            if (selected) Color.Transparent else theme.inkColor.copy(alpha = 0.12f),
        ),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) theme.containerColor else theme.inkColor,
        )
    }
}

@Composable
private fun WallpaperRow(
    theme: WallpaperTheme,
    wallpaper: HomeWallpaper,
    selected: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    canRemove: Boolean,
    onApply: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
) {
    var rowPosition by remember(wallpaper.id) { mutableStateOf(Offset.Zero) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) theme.accentColor.copy(alpha = 0.14f) else theme.rowColor,
            )
            .onGloballyPositioned { rowPosition = it.positionInWindow() }
            .pointerInput(wallpaper.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { local -> onDragStart(rowPosition + local) },
                    onDrag = { change, amount ->
                        change.consume()
                        onDrag(amount)
                    },
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragEnd,
                )
            }
            .clickable(onClick = onApply)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WallpaperPreview(
            wallpaper = wallpaper,
            modifier = Modifier
                .size(width = 56.dp, height = 40.dp)
                .clip(RoundedCornerShape(10.dp)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = wallpaper.name,
                style = MaterialTheme.typography.bodyLarge,
                color = theme.inkColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = if (wallpaper.kind == WallpaperKind.Photo) "Photo" else "Built-in",
                style = MaterialTheme.typography.labelSmall,
                color = theme.inkColor.copy(alpha = 0.5f),
            )
        }
        if (selected) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = "Applied",
                tint = theme.accentColor,
                modifier = Modifier.size(18.dp),
            )
        }
        RowIcon(
            icon = Icons.Outlined.ArrowUpward,
            description = "Move up",
            tint = theme.inkColor.copy(alpha = if (canMoveUp) 0.7f else 0.2f),
            enabled = canMoveUp,
            onClick = onMoveUp,
        )
        RowIcon(
            icon = Icons.Outlined.ArrowDownward,
            description = "Move down",
            tint = theme.inkColor.copy(alpha = if (canMoveDown) 0.7f else 0.2f),
            enabled = canMoveDown,
            onClick = onMoveDown,
        )
        RowIcon(
            icon = Icons.Outlined.Delete,
            description = "Remove wallpaper",
            tint = theme.accentColor.copy(alpha = if (canRemove) 1f else 0.2f),
            enabled = canRemove,
            onClick = onRemove,
        )
    }
}

@Composable
private fun RowIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    tint: androidx.compose.ui.graphics.Color,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = tint,
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun WallpaperActionRow(
    theme: WallpaperTheme,
    label: String,
    leading: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(theme.rowColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = theme.inkColor,
        )
    }
}
