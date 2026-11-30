package frqme.isa.m3l

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableDefaults
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import frqme.isa.m3l.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        window.isNavigationBarContrastEnforced = false
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }

        setContent {
            AppTheme {
                M3LScreen()
            }
        }
    }
}

internal enum class DrawerValue { Closed, Open }

@Composable
fun M3LScreen() {
    var menuOpen by remember { mutableStateOf(false) }
    val drawerState = remember { AnchoredDraggableState(DrawerValue.Closed) }
    var selectedThemeIndex by remember { mutableIntStateOf(0) }
    var touchOffset by remember { mutableStateOf(Offset.Zero) }
    var cardSize by remember { mutableStateOf(IntSize.Zero) }

    val selectedTheme = WallpaperThemes[selectedThemeIndex]
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val hapticFeedback = LocalHapticFeedback.current
    val density = LocalDensity.current
    val gestureThresholdPx = with(density) { 56.dp.toPx() }

    val effectsSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
    val drawerSnapSpec = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium,
        visibilityThreshold = 0.001f,
    )
    val drawerFlingBehavior = AnchoredDraggableDefaults.flingBehavior(
        state = drawerState,
        positionalThreshold = { gestureThresholdPx },
        animationSpec = drawerSnapSpec,
    )

    val scrimAlpha by animateFloatAsState(
        targetValue = if (menuOpen) 0.18f else 0f,
        animationSpec = effectsSpec,
        label = "scrimAlpha",
    )

    fun closeDrawer() {
        scope.launch { drawerState.animateTo(DrawerValue.Closed, drawerSnapSpec) }
    }

    // A short pull is enough: commit closed once the net drag passes 56.dp, otherwise
    // return to the open anchor. No nearest-anchor settle, so no huge swipe is needed.
    fun settleDrawer(netDragPx: Float) {
        if (abs(netDragPx) < 0.5f) return
        val target = if (netDragPx > gestureThresholdPx) {
            DrawerValue.Closed
        } else {
            DrawerValue.Open
        }
        scope.launch { drawerState.animateTo(target, drawerSnapSpec) }
    }

    BackHandler(enabled = drawerState.settledValue == DrawerValue.Open) { closeDrawer() }
    BackHandler(enabled = menuOpen) { menuOpen = false }

    fun showStub(label: String) {
        scope.launch { snackbarHostState.showSnackbar("$label is coming soon") }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { _ ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .background(Color.Black),
        ) {
            val safeTopPx = WindowInsets.statusBars.getTop(density).toFloat()
            val safeBottomPx = WindowInsets.navigationBars.getBottom(density).toFloat()
            val padPx = with(density) { 16.dp.toPx() }

            // Use the expected size until onSizeChanged reports the real one so the
            // animation pivot never jumps mid-expansion.
            val expectedWidthPx = minOf(
                constraints.maxWidth * 0.78f,
                with(density) { 300.dp.toPx() },
            )
            val expectedHeightPx = with(density) { 320.dp.toPx() }
            val cardWidthPx = if (cardSize.width > 0) {
                cardSize.width.toFloat()
            } else {
                expectedWidthPx
            }
            val cardHeightPx = if (cardSize.height > 0) {
                cardSize.height.toFloat()
            } else {
                expectedHeightPx
            }

            val minX = padPx
            val maxX = (constraints.maxWidth - padPx - cardWidthPx).coerceAtLeast(minX)
            val minY = safeTopPx + padPx
            val maxY = (constraints.maxHeight - safeBottomPx - padPx - cardHeightPx)
                .coerceAtLeast(minY)

            // Top-right corner starts at the finger; clamping keeps the card on screen.
            val cardX = (touchOffset.x - cardWidthPx).coerceIn(minX, maxX)
            val cardY = touchOffset.y.coerceIn(minY, maxY)

            // Usually (1f, 0f); if edge-clamped, still bloom from the finger point.
            val popupOrigin = TransformOrigin(
                ((touchOffset.x - cardX) / cardWidthPx).coerceIn(0f, 1f),
                ((touchOffset.y - cardY) / cardHeightPx).coerceIn(0f, 1f),
            )

            val popupSpring = spring<Float>(
                dampingRatio = 0.78f,
                stiffness = Spring.StiffnessMediumLow,
            )

            val drawerTravelPx = constraints.maxHeight.coerceAtLeast(1).toFloat()
            val drawerAnchors = remember(drawerTravelPx) {
                DraggableAnchors<DrawerValue> {
                    DrawerValue.Open at 0f
                    DrawerValue.Closed at drawerTravelPx
                }
            }
            SideEffect { drawerState.updateAnchors(drawerAnchors) }

            // Home canvas: hold opens the menu; an upward drag pulls the drawer with the finger.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(menuOpen, drawerState.settledValue) {
                        if (!menuOpen && drawerState.settledValue == DrawerValue.Closed) {
                            detectTapGestures(
                                onLongPress = { offset ->
                                    touchOffset = offset
                                    hapticFeedback.performHapticFeedback(
                                        HapticFeedbackType.LongPress,
                                    )
                                    menuOpen = true
                                },
                            )
                        }
                    }
                    .anchoredDraggable(
                        state = drawerState,
                        orientation = Orientation.Vertical,
                        enabled = !menuOpen &&
                            drawerState.settledValue == DrawerValue.Closed,
                        flingBehavior = drawerFlingBehavior,
                    ),
            ) {
                Wallpaper(theme = selectedTheme, modifier = Modifier.fillMaxSize())
                Clock()
            }

            // Barely-there scrim, interactive only while the menu is open.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .then(
                        if (menuOpen) {
                            Modifier.clickable(
                                indication = null,
                                interactionSource = remember { MutableInteractionSource() },
                                onClickLabel = "Close customization menu",
                            ) { menuOpen = false }
                        } else {
                            Modifier
                        },
                    ),
            )

            // Touch-anchored context menu; it blooms from its top-right corner under the finger.
            AnimatedVisibility(
                visible = menuOpen,
                modifier = Modifier.offset {
                    IntOffset(cardX.roundToInt(), cardY.roundToInt())
                },
                enter = fadeIn(animationSpec = tween(120)) +
                    scaleIn(
                        animationSpec = popupSpring,
                        initialScale = 0.68f,
                        transformOrigin = popupOrigin,
                    ),
                exit = fadeOut(animationSpec = tween(120)) +
                    scaleOut(
                        animationSpec = popupSpring,
                        targetScale = 0.82f,
                        transformOrigin = popupOrigin,
                    ),
            ) {
                HomeContextMenu(
                    selectedTheme = selectedTheme,
                    selectedIndex = selectedThemeIndex,
                    onSelectTheme = { selectedThemeIndex = it },
                    onStub = { label -> showStub(label) },
                    onSizeChanged = { cardSize = it },
                )
            }

            // The drawer is always in the layout and its offset comes from the anchored
            // draggable state, so gestures, release, and interruption all share one source.
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .fillMaxSize()
                    .offset {
                        val offset = drawerState.offset
                        IntOffset(
                            0,
                            (if (offset.isNaN()) drawerTravelPx else offset).roundToInt(),
                        )
                    },
            ) {
                AppDrawer(
                    theme = selectedTheme,
                    drawerState = drawerState,
                    onDismiss = { closeDrawer() },
                    onPullDown = { delta -> drawerState.dispatchRawDelta(delta) },
                    onRelease = { netDragPx -> settleDrawer(netDragPx) },
                )
            }
        }
    }
}

@Composable
private fun Clock() {
    val display = rememberClockDisplay()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = display.time,
                style = TextStyle(
                    fontFamily = FontFamily.Default,
                    fontWeight = FontWeight.Light,
                    fontSize = 96.sp,
                    letterSpacing = (-4).sp,
                    color = Color.White,
                    fontFeatureSettings = "tnum",
                    shadow = Shadow(
                        color = Color.Black.copy(alpha = 0.28f),
                        offset = Offset(0f, 2f),
                        blurRadius = 18f,
                    ),
                ),
            )
            if (display.period != null) {
                Text(
                    text = display.period.orEmpty(),
                    modifier = Modifier.padding(start = 8.dp, bottom = 8.dp),
                    style = TextStyle(
                        fontFamily = FontFamily.Default,
                        fontWeight = FontWeight.Light,
                        fontSize = 28.sp,
                        color = Color.White.copy(alpha = 0.92f),
                        shadow = Shadow(
                            color = Color.Black.copy(alpha = 0.24f),
                            offset = Offset.Zero,
                            blurRadius = 12f,
                        ),
                    ),
                )
            }
        }
        Text(
            text = display.date,
            style = TextStyle(
                fontFamily = FontFamily.Default,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                letterSpacing = 2.sp,
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center,
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.24f),
                    offset = Offset.Zero,
                    blurRadius = 10f,
                ),
            ),
        )
    }
}

@Composable
private fun rememberClockDisplay(): ClockDisplay {
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(1000L - System.currentTimeMillis() % 1_000L)
            value = System.currentTimeMillis()
        }
    }

    val locale = Locale.getDefault()
    val dateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(nowMillis), ZoneId.systemDefault())
    val is24Hour = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    val time = DateTimeFormatter
        .ofPattern(if (is24Hour) "HH:mm" else "h:mm", locale)
        .format(dateTime)
    val period = if (is24Hour) {
        null
    } else {
        DateTimeFormatter.ofPattern("a", locale).format(dateTime)
    }
    val date = DateTimeFormatter
        .ofPattern("EEEE, MMM d", locale)
        .format(dateTime)
        .uppercase(locale)

    return ClockDisplay(time = time, period = period, date = date)
}

@Composable
private fun Wallpaper(theme: WallpaperTheme, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Box(
        modifier = modifier.drawBehind {
            val minDimension = minOf(size.width, size.height)
            drawRect(
                brush = Brush.linearGradient(
                    colors = theme.base,
                    start = Offset.Zero,
                    end = Offset(size.width, size.height),
                ),
            )
            theme.glows.forEach { glow ->
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            glow.color.copy(alpha = glow.alpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * glow.x, size.height * glow.y),
                        radius = minDimension * glow.radius,
                    ),
                    blendMode = BlendMode.Screen,
                )
            }
        },
    )
}

@Composable
private fun HomeContextMenu(
    selectedTheme: WallpaperTheme,
    selectedIndex: Int,
    onSelectTheme: (Int) -> Unit,
    onStub: (String) -> Unit,
    onSizeChanged: (IntSize) -> Unit,
) {
    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val widthSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Dp>()

    val cardColor by animateColorAsState(
        targetValue = selectedTheme.containerColor,
        animationSpec = colorSpec,
        label = "cardColor",
    )
    val rowColor by animateColorAsState(
        targetValue = selectedTheme.rowColor,
        animationSpec = colorSpec,
        label = "rowColor",
    )
    val inkColor by animateColorAsState(
        targetValue = selectedTheme.inkColor,
        animationSpec = colorSpec,
        label = "inkColor",
    )
    val accentColor by animateColorAsState(
        targetValue = selectedTheme.accentColor,
        animationSpec = colorSpec,
        label = "accentColor",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth(0.78f)
            .widthIn(max = 300.dp)
            .clip(RoundedCornerShape(28.dp))
            .onSizeChanged(onSizeChanged),
        shape = RoundedCornerShape(28.dp),
        color = cardColor,
        shadowElevation = 16.dp,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(
                    8.dp,
                    Alignment.CenterHorizontally,
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WallpaperThemes.forEachIndexed { themeIndex, theme ->
                    GradientThumb(
                        theme = theme,
                        selected = selectedIndex == themeIndex,
                        accentColor = accentColor,
                        widthSpec = widthSpec,
                        onClick = { onSelectTheme(themeIndex) },
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            val pillShape = RoundedCornerShape(4.dp)
            val lastPillShape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 4.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp,
            )

            MenuPill(
                label = "Wallpaper & style",
                icon = Icons.Outlined.Palette,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = { onStub("Wallpaper & style") },
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Widgets",
                icon = Icons.Outlined.Widgets,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = { onStub("Widgets") },
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Apps list",
                icon = Icons.Outlined.Apps,
                shape = pillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = { onStub("Apps list") },
            )
            Spacer(Modifier.height(2.dp))
            MenuPill(
                label = "Home settings",
                icon = Icons.Outlined.Settings,
                shape = lastPillShape,
                rowColor = rowColor,
                inkColor = inkColor,
                onClick = { onStub("Home settings") },
            )
        }
    }
}

@Composable
private fun GradientThumb(
    theme: WallpaperTheme,
    selected: Boolean,
    accentColor: Color,
    widthSpec: androidx.compose.animation.core.FiniteAnimationSpec<Dp>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val width by animateDpAsState(
        targetValue = if (selected) 96.dp else 44.dp,
        animationSpec = widthSpec,
        label = "thumbnailWidth",
    )

    val finalModifier = modifier.width(width)

    androidx.compose.foundation.layout.Box(
        modifier = finalModifier
            .height(88.dp)
            .clip(RoundedCornerShape(16.dp))
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        colors = theme.base,
                        start = Offset.Zero,
                        end = Offset(0f, size.height),
                    ),
                )
            }
            .clickable(onClickLabel = "Use ${theme.name} wallpaper", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accentColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun MenuPill(
    label: String,
    icon: ImageVector,
    shape: RoundedCornerShape,
    rowColor: Color,
    inkColor: Color,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(rowColor)
            .clickable(onClickLabel = label, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(16.dp))
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = inkColor,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
            ),
            color = inkColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private data class ClockDisplay(
    val time: String,
    val period: String?,
    val date: String,
)

internal data class WallpaperTheme(
    val name: String,
    val base: List<Color>,
    val glows: List<Glow>,
    val containerColor: Color,
    val rowColor: Color,
    val inkColor: Color,
    val accentColor: Color,
)

internal data class Glow(
    val color: Color,
    val x: Float,
    val y: Float,
    val radius: Float,
    val alpha: Float,
)

private val WallpaperThemes = listOf(
    WallpaperTheme(
        name = "Aurora",
        base = listOf(
            Color(0xFF071A33),
            Color(0xFF253B86),
            Color(0xFF5B3FA8),
        ),
        glows = listOf(
            Glow(Color(0xFF4FE0CC), 0.12f, 0.16f, 0.78f, 0.52f),
            Glow(Color(0xFFC07AFF), 0.88f, 0.38f, 0.82f, 0.46f),
            Glow(Color(0xFF5B8CFF), 0.46f, 0.92f, 0.86f, 0.38f),
        ),
        containerColor = Color(0xFFE8DEF8),
        rowColor = Color(0xFFF6EDFF),
        inkColor = Color(0xFF1E1B2E),
        accentColor = Color(0xFF6750A4),
    ),
    WallpaperTheme(
        name = "Sunset",
        base = listOf(
            Color(0xFF241044),
            Color(0xFF7A2D82),
            Color(0xFFC94F67),
        ),
        glows = listOf(
            Glow(Color(0xFFFFB36B), 0.82f, 0.18f, 0.72f, 0.58f),
            Glow(Color(0xFFFF6F91), 0.18f, 0.46f, 0.80f, 0.48f),
            Glow(Color(0xFF9B6BFF), 0.58f, 0.94f, 0.88f, 0.38f),
        ),
        containerColor = Color(0xFFF9DED7),
        rowColor = Color(0xFFFFF1EB),
        inkColor = Color(0xFF3B1A15),
        accentColor = Color(0xFFC2410C),
    ),
    WallpaperTheme(
        name = "Lagoon",
        base = listOf(
            Color(0xFF032336),
            Color(0xFF0A6878),
            Color(0xFF1F9E9F),
        ),
        glows = listOf(
            Glow(Color(0xFF5FF3D0), 0.16f, 0.22f, 0.76f, 0.54f),
            Glow(Color(0xFF4DB8FF), 0.86f, 0.42f, 0.84f, 0.50f),
            Glow(Color(0xFFB8F28A), 0.52f, 0.90f, 0.82f, 0.36f),
        ),
        containerColor = Color(0xFFD4F3DF),
        rowColor = Color(0xFFEBFBF0),
        inkColor = Color(0xFF123B2A),
        accentColor = Color(0xFF16A34A),
    ),
    WallpaperTheme(
        name = "Orchid",
        base = listOf(
            Color(0xFF1B0D33),
            Color(0xFF552884),
            Color(0xFFA854A0),
        ),
        glows = listOf(
            Glow(Color(0xFFE29BFF), 0.20f, 0.20f, 0.74f, 0.52f),
            Glow(Color(0xFFFFB0A6), 0.84f, 0.44f, 0.78f, 0.44f),
            Glow(Color(0xFF7C6BFF), 0.48f, 0.92f, 0.86f, 0.40f),
        ),
        containerColor = Color(0xFFF5D9F3),
        rowColor = Color(0xFFFFF0FC),
        inkColor = Color(0xFF3B1E3A),
        accentColor = Color(0xFFA854A0),
    ),
)
