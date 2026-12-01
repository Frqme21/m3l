package frqme.isa.m3l

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

private const val FOLDER_COLUMNS = 4
private const val FOLDER_ROWS = 3
private const val FOLDER_ITEMS_PER_PAGE = FOLDER_COLUMNS * FOLDER_ROWS

private val FolderRowHeight = 84.dp
private val FolderTitleHeight = 52.dp
private val FolderDotsHeight = 22.dp

/**
 * The expanded folder, Launcher3 style: a rounded panel that opens about the
 * folder icon, shows the folder title, a 4-column paged grid of icons, and page
 * dots when the folder holds more than one page.
 *
 * [hidden] keeps the panel composed (so a drag that started on one of its icons
 * keeps receiving pointer events) while fading it out to reveal the home grid
 * as the drop target.
 */
@Composable
internal fun FolderPanel(
    folder: HomeItem.Folder,
    apps: List<AppInfo>,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    panelWidth: Dp,
    iconCenter: Offset,
    hidden: Boolean,
    onAppClick: (String) -> Unit,
    onRename: (String) -> Unit,
    onItemDragStart: (AppInfo, Offset) -> Unit,
    onItemDragMove: (Offset) -> Unit,
    onItemDragEnd: (Offset) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val appByPackage = remember(apps) { apps.associateBy { it.packageName } }
    val folderApps = remember(folder.packageNames, appByPackage) {
        folder.packageNames.mapNotNull { appByPackage[it] }
    }
    val pageCount = maxOf(
        1,
        (folderApps.size + FOLDER_ITEMS_PER_PAGE - 1) / FOLDER_ITEMS_PER_PAGE,
    )
    val rows = ((minOf(folderApps.size, FOLDER_ITEMS_PER_PAGE) + FOLDER_COLUMNS - 1) /
        FOLDER_COLUMNS).coerceIn(1, FOLDER_ROWS)
    val showDots = pageCount > 1
    val panelHeight = FolderTitleHeight + FolderRowHeight * rows +
        (if (showDots) FolderDotsHeight else 6.dp) + 8.dp

    val pagerState = rememberPagerState(pageCount = { pageCount })
    LaunchedEffect(pageCount) {
        if (pagerState.currentPage > pageCount - 1) {
            pagerState.scrollToPage(pageCount - 1)
        }
    }

    val colorSpec = MaterialTheme.motionScheme.defaultEffectsSpec<Color>()
    val containerColor by animateColorAsState(
        targetValue = theme.containerColor,
        animationSpec = colorSpec,
        label = "folderContainer",
    )
    val inkColor by animateColorAsState(
        targetValue = theme.inkColor,
        animationSpec = colorSpec,
        label = "folderInk",
    )
    val accentColor by animateColorAsState(
        targetValue = theme.accentColor,
        animationSpec = colorSpec,
        label = "folderAccent",
    )
    val panelAlpha by animateFloatAsState(
        targetValue = if (hidden) 0f else 1f,
        animationSpec = tween(140),
        label = "folderPanelAlpha",
    )

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val panelWidthPx = with(density) { panelWidth.toPx() }
        val panelHeightPx = with(density) { panelHeight.toPx() }
        val safeTop = WindowInsets.statusBars.getTop(density).toFloat()
        val safeBottom = WindowInsets.navigationBars.getBottom(density).toFloat()
        val margin = with(density) { 12.dp.toPx() }
        val left = (constraints.maxWidth - panelWidthPx) / 2f
        val top = (iconCenter.y - panelHeightPx / 2f).coerceIn(
            safeTop + margin,
            (constraints.maxHeight - safeBottom - panelHeightPx - margin)
                .coerceAtLeast(safeTop + margin),
        )

        Surface(
            modifier = Modifier
                .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                .width(panelWidth)
                .height(panelHeight)
                .alpha(panelAlpha)
                // Taps on the panel's empty space should not reach the dismiss
                // scrim underneath it.
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() },
                ) {},
            shape = RoundedCornerShape(30.dp),
            color = containerColor,
            shadowElevation = 18.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                FolderTitle(
                    name = folder.name,
                    inkColor = inkColor,
                    accentColor = accentColor,
                    onRename = onRename,
                )

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FolderRowHeight * rows),
                ) { page ->
                    Column(modifier = Modifier.fillMaxSize()) {
                        repeat(rows) { row ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                            ) {
                                repeat(FOLDER_COLUMNS) { col ->
                                    val index = page * FOLDER_ITEMS_PER_PAGE +
                                        row * FOLDER_COLUMNS + col
                                    val app = folderApps.getOrNull(index)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (app != null) {
                                            FolderAppTile(
                                                app = app,
                                                theme = theme,
                                                useThemedIcons = useThemedIcons,
                                                onClick = { onAppClick(app.packageName) },
                                                onDragStart = onItemDragStart,
                                                onDragMove = onItemDragMove,
                                                onDragEnd = onItemDragEnd,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (showDots) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(FolderDotsHeight),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(pageCount) { page ->
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (page == pagerState.currentPage) {
                                            accentColor
                                        } else {
                                            inkColor.copy(alpha = 0.22f)
                                        },
                                    ),
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun FolderTitle(
    name: String,
    inkColor: Color,
    accentColor: Color,
    onRename: (String) -> Unit,
) {
    var editing by remember(name) { mutableStateOf(false) }
    var draft by remember(name) { mutableStateOf(name) }
    var hasFocused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current

    fun commit() {
        onRename(draft.trim().ifEmpty { DEFAULT_FOLDER_NAME })
    }

    LaunchedEffect(editing) {
        if (editing) focusRequester.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(FolderTitleHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (editing) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            hasFocused = true
                        } else if (hasFocused) {
                            commit()
                            hasFocused = false
                            editing = false
                        }
                    },
                singleLine = true,
                textStyle = TextStyle(
                    color = inkColor,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center,
                ),
                cursorBrush = SolidColor(accentColor),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        commit()
                        focusManager.clearFocus()
                    },
                ),
            )
        } else {
            Text(
                text = name,
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .clickable(onClickLabel = "Rename folder") {
                        draft = name
                        editing = true
                    },
                color = inkColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FolderAppTile(
    app: AppInfo,
    theme: WallpaperTheme,
    useThemedIcons: Boolean,
    onClick: () -> Unit,
    onDragStart: (AppInfo, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: (Offset) -> Unit,
) {
    val gesture = rememberAppIconGesture(
        key = app.packageName,
        onClick = onClick,
        onDragStart = { position -> onDragStart(app, position) },
        onDragMove = onDragMove,
        onDragEnd = onDragEnd,
    )

    Column(
        modifier = gesture.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIconImage(
            app = app,
            useThemedIcons = useThemedIcons,
            themedBackground = theme.rowColor.toArgb(),
            themedForeground = theme.inkColor.toArgb(),
            modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = app.label,
            color = theme.inkColor,
            fontFamily = LocalHomeFont.current,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
