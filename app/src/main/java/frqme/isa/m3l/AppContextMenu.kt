package frqme.isa.m3l

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

@Composable
internal fun AppContextMenu(
    app: AppInfo,
    theme: WallpaperTheme,
    onInfo: () -> Unit,
    onUninstall: () -> Unit,
    onAddToHome: () -> Unit,
    dockLabel: String,
    dockIcon: ImageVector,
    onDockAction: () -> Unit,
    onSizeChanged: (IntSize) -> Unit,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = theme.containerColor,
        animationSpec = colorSpec,
        label = "appMenuContainer",
    )
    val rowColor by animateColorAsState(
        targetValue = theme.rowColor,
        animationSpec = colorSpec,
        label = "appMenuRow",
    )
    val inkColor by animateColorAsState(
        targetValue = theme.inkColor,
        animationSpec = colorSpec,
        label = "appMenuInk",
    )
    val accentColor by animateColorAsState(
        targetValue = theme.accentColor,
        animationSpec = colorSpec,
        label = "appMenuAccent",
    )

    Surface(
        modifier = Modifier
            .width(208.dp)
            .clip(RoundedCornerShape(20.dp))
            .onSizeChanged(onSizeChanged),
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        shadowElevation = 14.dp,
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Text(
                text = app.label,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = inkColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            AppMenuRow(
                label = "App info",
                icon = Icons.Outlined.Info,
                rowColor = rowColor,
                inkColor = inkColor,
                accentColor = accentColor,
                onClick = onInfo,
            )
            Spacer(Modifier.height(2.dp))
            AppMenuRow(
                label = "Uninstall",
                icon = Icons.Outlined.Delete,
                rowColor = rowColor,
                inkColor = inkColor,
                accentColor = accentColor,
                onClick = onUninstall,
            )
            Spacer(Modifier.height(2.dp))
            AppMenuRow(
                label = "Add to home",
                icon = Icons.Filled.Add,
                rowColor = rowColor,
                inkColor = inkColor,
                accentColor = accentColor,
                onClick = onAddToHome,
            )
            Spacer(Modifier.height(2.dp))
            AppMenuRow(
                label = dockLabel,
                icon = dockIcon,
                rowColor = rowColor,
                inkColor = inkColor,
                accentColor = accentColor,
                onClick = onDockAction,
            )
        }
    }
}

@Composable
private fun AppMenuRow(
    label: String,
    icon: ImageVector,
    rowColor: Color,
    inkColor: Color,
    accentColor: Color,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .background(rowColor)
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
