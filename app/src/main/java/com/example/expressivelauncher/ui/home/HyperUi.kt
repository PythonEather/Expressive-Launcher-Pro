@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.expressivelauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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
                .onGloballyPositioned { geometry.controls["hyper_done"] = it.boundsInRoot() },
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
        Box(Modifier.size(54.dp).clip(CircleShape).background(Frost).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White)
        }
        Text(stringResource(label), color = Color.White, style = MaterialTheme.typography.labelMedium)
    }
}

/** Small page previews. Tap one, or hold a dragged item over it, to switch pages. */
@Composable
internal fun HyperPageStrip(geometry: HomeGeometry, items: List<HomeItem>, pageCount: Int, pager: PagerState, drag: DragState, bottom: androidx.compose.ui.unit.Dp) {
    val scope = rememberCoroutineScope()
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
            Modifier.align(Alignment.BottomCenter).padding(bottom = bottom)
                .onGloballyPositioned { geometry.controls["hyper_pages"] = it.boundsInRoot() },
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (page in 0 until pageCount) {
                val current = page == pager.currentPage || page == hovered
                Column(
                    Modifier.size(52.dp, 84.dp).clip(RoundedCornerShape(10.dp)).background(Frost)
                        .border(2.dp, if (current) Color.White else Color.Transparent, RoundedCornerShape(10.dp))
                        .onGloballyPositioned { bounds[page] = it.boundsInRoot() }
                        .clickable { scope.launch { if (page < pager.pageCount) pager.animateScrollToPage(page) } }
                        .padding(5.dp),
                ) {
                    val here = items.filter { it.page == page && !it.inDock }
                    for (y in 0 until s.rows) Row(Modifier.weight(1f).fillMaxWidth()) {
                        for (x in 0 until s.columns) {
                            val used = here.any { x >= it.x && x < it.x + it.w && y >= it.y && y < it.y + it.h }
                            Box(Modifier.weight(1f).fillMaxHeight().padding(1.dp).background(if (used) Color.White else Color.Transparent, RoundedCornerShape(2.dp)))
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
    ModalBottomSheet(onDismissRequest = onClose) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, null) }
                Text(stringResource(R.string.folder_edit), Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = {
                    vm.renameFolder(folder.id, name.trim())
                    if (span != folder.w to folder.h) vm.setFolderCells(folder.id, span.first, span.second)
                    vm.setAutoSort(folder.id, sort)
                    onClose()
                }) { Icon(Icons.Rounded.Check, null) }
            }
            OutlinedTextField(name, { name = it }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF8E7BE0)).padding(12.dp),
                contentAlignment = Alignment.Center,
            ) {
                FolderCell(folder.copy(w = span.first, h = span.second), appMap, 62.dp, 70.dp, showLabel = false)
            }
            if (!folder.inDock) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(Triple("3 × 3", 2, 2), Triple("5 × 2", 4, 2), Triple("5 × 3", 4, 3)).forEach { (label, w, h) ->
                    FilterChip(selected = span == w to h, onClick = { span = w to h }, label = { Text(label) })
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.folder_auto_sort), Modifier.weight(1f))
                Switch(checked = sort, onCheckedChange = { sort = it })
            }
        }
    }
}
