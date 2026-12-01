package frqme.isa.m3l

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp

/**
 * The five-slot home dock. Unlike the grid tiles it has no labels, matching
 * Pixel Launcher, and long-press opens the same app menu as the drawer.
 */
@Composable
internal fun HomeDock(
    items: List<String?>,
    apps: List<AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    showBackground: Boolean,
    onAppClick: (String) -> Unit,
    onAppLongPress: (AppInfo, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val appByPackage = remember(apps) { apps.associateBy { it.packageName } }
    val iconBackground = theme.rowColor.toArgb()
    val iconForeground = theme.accentColor.toArgb()

    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(76.dp)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(DOCK_SLOTS) { index ->
                val app = items.getOrNull(index)?.let { appByPackage[it] }
                if (app == null) {
                    Spacer(Modifier.weight(1f))
                } else {
                    DockIcon(
                        app = app,
                        useThemedIcons = useThemedIcons,
                        iconBackground = iconBackground,
                        iconForeground = iconForeground,
                        onClick = onAppClick,
                        onLongPress = onAppLongPress,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showBackground) {
        Surface(
            modifier = modifier.height(76.dp),
            shape = RoundedCornerShape(30.dp),
            color = theme.containerColor.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, theme.inkColor.copy(alpha = 0.06f)),
            shadowElevation = 8.dp,
        ) {
            content()
        }
    } else {
        // Icons keep the same footprint, just without the glass container.
        Box(modifier = modifier.height(76.dp)) {
            content()
        }
    }
}

@Composable
private fun DockIcon(
    app: AppInfo,
    useThemedIcons: Boolean,
    iconBackground: Int,
    iconForeground: Int,
    onClick: (String) -> Unit,
    onLongPress: (AppInfo, Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var pressed by remember { mutableStateOf(false) }
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.32f, stiffness = Spring.StiffnessMedium),
        label = "dockPressScale",
    )

    Box(
        modifier = modifier
            .onGloballyPositioned { coordinates = it }
            .pointerInput(app.packageName) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick(app.packageName) },
                    onLongPress = { position ->
                        val windowPosition = coordinates?.localToWindow(position) ?: position
                        onLongPress(app, windowPosition)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        AppIconImage(
            app = app,
            useThemedIcons = useThemedIcons,
            themedBackground = iconBackground,
            themedForeground = iconForeground,
            modifier = Modifier
                .size(56.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                },
        )
    }
}

@Composable
internal fun HomePageIndicator(
    pageCount: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { page ->
            val selected = page == currentPage
            val width by animateDpAsState(
                targetValue = if (selected) 16.dp else 6.dp,
                animationSpec = spring(
                    dampingRatio = 0.42f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
                label = "pageDotWidth",
            )
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (selected) 0.95f else 0.5f)),
            )
        }
    }
}
