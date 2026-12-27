@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.components.SoftSheet
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.hyperSoftLight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.data.ItemType
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.hyperGlass
import kotlinx.coroutines.delay

private val Frost = Color.White.copy(alpha = 0.2f)

/** Done button on top, Wallpaper, Widgets and Settings at the bottom. */
@Composable
internal fun HyperEditBar(geometry: HomeGeometry, onDone: () -> Unit, onWallpaper: () -> Unit, onWidgets: () -> Unit, onSettings: () -> Unit) {
    DisposableEffect(Unit) { onDispose { geometry.controls.remove("hyper_done"); geometry.controls.remove("hyper_bar") } }
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White),
            modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
                .onGloballyPositioned { geometry.controls["hyper_done"] = it.boundsInRoot() }.hyperSoftLight(CircleShape, 4.dp),
        ) { Text(stringResource(R.string.home_edit_done)) }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = 8.dp)
                .onGloballyPositioned { geometry.controls["hyper_bar"] = it.boundsInRoot() },
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarButton(Icons.Rounded.Wallpaper, R.string.hyper_wallpaper, onWallpaper)
            BarButton(Icons.Rounded.Widgets, R.string.hyper_widgets, onWidgets)
            BarButton(Icons.Rounded.Settings, R.string.hyper_settings, onSettings)
        }
    }
}

@Composable
private fun BarButton(icon: ImageVector, label: Int, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val s = com.example.expressivelauncher.ui.LocalSettings.current
        val glass = if (s.hyperGlassPanels) Modifier.hyperGlass(CircleShape, s.hyperGlassTint) else Modifier.softFill(Frost, CircleShape)
        Box(Modifier.size(54.dp).then(glass).clip(CircleShape).hyperSoftLight(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
        Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

/** Small pictures of the pages. Hold a dragged item over one to switch to it. */
@Composable
internal fun HyperPageStrip(geometry: HomeGeometry, items: List<HomeItem>, appMap: Map<String, AppInfo>, pageCount: Int, pager: PagerState, drag: DragState) {
    val bounds = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Rect>() }
    DisposableEffect(Unit) { onDispose { geometry.controls.remove("hyper_pages") } }
    val hovered = if (drag.active) bounds.entries.firstOrNull { it.value.contains(drag.pointer) }?.key else null
    LaunchedEffect(hovered) {
        if (hovered != null && hovered < pager.pageCount) {
            delay(350)
            pager.animateScrollToPage(hovered)
        }
    }
    val s = com.example.expressivelauncher.ui.LocalSettings.current
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp).horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .onGloballyPositioned { geometry.controls["hyper_pages"] = it.boundsInRoot() },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            for (page in 0 until pageCount) {
                val current = page == (hovered ?: pager.currentPage)
                val shape = RoundedCornerShape(11.dp)
                Box(
                    Modifier.size(50.dp, 92.dp)
                        .then(if (s.hyperGlassPanels) Modifier.hyperGlass(shape, s.hyperGlassTint) else Modifier.clip(shape).softFill(Frost, shape))
                        .then(if (s.hyperGlassPanels) Modifier.hyperSoftLight(shape) else Modifier)
                        .border(1.5.dp, if (current) Color.White else Color.Transparent, shape)
                        .onGloballyPositioned { bounds[page] = it.boundsInRoot() }
                        .padding(4.dp),
                ) {
                    BoxWithConstraints(Modifier.fillMaxSize()) {
                        val cw = maxWidth / s.columns
                        val ch = maxHeight / s.rows
                        val icon = minOf(cw, ch) * 0.86f
                        for (item in items.filter { it.page == page && !it.inDock }) {
                            Box(
                                Modifier.offset(x = cw * item.x, y = ch * item.y).size(cw * item.w, ch * item.h),
                                contentAlignment = Alignment.Center,
                            ) {
                                val app = appMap[item.appKey]
                                if (item.type == ItemType.APP && app != null) {
                                    AppIconImage(app, icon, showBadge = false)
                                } else if (item.type == ItemType.FOLDER) {
                                    // A tiny folder with its first four icons
                                    Column(
                                        Modifier.fillMaxSize().padding(1.dp)
                                            .softFill(Color.White.copy(alpha = 0.3f), RoundedCornerShape(3.dp)),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        item.children.mapNotNull { appMap[it] }.take(4).chunked(2).forEach { pair ->
                                            Row { pair.forEach { AppIconImage(it, icon * 0.4f, showBadge = false) } }
                                        }
                                    }
                                } else {
                                    Box(
                                        Modifier.fillMaxSize().padding(1.dp)
                                            .softFill(Color.White.copy(alpha = 0.45f), RoundedCornerShape(4.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Name, size and sorting of one folder. */
@Composable
internal fun HyperFolderSheet(vm: LauncherViewModel, folder: HomeItem, appMap: Map<String, AppInfo>, onClose: () -> Unit) {
    var name by remember(folder.id) { mutableStateOf(folder.title) }
    var span by remember(folder.id) { mutableStateOf(folder.w to folder.h) }
    var sort by remember(folder.id) { mutableStateOf(folder.autoSort) }
    SoftSheet(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) { Icon(Icons.Rounded.Close, null) }
                Text(stringResource(R.string.folder_edit), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = {
                    vm.renameFolder(folder.id, name.trim())
                    if (span != folder.w to folder.h) vm.setFolderCells(folder.id, span.first, span.second)
                    vm.setAutoSort(folder.id, sort)
                    onClose()
                }, modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) { Icon(Icons.Rounded.Check, null) }
            }
            OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).softFill(Color(0xFF8E7BE0), RoundedCornerShape(24.dp)).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                FolderCell(folder.copy(w = span.first, h = span.second), appMap, if (span.first > 3) 52.dp else 62.dp, 70.dp, showLabel = false)
            }
            if (!folder.inDock) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    Triple("1 × 1", 1, 1), Triple("3 × 1", 2, 1), Triple("1 × 3", 1, 2), Triple("3 × 3", 2, 2),
                    Triple("4 × 1", 3, 1), Triple("5 × 1", 4, 1), Triple("5 × 2", 4, 2), Triple("5 × 3", 4, 3),
                ).forEach { (label, w, h) ->
                    FilterChip(selected = span == w to h, onClick = { span = w to h }, label = { Text(label) }, modifier = Modifier.hyperSoftLight(androidx.compose.foundation.shape.RoundedCornerShape(8.dp), 8.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.folder_auto_sort), Modifier.weight(1f))
                Switch(checked = sort, onCheckedChange = { sort = it }, modifier = Modifier.hyperSoftLight(CircleShape, 8.dp))
            }
        }
    }
}
