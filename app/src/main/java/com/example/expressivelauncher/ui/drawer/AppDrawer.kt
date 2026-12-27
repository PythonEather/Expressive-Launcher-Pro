@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.example.expressivelauncher.ui.drawer

import androidx.compose.material3.MenuDefaults
import com.example.expressivelauncher.ui.components.softGlassOn
import com.example.expressivelauncher.ui.components.softColor
import com.example.expressivelauncher.ui.components.softGlass
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.hyperSoftLight
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import com.example.expressivelauncher.ui.components.hyperGlass
import com.example.expressivelauncher.ui.components.HyperSettingsIcon
import com.example.expressivelauncher.ui.components.behindBlurSource
import com.example.expressivelauncher.ui.components.blurredBehind
import com.example.expressivelauncher.ui.components.rememberBehindBlur
import com.example.expressivelauncher.ui.components.stillBlur
import com.example.expressivelauncher.ui.theme.accentColors
import com.example.expressivelauncher.data.displayLabel
import com.example.expressivelauncher.ui.settings.panelColor
import com.example.expressivelauncher.ui.components.glassEdge
import com.example.expressivelauncher.ui.components.ThemedSurface
import com.example.expressivelauncher.ui.components.accentGlow
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import com.example.expressivelauncher.ui.components.fadeUnderNavigationBar
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxHeight as fillHeight
import com.example.expressivelauncher.ui.settings.Blob
import com.example.expressivelauncher.ui.settings.BlobBadge
import com.example.expressivelauncher.ui.settings.shape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.pointer.PointerEventPass
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.DrawerSort
import com.example.expressivelauncher.data.DrawerStyle
import com.example.expressivelauncher.data.SearchEngines
import com.example.expressivelauncher.data.SearchLogic
import com.example.expressivelauncher.data.SearchPosition
import com.example.expressivelauncher.ui.LocalFx
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.AppLabel
import com.example.expressivelauncher.ui.components.bouncyClickable
import com.example.expressivelauncher.ui.components.GlassPanel
import com.example.expressivelauncher.ui.components.LocalBackdrop
import com.example.expressivelauncher.ui.components.backdropSource
import com.example.expressivelauncher.ui.components.rememberBackdrop
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Button
import com.example.expressivelauncher.ui.home.DrawerState
import com.example.expressivelauncher.ui.home.HomeActions
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppDrawer(
    vm: LauncherViewModel,
    drawer: DrawerState,
    screenHeightPx: Float,
    searchRequest: Int,
    actions: HomeActions,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    picked: Set<String>,
    onPick: (AppInfo) -> Unit,
    onClearPicked: () -> Unit,
    onAddPicked: () -> Unit,
    menuOpen: Boolean,
    /** Снимок списка: его размывают панель отмеченных приложений и меню приложения. */
    drawerBackdrop: com.example.expressivelauncher.ui.components.Backdrop,
) {
    androidx.compose.runtime.SideEffect { com.example.expressivelauncher.data.Diagnostics.composed("App drawer") }
    val settings = LocalSettings.current
    val apps by vm.drawerApps.collectAsState()
    val motion = MaterialTheme.motionScheme
    val spatial = motion.defaultSpatialSpec<Float>()
    val keyboard = LocalSoftwareKeyboardController.current
    val isGlassTheme = false // no iOS App Library; glass uses the Android drawer
    val focus = remember { FocusRequester() }
    var query by remember { mutableStateOf("") }
    var overflow by remember { mutableStateOf(false) }

    val engine = SearchEngines[settings.searchEngine.coerceIn(SearchEngines.indices)]

    // Фокус на поиск: по нажатию на капсулу на рабочем столе или автоматически (настройка)
    LaunchedEffect(searchRequest, isGlassTheme) {
        if (!isGlassTheme && searchRequest > 0) {
            delay(120)
            if (drawer.progress > 0.5f) runCatching { focus.requestFocus() }
        }
    }
    val focusManager = LocalFocusManager.current
    val autoKeyboard = settings.autoKeyboard
    val drawerScope = rememberCoroutineScope()
    val liveSpatial by rememberUpdatedState(spatial)
    LaunchedEffect(autoKeyboard, isGlassTheme) {
        snapshotFlow { drawer.progress >= 0.999f }.distinctUntilChanged().collect { open ->
            if (!isGlassTheme && open && autoKeyboard) runCatching { focus.requestFocus() }
        }
    }
    // Меню остаётся в композиции и после закрытия, поэтому поиск сбрасываем сами
    LaunchedEffect(Unit) {
        snapshotFlow { drawer.progress <= 0.001f }.distinctUntilChanged().collect { closed ->
            if (closed) {
                query = ""
                overflow = false
                keyboard?.hide()
                focusManager.clearFocus(force = true)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { keyboard?.hide() } }
    // Клавиатура не должна висеть над анимацией запуска и ждать пользователя при возвращении
    // В режиме отметок касание и долгое нажатие только отмечают приложение
    val picking = picked.isNotEmpty()
    val context = androidx.compose.ui.platform.LocalContext.current
    val accent = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.accentChrome
    val launchApp: (AppInfo, Rect?) -> Unit = { app, rect ->
        if (picking) onPick(app) else if (drawer.progress >= 0.25f && (drawer.isTargetOpen || drawer.progress >= 0.85f)) {
            keyboard?.hide()
            focusManager.clearFocus(force = true)
            onLaunch(app, rect)
            // Откладываем запись в «Недавние», чтобы ряд предложений/категорий не прыгал прямо под раскрывающимся значком
            drawerScope.launch {
                delay(280)
                com.example.expressivelauncher.data.RecentApps.record(context, app.key)
            }
        }
    }
    val holdApp: (AppInfo, Rect) -> Unit = { app, rect ->
        if (drawer.progress >= 0.35f) {
            if (picking) onPick(app) else onMenu(app, rect)
        }
    }
    val connection = remember(screenHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (screenHeightPx <= 1f) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y < 0f && drawer.progress < 1f) {
                    drawer.dragBy(-available.y / (screenHeightPx * 0.8f))
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (screenHeightPx <= 1f) return Offset.Zero
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    drawer.dragBy(-available.y / (screenHeightPx * 0.8f))
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (screenHeightPx <= 1f) return Velocity.Zero
                if (drawer.progress < 1f || drawer.isDragging) {
                    drawer.settle(-available.y / screenHeightPx, liveSpatial, openThreshold = 0.7f)
                    return available
                }
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (screenHeightPx <= 1f) return Velocity.Zero
                // Инерция прокрутки, докатившаяся до верха списка, не должна закрывать полностью открытое меню
                if ((available.y > 0f && drawer.progress < 1f) || drawer.isDragging) {
                    drawer.settle(-available.y / screenHeightPx, liveSpatial, openThreshold = 0.7f)
                    return available
                }
                return Velocity.Zero
            }
        }
    }
    // Страховка: если все пальцы оторвались или жест оборвался без onPreFling, шторка никогда не зависнет на полпути
    val releaseGuard = Modifier.pointerInput(drawer) {
        awaitPointerEventScope {
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Final)
                if (drawer.isDragging && ev.changes.all { !it.pressed }) {
                    drawer.settle(0f, liveSpatial, openThreshold = 0.7f)
                }
            }
        }
    }

    val cs = MaterialTheme.colorScheme
    // Личные / рабочие приложения: переключатель появляется, только если включён в настройках и есть рабочий профиль
    val hasWork = (accent || com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.glass) && settings.showWorkTabs && remember(apps) { apps.any { it.isWork } }
    var workTab by remember(hasWork) { mutableStateOf(false) }
    val shownApps = remember(apps, hasWork, workTab) { if (hasWork) apps.filter { it.isWork == workTab } else apps }
    if (isGlassTheme) {
        val active by remember(drawer) { derivedStateOf { drawer.progress > 0.001f } }
        val fullyOpen by remember(drawer) { derivedStateOf { drawer.progress >= 0.999f } }
        // Как и обычную сетку, библиотеку строим один раз. За границей окна она не перехватывает касания.
        com.example.expressivelauncher.ui.home.AppLibraryOverlay(
            apps = shownApps,
            workTab = if (hasWork) workTab else null,
            onSwitchProfile = { workTab = it },
            onDismiss = { drawer.animateTo(0f, spatial) },
            onLaunch = launchApp,
            onMenu = holdApp,
            onOpenSettings = {
                drawer.animateTo(0f, spatial)
                actions.openSettings()
            },
            onWebSearch = { url -> actions.openUrl(url) },
            focusSearchSignal = if (fullyOpen) searchRequest else 0,
            autoFocusSearch = autoKeyboard && fullyOpen,
            active = active,
            menuOpen = menuOpen,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = drawer.progress.coerceIn(0f, 1f)
                    alpha = progress
                    translationY = if (progress <= 0.001f) size.height else (1f - progress) * 32.dp.toPx()
                }
                .then(releaseGuard)
                .nestedScroll(connection),
        )
        return
    }
    // Тон листа и цвет подписей меняются вместе с режимом лаунчера.
    val ac = accentColors()
    val surface = if (accent) ac.sheet else cs.surface
    val onDrawer = if (accent) ac.onSheet else cs.onSurface
    // The sheet turns see-through only when something behind it really is blurred
    val drawerFx = LocalFx.current
    val blurredBehind = !com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.glass &&
        settings.blurBackground && settings.blurStrength > 0f && drawerFx.blur && !drawerFx.lite &&
        (com.example.expressivelauncher.ui.components.VideoWallpaper.active || com.example.expressivelauncher.ui.components.CustomWallpaper.active ||
            (android.os.Build.VERSION.SDK_INT >= 31 && actions.crossWindowBlur) ||
            (android.os.Build.VERSION.SDK_INT < 33 && com.example.expressivelauncher.ui.components.WallpaperBlur.frame != null))
    // While an app menu is open the drawer under it is blurred too
    val menuBlur = androidx.compose.animation.core.animateFloatAsState(
        if (menuOpen && settings.blurBackground && settings.blurStrength > 0f && drawerFx.blur) 1f else 0f,
        androidx.compose.animation.core.tween(180),
        label = "drawerMenuBlur",
    )
    // Over a very see-through sheet the wallpaper decides what is readable, not the sheet color
    val labelInk = if (blurredBehind && settings.drawerBlurOpacity < 0.6f) {
        if (com.example.expressivelauncher.ui.LocalWallpaperLight.current) Color(0xFF1B1B1F) else Color.White
    } else null
    val results = remember(query, shownApps) { SearchLogic.searchApps(shownApps, query) }
    LaunchedEffect(Unit) { com.example.expressivelauncher.data.RecentApps.load(context) }
    val recentKeys = com.example.expressivelauncher.data.RecentApps.keys
    val suggestions = remember(shownApps, recentKeys) {
        com.example.expressivelauncher.data.RecentApps.suggestions(shownApps, recentKeys, 5)
    }
    if (settings.style == com.example.expressivelauncher.data.LauncherStyle.HYPER) {
        CompositionLocalProvider(LocalContentColor provides Color.White, LocalPicked provides picked, LocalDrawerLabel provides Color.White) {
            Box(
                Modifier.fillMaxSize()
                    .graphicsLayer {
                        val p = drawer.progress.coerceIn(0f, 1f)
                        translationY = (1f - p) * size.height
                        alpha = (drawer.progress * 4f).coerceIn(0f, 1f)
                    }
                    .hyperFrostWall(drawer)
                    .then(releaseGuard)
                    .nestedScroll(connection),
            ) {
                var tab by remember { mutableStateOf("All") }
                val groups = remember(shownApps) { hyperGroups(shownApps) }
                val shown = groups.firstOrNull { it.first == tab }?.second ?: shownApps
                val behind = rememberBehindBlur()
                val gridState = remember(tab) { LazyGridState() }
                val resultsState = rememberLazyGridState()
                Column(Modifier.fillMaxSize().behindBlurSource(behind).windowInsetsPadding(WindowInsets.statusBars)) {
                    if (query.isBlank()) Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        val chips = rememberScrollState()
                        Row(
                            Modifier.weight(1f)
                                // Chips melt away at an edge when there is more to scroll to
                                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                                .drawWithContent {
                                    drawContent()
                                    val edge = 56.dp.toPx()
                                    if (chips.canScrollForward) drawRect(
                                        Brush.horizontalGradient(listOf(Color.Black, Color.Transparent), startX = size.width - edge, endX = size.width),
                                        blendMode = BlendMode.DstIn,
                                    )
                                    if (chips.canScrollBackward) drawRect(
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Black), startX = 0f, endX = edge),
                                        blendMode = BlendMode.DstIn,
                                    )
                                }
                                .horizontalScroll(chips),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            groups.forEach { (name, _) ->
                                Box(
                                    Modifier
                                        .then(
                                            if (name == tab) Modifier.clip(CircleShape).softFill(Color(0xFF1C8CFF), CircleShape)
                                            else Modifier.hyperGlass(CircleShape, 0.14f).clip(CircleShape),
                                        )
                                        .hyperSoftLight(CircleShape)
                                        .clickable { tab = name }
                                        .padding(horizontal = 18.dp, vertical = 8.dp),
                                ) { Text(name, color = Color.White, style = MaterialTheme.typography.labelLarge) }
                            }
                        }
                        Box(
                            Modifier.padding(start = 8.dp).size(36.dp)
                                .hyperGlass(CircleShape, 0.14f).clip(CircleShape)
                                .hyperSoftLight(CircleShape)
                                .semantics { contentDescription = "Settings" }
                                .clickable { drawer.animateTo(0f, spatial); actions.openSettings() },
                            contentAlignment = Alignment.Center,
                        ) { HyperSettingsIcon() }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        if (query.isNotBlank()) {
                            HyperSearchResults(results, apps, query, resultsState, launchApp, holdApp) { actions.openUrl(it) }
                        } else key(tab) {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(settings.drawerColumns),
                                state = gridState,
                                modifier = Modifier.fillMaxSize()
                                    // Rows fade out under the chips; at the bottom they run on behind the search pill
                                    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                                    .drawWithContent {
                                        drawContent()
                                        val h = size.height
                                        drawRect(
                                            Brush.verticalGradient(
                                                0f to Color.Transparent,
                                                24.dp.toPx() / h to Color.Black,
                                                1f to Color.Black,
                                            ),
                                            blendMode = BlendMode.DstIn,
                                        )
                                    },
                                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 20.dp, bottom = 130.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                itemsIndexed(shown, key = { _, app -> app.key }) { _, app -> AppTile(app, launchApp, holdApp) }
                            }
                        }
                    }
                }
                // Floating search pill: the list scrolls underneath it
                Row(
                    Modifier.align(Alignment.BottomCenter).imePadding().windowInsetsPadding(WindowInsets.navigationBars)
                        .padding(start = 27.dp, end = 27.dp, bottom = 32.dp).fillMaxWidth().height(48.dp)
                        .hyperGlass(CircleShape, 0.18f).hyperSoftLight(CircleShape)
                        .blurredBehind(behind, CircleShape) {
                            val state = if (query.isBlank()) gridState else resultsState
                            listOf(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset, query, tab)
                        }
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Search, null, tint = Color.White)
                    Box(Modifier.weight(1f).padding(start = 10.dp)) {
                        if (query.isEmpty()) Text("Search for apps", color = Color.White.copy(alpha = 0.8f))
                        androidx.compose.foundation.text.BasicTextField(
                            query, { query = it },
                            modifier = Modifier.fillMaxWidth().focusRequester(focus),
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(Color.White),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (query.isNotBlank()) goSearch(query, results, vm, launchApp, actions, engine.url(query))
                            }),
                        )
                    }
                    if (query.isNotEmpty()) Box(
                        Modifier.size(32.dp).clip(CircleShape).clickable { query = "" },
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Close, stringResource(R.string.clear_search), tint = Color.White) }
                }
            }
        }
        return
    }
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer {
                // Зажимаем progress сверху в 1f для фона: при резком свайпе вверх перелёт пружины (> 1f)
                // больше не поднимает шторку выше верха экрана и не оголяет полосу обоев внизу!
                val clamped = drawer.progress.coerceIn(0f, 1f)
                translationY = (1f - clamped) * size.height
                alpha = (drawer.progress * 4f).coerceIn(0f, 1f)
                // Углы подтягиваются по мере открытия
                val corner = ((if (accent) 56f else 32f) * (1f - clamped)).dp
                shape = RoundedCornerShape(topStart = corner, topEnd = corner)
                clip = true
            }
            // При размытии меню остаётся полупрозрачным, иначе эффекта просто не видно
            .background(
                surface.copy(
                    alpha = when {
                        blurredBehind -> settings.drawerBlurOpacity
                        accent && settings.blurBackground && !LocalFx.current.lite -> minOf(settings.drawerOpacity, 0.86f)
                        settings.blurBackground && !LocalFx.current.lite -> minOf(settings.drawerOpacity, 0.72f)
                        else -> settings.drawerOpacity
                    },
                ),
            )
            .then(releaseGuard)
            .nestedScroll(connection),
    ) {
        CompositionLocalProvider(LocalContentColor provides onDrawer, LocalPicked provides picked, LocalDrawerLabel provides (labelInk ?: if (accent) onDrawer else Color.Unspecified)) {
        Column(
            Modifier
                .fillMaxSize()
                // Панель отмеченных приложений размывает список под собой
                .stillBlur { menuBlur.value }
                .backdropSource(drawerBackdrop)
                .windowInsetsPadding(WindowInsets.statusBars),
        ) {
            // «Ручка» и заголовок — зона для закрытия протягиванием
            Column(
                Modifier.draggable(
                    rememberDraggableState { if (screenHeightPx > 1f) drawer.dragBy(-it / (screenHeightPx * 0.8f)) },
                    Orientation.Vertical,
                    onDragStopped = {
                        val v = if (screenHeightPx > 1f) -it / screenHeightPx else 0f
                        drawer.settle(v, liveSpatial, openThreshold = 0.7f)
                    },
                ),
            ) {
                Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.width(36.dp).height(4.dp)
                            .graphicsLayer { scaleX = 1f + (1f - drawer.progress.coerceIn(0f, 1f)) * 1.6f }
                            .clip(CircleShape).background(if (accent) ac.onSheet.copy(alpha = 0.4f) else cs.outlineVariant),
                    )
                }
                if (!accent) AnimatedVisibility(
                    query.isBlank(),
                    enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                    exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
                ) { DrawerHeader(apps.size) }
            }
            val onGo = { goSearch(query, results, vm, launchApp, actions, engine.url(query)) }
            val profileTabs: @Composable () -> Unit = {
                if (hasWork) AnimatedVisibility(query.isBlank()) { ProfileTabs(workTab) { workTab = it } }
            }
            if (settings.searchPosition == SearchPosition.TOP) {
                if (accent && !settings.pixelLook) {
                    AccentSearchBlock(
                        top = true, query, { query = it }, focus, overflow, { overflow = it }, vm, actions, onGo,
                        suggestions, launchApp, holdApp,
                    )
                    profileTabs()
                } else {
                    SearchField(query, { query = it }, focus, overflow, { overflow = it }, vm, actions, onGo = onGo)
                    if (accent) {
                        profileTabs()
                        PlainSuggestions(query, suggestions, launchApp, holdApp)
                    }
                }
            }
            val topSearch = settings.searchPosition == SearchPosition.TOP
            val navInset = if (topSearch) WindowInsets.navigationBars.exclude(WindowInsets.ime)
                .asPaddingValues().calculateBottomPadding() else 0.dp
            AnimatedContent(
                targetState = query.isNotBlank(),
                modifier = Modifier.weight(1f).fillMaxWidth()
                    .then(if (topSearch) Modifier.imePadding() else Modifier)
                    .fadeUnderNavigationBar(navInset),
                transitionSpec = {
                    (fadeIn(motion.fastEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.94f)) togetherWith
                        (fadeOut(motion.fastEffectsSpec()) + scaleOut(motion.fastSpatialSpec(), targetScale = 0.97f))
                },
                label = "drawerContent",
            ) { searching ->
                if (searching) {
                    SearchResults(results, query, engine.name, launchApp, holdApp, navInset) { actions.openUrl(engine.url(query)) }
                } else {
                    key(workTab) { AppsContent(shownApps, drawer, launchApp, holdApp, navInset) }
                }
            }
            if (settings.searchPosition == SearchPosition.BOTTOM) {
                if (accent && settings.pixelLook) {
                    profileTabs()
                    PlainSuggestions(query, suggestions, launchApp, holdApp)
                    SearchField(
                        query, { query = it }, focus, overflow, { overflow = it }, vm, actions,
                        modifier = Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars),
                        onGo = onGo,
                    )
                } else if (accent) {
                    profileTabs()
                    AccentSearchBlock(
                        top = false, query, { query = it }, focus, overflow, { overflow = it }, vm, actions, onGo,
                        suggestions, launchApp, holdApp,
                        modifier = Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars),
                    )
                } else SearchField(
                    query, { query = it }, focus, overflow, { overflow = it }, vm, actions,
                    modifier = Modifier.imePadding().windowInsetsPadding(WindowInsets.navigationBars),
                    onGo = onGo,
                )
            }
        }
        // Панель отмеченных приложений: вынести их на стол разом
        AnimatedVisibility(
            picking,
            Modifier.align(Alignment.BottomCenter).imePadding().windowInsetsPadding(WindowInsets.navigationBars),
            enter = slideInVertically(motion.defaultSpatialSpec()) { it } + fadeIn(motion.fastEffectsSpec()),
            exit = slideOutVertically(motion.fastSpatialSpec()) { it } + fadeOut(motion.fastEffectsSpec()),
        ) {
            var lastCount by remember { mutableStateOf(1) }
            if (picked.isNotEmpty()) lastCount = picked.size
            CompositionLocalProvider(LocalBackdrop provides drawerBackdrop) { PickedBar(lastCount, onAddPicked, onClearPicked) }
        }
        }
    }
}

private val LocalPicked = androidx.compose.runtime.compositionLocalOf<Set<String>> { emptySet() }

/** Цвет подписей значков в меню приложений; Unspecified — обычный цвет подписи. */
private val LocalDrawerLabel = androidx.compose.runtime.compositionLocalOf { Color.Unspecified }

/**
 * Expressive: блок поиска — тёмная панель тона акцента, как док на столе: строка поиска и ряд недавних приложений.
 * Сверху меню строка идёт первой, снизу (настройка «Строка поиска внизу») — последней, рядом с пальцем.
 */
@Composable
private fun AccentSearchBlock(
    top: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    focus: FocusRequester,
    overflow: Boolean,
    setOverflow: (Boolean) -> Unit,
    vm: LauncherViewModel,
    actions: HomeActions,
    onGo: () -> Unit,
    suggestions: List<AppInfo>,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ac = accentColors()
    val motion = MaterialTheme.motionScheme
    val shape = RoundedCornerShape(36.dp)
    Box(modifier.padding(horizontal = 12.dp, vertical = 6.dp).fillMaxWidth()) {
    // The glow is a separate layer that skips the area hidden under the opaque card
    Box(
        Modifier.matchParentSize()
            .drawWithContent {
                // 11 dp in from each side is still inside the 36 dp rounded corners
                val inset = 11.dp.toPx()
                clipRect(inset, inset, size.width - inset, size.height - inset, ClipOp.Difference) {
                    this@drawWithContent.drawContent()
                }
            }
            .accentGlow(shape, 0.6f),
    )
    Column(Modifier.fillMaxWidth().clip(shape).softFill(ac.panel, shape).padding(8.dp)) {
        val field: @Composable () -> Unit = {
            SearchField(query, onQuery, focus, overflow, setOverflow, vm, actions, onGo = onGo, accent = true)
        }
        val row: @Composable () -> Unit = {
            AnimatedVisibility(
                query.isBlank() && suggestions.isNotEmpty(),
                enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = shrinkVertically(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    for (app in suggestions) key(app.key) {
                        SuggestedApp(app, onLaunch, onMenu, Modifier.weight(1f))
                    }
                }
            }
        }
        if (top) { field(); row() } else { row(); field() }
    }
    }
}

/** Suggested apps as a bare row, the Pixel way: no card around them. */
@Composable
private fun PlainSuggestions(
    query: String,
    suggestions: List<AppInfo>,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
) {
    if (query.isNotBlank() || suggestions.isEmpty()) return
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        for (app in suggestions) key(app.key) {
            SuggestedApp(app, onLaunch, onMenu, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SuggestedApp(app: AppInfo, onLaunch: (AppInfo, Rect?) -> Unit, onMenu: (AppInfo, Rect) -> Unit, modifier: Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier.heightIn(min = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        val preferredSize = (60f * LocalSettings.current.iconScale).coerceIn(58f, 68f).dp
        val iconSize = minOf(preferredSize, (maxWidth - 3.dp).coerceAtLeast(1.dp))
        val iconPx = with(LocalDensity.current) { iconSize.toPx() }
        Box(
            Modifier.fillMaxWidth().height(maxOf(48.dp, iconSize))
                .semantics { contentDescription = app.displayLabel }.bouncyClickable(
                    { rect -> onLaunch(app, Rect(rect.center, iconPx / 2f)) },
                    { rect -> onMenu(app, rect) },
                ),
            contentAlignment = Alignment.Center,
        ) { AppIconImage(app, iconSize, showBadge = false) }
    }
}

/** Личные / рабочие приложения — соединённая группа кнопок M3 Expressive. */
@Composable
private fun ProfileTabs(work: Boolean, onChange: (Boolean) -> Unit) {
    val ac = accentColors()
    val haptics = LocalHaptics.current
    val colors = androidx.compose.material3.ToggleButtonDefaults.colors(
        containerColor = ac.segment,
        contentColor = ac.onSegment,
        checkedContainerColor = ac.pill,
        checkedContentColor = ac.onPill,
    )
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(androidx.compose.material3.ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        listOf(false to R.string.profile_personal, true to R.string.profile_work).forEachIndexed { i, (isWork, label) ->
            androidx.compose.material3.ToggleButton(
                checked = work == isWork,
                onCheckedChange = { haptics.play(HapticKind.TICK, HapticGroup.TOUCH); onChange(isWork) },
                shapes = if (i == 0) androidx.compose.material3.ButtonGroupDefaults.connectedLeadingButtonShapes()
                else androidx.compose.material3.ButtonGroupDefaults.connectedTrailingButtonShapes(),
                colors = colors,
                modifier = Modifier.weight(1f).heightIn(min = 40.dp).hyperSoftLight(CircleShape, 4.dp),
            ) { Text(stringResource(label), style = MaterialTheme.typography.labelLarge, maxLines = 1) }
        }
    }
}

@Composable
private fun PickedBar(count: Int, onAdd: () -> Unit, onClear: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    GlassPanel(
        shape = RoundedCornerShape(36.dp),
        color = cs.surfaceContainerHighest,
        glassAlpha = 0.74f,
        solidAlpha = 1f,
        overBlur = true,
        elevation = 8.dp,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).fillMaxWidth()
            // Касания по панели не должны доходить до значков под ней
            .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } },
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(onClick = onClear, shapes = IconButtonDefaults.shapes(), modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) { Icon(Icons.Rounded.Close, stringResource(R.string.selection_clear)) }
            Text(
                stringResource(R.string.selection_count, count),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
            )
            Button(onClick = onAdd, shapes = ButtonDefaults.shapes(), modifier = with(com.example.expressivelauncher.ui.components.GlassControls) { Modifier.control() }.hyperSoftLight(CircleShape, 4.dp)) {
                Icon(Icons.Rounded.Home, null, Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.menu_add_home), maxLines = 1)
            }
        }
    }
}

/** Отметка на значке в режиме выбора: приложение уменьшается, в углу появляется галочка. */
@Composable
private fun PickedIcon(app: AppInfo, size: androidx.compose.ui.unit.Dp) {
    val picked = LocalPicked.current
    // Nothing picked: skip the animation wrappers, which every new tile would pay for during a fling.
    if (picked.isEmpty()) {
        AppIconImage(app, size)
        return
    }
    val on = app.key in picked
    val cs = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val scale by animateFloatAsState(if (on) 0.82f else 1f, motion.fastSpatialSpec(), label = "pickScale")
    Box {
        Box(Modifier.graphicsLayer { scaleX = scale; scaleY = scale }) { AppIconImage(app, size) }
        AnimatedVisibility(
            on,
            Modifier.align(Alignment.TopEnd),
            enter = scaleIn(motion.fastSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
            exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
        ) {
            Box(Modifier.size(22.dp).clip(CircleShape).softFill(cs.primary, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, null, tint = cs.onPrimary, modifier = Modifier.size(14.dp))
            }
        }
    }
}

private fun goSearch(
    query: String, results: List<AppInfo>, vm: LauncherViewModel,
    onLaunch: (AppInfo, Rect?) -> Unit, actions: HomeActions, webUrl: String,
) {
    // Настройка «запуск по клавише Поиск» отключает запуск совсем, а не только при неполном совпадении
    val launch = vm.settings.value.autoLaunchSingle && results.isNotEmpty() &&
        (results.size == 1 || results.first().sortKey.startsWith(query.trim().lowercase()))
    if (launch) onLaunch(results.first(), null) else actions.openUrl(webUrl)
}

@Composable
private fun DrawerHeader(count: Int) {
    val cs = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            stringResource(R.string.all_apps),
            Modifier.weight(1f),
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(count.toString(), style = MaterialTheme.typography.titleMedium, color = cs.onSurfaceVariant)
    }
}

@Composable
private fun SearchField(
    query: String,
    onQuery: (String) -> Unit,
    focus: FocusRequester,
    overflow: Boolean,
    setOverflow: (Boolean) -> Unit,
    vm: LauncherViewModel,
    actions: HomeActions,
    modifier: Modifier = Modifier,
    onGo: () -> Unit,
    /** Expressive: светлая строка в тёмном блоке, справа — группа кнопок (голос и меню) тёмной «таблеткой». */
    accent: Boolean = false,
) {
    val settings = LocalSettings.current
    val cs = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val engine = SearchEngines[settings.searchEngine.coerceIn(SearchEngines.indices)]
    val ac = accentColors()
    val onField = if (accent) ac.onField else cs.onSurface
    val hintColor = if (accent) ac.onField.copy(alpha = 0.90f) else cs.onSurfaceVariant
    val actionTint = if (accent) ac.onPill else cs.onSurfaceVariant
    // Поисковая строка M3: «таблетка» 56 dp, значок поиска без подложки, справа — обычная кнопка-значок
    Row(
        (if (accent) modifier else modifier.padding(horizontal = 16.dp, vertical = 10.dp)).fillMaxWidth().height(56.dp)
            // Liquid Glass: стеклянная строка поиска поверх уже размытого фона меню (тон и кромка с бликами)
            .clip(CircleShape)
            .then(if (accent) Modifier.softFill(ac.field, CircleShape) else Modifier.background(panelColor(cs.surfaceContainerHigh)).glassEdge(CircleShape))
            .padding(start = 16.dp, end = if (accent) 6.dp else 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (accent) 12.dp else 16.dp),
    ) {
        if (accent && settings.searchGoogle) com.example.expressivelauncher.ui.home.EngineMark(engine, Modifier.size(26.dp), com.example.expressivelauncher.ui.home.themedGlyphs(ac.field))
        else Icon(Icons.Rounded.Search, null, tint = onField)
        Box(Modifier.weight(1f)) {
            BasicTextField(
                value = query,
                onValueChange = onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = onField),
                cursorBrush = SolidColor(if (accent) onField else cs.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onGo() }),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text(
                        stringResource(R.string.search_apps),
                        style = MaterialTheme.typography.bodyLarge, color = hintColor, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    inner()
                },
            )
        }
        Row(
            if (accent) Modifier.height(44.dp).clip(CircleShape).softFill(ac.pill, CircleShape) else Modifier,
            verticalAlignment = Alignment.CenterVertically,
        ) {
        if (accent && query.isEmpty()) {
            IconButton(
                onClick = { com.example.expressivelauncher.ui.home.SearchLaunch.run(context, com.example.expressivelauncher.ui.home.SearchTool.VOICE) {} },
                shapes = IconButtonDefaults.shapes(), modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)
            ) { Icon(Icons.Rounded.Mic, stringResource(R.string.sb_voice), tint = actionTint) }
        }
        Box {
            IconButton(onClick = { if (query.isNotEmpty()) onQuery("") else setOverflow(true) }, shapes = IconButtonDefaults.shapes(), modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) {
                Crossfade(query.isNotEmpty(), label = "fieldAction") { typing ->
                    Icon(if (typing) Icons.Rounded.Close else Icons.Rounded.MoreVert, stringResource(if (typing) R.string.clear_search else R.string.drawer_options), tint = actionTint)
                }
            }
            DropdownMenu(expanded = overflow, onDismissRequest = { setOverflow(false) }, shape = MaterialTheme.shapes.large,
                                    containerColor = softColor(MenuDefaults.containerColor),
                                    shadowElevation = if (softGlassOn()) 0.dp else MenuDefaults.ShadowElevation,
                                    modifier = Modifier.softGlass(MaterialTheme.shapes.large, MenuDefaults.containerColor, blur = false)) {
                DropdownMenuItem(
                    text = { Text(stringResource(if (settings.drawerStyle == DrawerStyle.GRID) R.string.drawer_as_list else R.string.drawer_as_grid)) },
                    onClick = {
                        setOverflow(false)
                        vm.updateSettings { it.copy(drawerStyle = if (it.drawerStyle == DrawerStyle.GRID) DrawerStyle.LIST else DrawerStyle.GRID) }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(if (settings.drawerSort == DrawerSort.ALPHABETICAL) R.string.sort_recent else R.string.sort_alpha)) },
                    onClick = {
                        setOverflow(false)
                        vm.updateSettings { it.copy(drawerSort = if (it.drawerSort == DrawerSort.ALPHABETICAL) DrawerSort.RECENT else DrawerSort.ALPHABETICAL) }
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_settings)) },
                    onClick = { setOverflow(false); actions.openSettings() },
                )
            }
        }
        }
    }
}

// ---------- Результаты поиска ----------

@Composable
private fun SearchResults(
    results: List<AppInfo>,
    query: String,
    engineName: String,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    navInset: androidx.compose.ui.unit.Dp,
    onWeb: () -> Unit,
) {
    val cs = MaterialTheme.colorScheme
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp + navInset),
    ) {
        itemsIndexed(results, key = { _, app -> app.key }) { index, app ->
            val top = if (index == 0) 24.dp else 0.dp
            val bottom = if (index == results.lastIndex) 24.dp else 0.dp
            CompositionLocalProvider(LocalContentColor provides cs.onSurface) {
                AppRow(
                    app, onLaunch, onMenu,
                    Modifier.softFill(cs.surfaceContainerHigh, RoundedCornerShape(top, top, bottom, bottom))
                        .padding(horizontal = 4.dp),
                )
            }
        }
        item(key = "web") {
            if (results.isNotEmpty()) Spacer(Modifier.height(12.dp))
            ThemedSurface(MaterialTheme.shapes.extraLarge, cs.tertiaryContainer, overBlur = true, modifier = Modifier.animateItem()) {
                Row(
                    Modifier.fillMaxWidth().clickable(onClick = onWeb).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    BlobBadge(CircleShape, cs.tertiary, 48.dp) { Icon(Icons.Rounded.Public, null, tint = cs.onTertiary) }
                    Text(
                        stringResource(R.string.search_web, query.trim(), engineName),
                        style = MaterialTheme.typography.titleMedium, color = cs.onTertiaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/** Hyper search, the HyperOS way: a store row, then matching apps as icons, all sitting just above the search bar. */
@Composable
private fun HyperSearchResults(
    results: List<AppInfo>,
    allApps: List<AppInfo>,
    query: String,
    state: LazyGridState,
    onLaunch: (AppInfo, Rect?) -> Unit,
    onMenu: (AppInfo, Rect) -> Unit,
    onStore: (String) -> Unit,
) {
    val store = remember(allApps) { allApps.firstOrNull { it.key.startsWith("com.android.vending/") } }
    LaunchedEffect(query) { state.scrollToItem(0) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(LocalSettings.current.drawerColumns),
        modifier = Modifier.fillMaxSize().imePadding().windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 92.dp),
        state = state,
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
    ) {
        item(key = "store", span = { GridItemSpan(maxLineSpan) }) {
            Row(
                Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                    .clickable { onStore("market://search?q=" + android.net.Uri.encode(query.trim()) + "&c=apps") }
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (store != null) AppIconImage(store, 24.dp, showBadge = false)
                else Icon(Icons.Rounded.Search, null, Modifier.size(24.dp), tint = Color.White)
                Text(
                    stringResource(R.string.search_play_store, query.trim()),
                    Modifier.weight(1f).padding(start = 14.dp),
                    style = MaterialTheme.typography.titleMedium, color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text("\u203A", style = MaterialTheme.typography.headlineSmall, color = Color.White.copy(alpha = 0.6f))
            }
        }
        if (results.isNotEmpty()) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    stringResource(R.string.local_apps),
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White,
                )
            }
            itemsIndexed(results, key = { _, app -> app.key }) { _, app -> AppTile(app, onLaunch, onMenu, lines = 2) }
        }
        item(key = "line", span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color.White.copy(alpha = 0.18f)))
        }
    }
}

// ---------- Все приложения ----------

/** Все приложения одной сеткой без разделов; порядок по буквам, а сами буквы остаются на полосе быстрой прокрутки. */
@Composable
private fun AppsContent(apps: List<AppInfo>, drawer: DrawerState, onLaunch: (AppInfo, Rect?) -> Unit, onMenu: (AppInfo, Rect) -> Unit, navInset: androidx.compose.ui.unit.Dp) {
    val settings = LocalSettings.current
    val haptics = LocalHaptics.current
    val alphabetical = settings.drawerSort == DrawerSort.ALPHABETICAL
    // Сначала буква: название вроде «(Заметки)» иначе встало бы вне своей буквы, и полоса вела бы не туда
    val list = remember(apps, alphabetical) {
        if (alphabetical) apps.sortedWith(compareBy({ it.letter }, { it.sortKey })) else apps
    }
    val firstByLetter = remember(list, alphabetical) {
        buildMap {
            if (alphabetical) list.forEachIndexed { index, app -> putIfAbsent(app.letter, index) }
        }
    }
    val letters = remember(firstByLetter) { firstByLetter.keys.toList() }
    val isGrid = settings.drawerStyle == DrawerStyle.GRID
    if (isGrid) com.example.expressivelauncher.ui.components.WarmAppIcons(list, (56 * settings.iconScale).dp)
    val columns = if (isGrid) settings.drawerColumns else 1
    val state = rememberLazyGridState()
    LaunchedEffect(state) {
        snapshotFlow {
            when {
                drawer.progress < 0.5f -> null
                state.isScrollInProgress -> "App drawer, scrolling"
                else -> "App drawer"
            }
        }.distinctUntilChanged().collect { com.example.expressivelauncher.data.Diagnostics.drawer = it }
    }
    val scope = rememberCoroutineScope()
    // Each jump builds a whole screen of icons, so wait briefly and drop the ones already passed
    val jump = remember { arrayOfNulls<kotlinx.coroutines.Job>(1) }
    fun jumpTo(index: Int) {
        jump[0]?.cancel()
        jump[0] = scope.launch {
            kotlinx.coroutines.delay(60)
            state.scrollToItem(index)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { drawer.progress <= 0.001f }.distinctUntilChanged().collect { closed ->
            if (closed && (state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0)) state.scrollToItem(0)
        }
    }
    var active by remember { mutableStateOf<Char?>(null) }
    var bubble by remember { mutableStateOf(' ') }
    val current by remember(list) { derivedStateOf { list.getOrNull(state.firstVisibleItemIndex)?.letter } }
    val showScroller = settings.fastScroller && letters.size > 1
    val accent = com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.accentChrome

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            // Один слой для всей сетки. Во время жеста нет подписки на прогресс у каждого значка.
            modifier = Modifier.fillMaxSize().graphicsLayer {
                translationY = (1f - drawer.progress.coerceIn(0f, 1f)) * 64.dp.toPx()
            },
            state = state,
            // Под панелью отмеченных приложений последний ряд не должен прятаться
            contentPadding = PaddingValues(start = 12.dp, end = if (showScroller) (if (accent) 24.dp else 44.dp) else 12.dp, top = 4.dp, bottom = navInset + if (LocalPicked.current.isNotEmpty()) 100.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(list, key = { _, app -> app.key }) { _, app ->
                val motion: Modifier = Modifier // no per-tile move animation: it cost frames while scrolling
                if (isGrid) AppTile(app, onLaunch, onMenu, motion) else AppRow(app, onLaunch, onMenu, motion)
            }
        }
        if (showScroller && accent) {
            AccentScroller(
                letters, active, state, list.size, Modifier.align(Alignment.CenterEnd),
                onLetter = { c ->
                    if (c != active) {
                        active = c
                        haptics.play(HapticKind.TICK, HapticGroup.DRAWER)
                        firstByLetter[c]?.let { idx -> jumpTo(idx) }
                    }
                },
                onEnd = { active = null },
            )
        } else if (showScroller) {
            FastScroller(
                letters, active, { current }, Modifier.align(Alignment.CenterEnd).padding(end = 6.dp),
                onLetter = { c ->
                    if (c != active) {
                        active = c
                        bubble = c
                        haptics.play(HapticKind.TICK, HapticGroup.DRAWER)
                        firstByLetter[c]?.let { idx -> jumpTo(idx) }
                    }
                },
                onEnd = { active = null },
            )
            val motion = MaterialTheme.motionScheme
            val bubbleSpin by animateFloatAsState(letters.indexOf(bubble) * 40f, motion.defaultSpatialSpec(), label = "bubbleSpin")
            AnimatedVisibility(
                active != null,
                Modifier.align(Alignment.Center),
                enter = scaleIn(motion.defaultSpatialSpec()) + fadeIn(motion.fastEffectsSpec()),
                exit = scaleOut(motion.fastSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
            ) {
                BlobBadge(Blob.COOKIE_12.shape(), MaterialTheme.colorScheme.primary, 104.dp, rotation = { bubbleSpin }) {
                    Text(bubble.toString(), style = MaterialTheme.typography.displaySmallEmphasized, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun AppTile(app: AppInfo, onLaunch: (AppInfo, Rect?) -> Unit, onMenu: (AppInfo, Rect) -> Unit, modifier: Modifier = Modifier, lines: Int = 1) {
    val settings = LocalSettings.current
    val showLabel = settings.drawerLabels && com.example.expressivelauncher.data.AppStyles.of(app.key)?.hideLabel != true
    val iconSize = (56 * settings.iconScale).dp
    val density = LocalDensity.current
    val iconPx = with(density) { iconSize.toPx() }
    val topPx = with(density) { 10.dp.toPx() }
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .then(if (!showLabel) {
                Modifier.semantics { contentDescription = app.displayLabel }
            } else Modifier)
            .bouncyClickable(
                { r -> onLaunch(app, Rect(r.center.x - iconPx / 2f, r.top + topPx, r.center.x + iconPx / 2f, r.top + topPx + iconPx)) },
                { r -> onMenu(app, r) },
            )
            .padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        PickedIcon(app, iconSize)
        if (showLabel) {
            AppLabel(app.displayLabel, Modifier.padding(top = 6.dp), lines = lines, color = LocalDrawerLabel.current)
        }
    }
}

@Composable
private fun AppRow(app: AppInfo, onLaunch: (AppInfo, Rect?) -> Unit, onMenu: (AppInfo, Rect) -> Unit, modifier: Modifier = Modifier) {
    val settings = LocalSettings.current
    val iconSize = (46 * settings.iconScale).dp
    val density = LocalDensity.current
    val iconPx = with(density) { iconSize.toPx() }
    val startPx = with(density) { 12.dp.toPx() }
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
            .bouncyClickable(
                { r -> onLaunch(app, Rect(r.left + startPx, r.center.y - iconPx / 2f, r.left + startPx + iconPx, r.center.y + iconPx / 2f)) },
                { r -> onMenu(app, r) },
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickedIcon(app, iconSize)
        Spacer(Modifier.width(16.dp))
        Text(app.displayLabel, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Вертикальный контейнер с буквами: касание и протягивание прокручивают к секции, активная буква подсвечена. */
@Composable
private fun FastScroller(letters: List<Char>, active: Char?, current: () -> Char?, modifier: Modifier, onLetter: (Char) -> Unit, onEnd: () -> Unit) {
    val cs = MaterialTheme.colorScheme
    var heightPx by remember { mutableStateOf(1f) }
    fun at(y: Float) {
        val i = ((y / heightPx) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        onLetter(letters[i])
    }
    GlassPanel(
        shape = CircleShape,
        color = cs.surfaceContainerHighest,
        glassAlpha = 0.72f,
        overBlur = true,
        solidAlpha = 0.9f,
        modifier = modifier.fillMaxHeight(0.78f).width(32.dp),
    ) {
    Column(
        Modifier
            .fillMaxSize()
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(letters) {
                // Своя обработка вместо жеста протягивания: тот срабатывал только после сдвига, и касание по букве ничего не делало
                awaitEachGesture {
                    val down = awaitFirstDown()
                    down.consume()
                    at(down.position.y)
                    try {
                        while (true) {
                            val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            c.consume()
                            at(c.position.y)
                        }
                    } finally {
                        onEnd()
                    }
                }
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Read here, so a new first letter redraws only this strip and not the whole app list.
        val here = current()
        for (c in letters) {
            val on = c == active
            val motion = MaterialTheme.motionScheme
            val grow by animateFloatAsState(if (on) 1.35f else 1f, motion.fastSpatialSpec(), label = "letter")
            val letterBg by animateColorAsState(if (on) cs.primary else Color.Transparent, motion.fastEffectsSpec(), label = "letterBg")
            Box(
                // Букв может быть больше, чем помещается по 24dp (латиница и кириллица): строки сжимаются
                Modifier.weight(1f, fill = false).widthIn(max = 24.dp).heightIn(max = 24.dp).aspectRatio(1f, matchHeightConstraintsFirst = true)
                    .graphicsLayer { scaleX = grow; scaleY = grow; translationX = (grow - 1f) * -32.dp.toPx() }
                    .clip(CircleShape).softFill(letterBg, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    c.toString(), style = MaterialTheme.typography.labelSmall,
                    // Заголовков больше нет: полоса показывает, на какой букве сейчас список
                    fontWeight = if (on || c == here) FontWeight.ExtraBold else FontWeight.Medium,
                    color = if (on) cs.onPrimary else if (c == here) cs.primary else cs.onSurfaceVariant,
                )
            }
        }
    }
    }
}

/**
 * Expressive: тонкий ползунок у края, как в макете. Показывает положение в списке; при протягивании рядом
 * с ним появляется «капля» с буквой, к которой ведёт палец.
 */
@Composable
private fun AccentScroller(
    letters: List<Char>, active: Char?, state: LazyGridState, total: Int, modifier: Modifier,
    onLetter: (Char) -> Unit, onEnd: () -> Unit,
) {
    val ac = accentColors()
    val motion = MaterialTheme.motionScheme
    val density = LocalDensity.current
    var heightPx by remember { mutableStateOf(1f) }
    var touchY by remember { mutableStateOf<Float?>(null) }
    val thumbH = 64.dp
    val thumbPx = with(density) { thumbH.toPx() }
    val listFraction by remember(state, total) {
        derivedStateOf {
            val visible = state.layoutInfo.visibleItemsInfo.size
            (state.firstVisibleItemIndex.toFloat() / (total - visible).coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }
    fun thumbOffset(): Float {
        val fraction = touchY?.let { (it / heightPx).coerceIn(0f, 1f) } ?: listFraction
        return fraction * (heightPx - thumbPx).coerceAtLeast(0f)
    }
    val width by animateFloatAsState(if (active != null) 12f else 8f, motion.fastSpatialSpec(), label = "thumbW")
    fun at(y: Float) {
        touchY = y
        val i = ((y / heightPx) * letters.size).toInt().coerceIn(0, letters.lastIndex)
        onLetter(letters[i])
    }
    Box(modifier.fillMaxHeight(0.86f).width(112.dp)) {
        // Полоса касания — только у самого края, остальное место лишь под «каплю»
        Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(28.dp)
                .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(letters) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        at(down.position.y)
                        try {
                            while (true) {
                                val c = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                if (!c.pressed) break
                                c.consume()
                                at(c.position.y)
                            }
                        } finally {
                            touchY = null
                            onEnd()
                        }
                    }
                },
        ) {
            Box(
                Modifier.align(Alignment.TopCenter)
                    .graphicsLayer { translationY = thumbOffset() }
                    .width(width.dp).height(thumbH).clip(CircleShape).background(ac.thumb),
            )
        }
        AnimatedVisibility(
            active != null,
            Modifier.align(Alignment.TopEnd)
                .graphicsLayer { translationY = thumbOffset() + thumbPx / 2f - 32.dp.toPx() }
                .padding(end = 32.dp),
            enter = scaleIn(motion.fastSpatialSpec(), transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)) + fadeIn(motion.fastEffectsSpec()),
            exit = scaleOut(motion.fastSpatialSpec(), transformOrigin = androidx.compose.ui.graphics.TransformOrigin(1f, 0.5f)) + fadeOut(motion.fastEffectsSpec()),
        ) {
            var last by remember { mutableStateOf(' ') }
            if (active != null) last = active
            Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                // Капля: круг с одним острым углом, повёрнутым к ползунку
                Box(
                    Modifier.size(52.dp).graphicsLayer { rotationZ = 45f }
                        .clip(RoundedCornerShape(topStartPercent = 50, topEndPercent = 12, bottomEndPercent = 50, bottomStartPercent = 50))
                        .background(ac.thumb),
                )
                Text(last.toString(), style = MaterialTheme.typography.headlineSmallEmphasized, color = ac.onThumb)
            }
        }
    }
}

/** Category chips of the Hyper drawer. Empty categories are not shown. */
private fun hyperGroups(apps: List<AppInfo>): List<Pair<String, List<AppInfo>>> {
    fun of(vararg c: Int) = apps.filter { it.category in c }
    return listOf(
        "All" to apps,
        "Communication" to of(android.content.pm.ApplicationInfo.CATEGORY_SOCIAL),
        "Photography" to of(android.content.pm.ApplicationInfo.CATEGORY_IMAGE),
        "Media" to of(android.content.pm.ApplicationInfo.CATEGORY_AUDIO, android.content.pm.ApplicationInfo.CATEGORY_VIDEO),
        "Tools" to of(android.content.pm.ApplicationInfo.CATEGORY_PRODUCTIVITY),
        "Games" to of(android.content.pm.ApplicationInfo.CATEGORY_GAME),
    ).filter { it.second.isNotEmpty() }
}

/** Blurred wallpaper with a dark veil. It stays put while the drawer slides over it. */
@Composable
private fun Modifier.hyperFrostWall(drawer: DrawerState): Modifier {
    val context = androidx.compose.ui.platform.LocalContext.current
    val screen = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val strength = LocalSettings.current.blurStrength
    val key = com.example.expressivelauncher.ui.components.WallpaperGlass.key
    LaunchedEffect(screen, strength, key) {
        com.example.expressivelauncher.ui.components.WallpaperBlur.ensure(context, screen, strength)
    }
    return drawBehind {
        val frame = com.example.expressivelauncher.ui.components.WallpaperBlur.frame
        if (frame == null) {
            drawRect(Color(0xE61C1D22))
        } else {
            val dx = com.example.expressivelauncher.ui.components.WallpaperBlur.parallax *
                (frame.wallWidth - screen.width).coerceAtLeast(0f)
            val dy = (1f - drawer.progress.coerceIn(0f, 1f)) * size.height
            clipRect {
                translate(-dx, -dy) {
                    scale(1f / frame.scale, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawImage(frame.image) }
                }
            }
            drawRect(Color.Black.copy(alpha = 0.28f))
        }
    }
}
