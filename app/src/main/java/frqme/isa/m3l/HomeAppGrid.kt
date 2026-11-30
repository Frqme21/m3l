package frqme.isa.m3l

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
internal fun HomeAppGrid(
    slots: List<String>,
    apps: List<AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    dropActive: Boolean,
    hoverIndex: Int,
    onAppClick: (String) -> Unit,
    onBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appByPackage = remember(apps) { apps.associateBy { it.packageName } }
    val iconBackground = theme.rowColor.toArgb()
    val iconForeground = theme.accentColor.toArgb()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { onBounds(it.boundsInWindow(clipBounds = false)) },
    ) {
        repeat(4) { row ->
            Row(modifier = Modifier.fillMaxWidth()) {
                repeat(4) { col ->
                    val index = row * 4 + col
                    val packageName = slots.getOrNull(index).orEmpty()
                    val app = appByPackage[packageName]
                    val highlighted = dropActive && index == hoverIndex

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(88.dp)
                            .then(
                                if (highlighted) {
                                    Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(theme.accentColor.copy(alpha = 0.2f))
                                } else {
                                    Modifier
                                },
                            ),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        when {
                            app != null -> {
                                val icon = remember(app.icon, useThemedIcons, iconBackground, iconForeground) {
                                    if (useThemedIcons) {
                                        app.icon.asThemedIcon(iconBackground, iconForeground)
                                    } else {
                                        app.icon
                                    }
                                }
                                HomeAppTile(
                                    app = app,
                                    icon = icon,
                                    inkColor = theme.inkColor,
                                    onClick = { onAppClick(app.packageName) },
                                )
                            }

                            dropActive -> {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp, 68.dp)
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(
                                            if (highlighted) {
                                                theme.accentColor.copy(alpha = 0.42f)
                                            } else {
                                                theme.rowColor.copy(alpha = 0.22f)
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeAppTile(
    app: AppInfo,
    icon: android.graphics.drawable.Drawable,
    inkColor: Color,
    onClick: () -> Unit,
) {
    val image = remember(icon) { icon.toImageBitmap() }

    Column(
        modifier = Modifier.clickable(onClick = onClick, onClickLabel = "Open ${app.label}"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            bitmap = image,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = inkColor,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun DraggingAppPreview(
    app: AppInfo,
    position: Offset,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
) {
    val density = LocalDensity.current
    val iconBackground = theme.rowColor.toArgb()
    val iconForeground = theme.accentColor.toArgb()
    val icon = remember(app.icon, useThemedIcons, iconBackground, iconForeground) {
        if (useThemedIcons) {
            app.icon.asThemedIcon(iconBackground, iconForeground)
        } else {
            app.icon
        }
    }
    val image = remember(icon) { icon.toImageBitmap() }
    val halfWidth = with(density) { 36.dp.toPx() }
    val topOffset = with(density) { 24.dp.toPx() }

    androidx.compose.foundation.layout.Box(
        modifier = Modifier.offset {
            androidx.compose.ui.unit.IntOffset(
                (position.x - halfWidth).roundToInt(),
                (position.y - topOffset).roundToInt(),
            )
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                bitmap = image,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
            )
            Text(
                text = app.label,
                color = theme.inkColor,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}
