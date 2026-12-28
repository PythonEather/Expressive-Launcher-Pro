package com.example.expressivelauncher.ui.home

import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.example.expressivelauncher.R
import com.example.expressivelauncher.ui.components.hyperSoftLight
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.softGlass
import com.example.expressivelauncher.ui.components.softGlassOn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Tile = Color(0xFF151517)
private val Grey = Color(0xFF98989F)
private val Link = Color(0xFF3B9BFF)

/** The HyperOS "Add widgets" sheet: dark glass, live previews, an Add button under each. Solid black with Soft Light off. */
@Composable
internal fun HyperWidgetPicker(
    groups: List<WidgetGroup>,
    onDismiss: () -> Unit,
    onPickPixel: (String, Int, Int) -> Unit,
    onPick: (AppWidgetProviderInfo) -> Unit,
) {
    var group by remember { mutableStateOf<WidgetGroup?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val drag = rememberSheetDrag(onDismiss)
    BackHandler { if (group != null) group = null else onDismiss() }
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val wanted = query.trim()
    val kinds = KINDS.filter { it.label.contains(wanted, ignoreCase = true) }
    val others = groups.filter { g -> g.label.contains(wanted, ignoreCase = true) || g.providers.any { it.first.contains(wanted, ignoreCase = true) } }

    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f))
            .clickable(remember { MutableInteractionSource() }, null) { onDismiss() },
    ) {
        Column(
            drag.panel.windowInsetsPadding(WindowInsets.statusBars).padding(top = 24.dp).fillMaxSize()
                .then(if (softGlassOn()) Modifier.softGlass(shape, Color.Black) else Modifier.clip(shape).background(Color.Black))
                .clickable(remember { MutableInteractionSource() }, null) {}
                .windowInsetsPadding(WindowInsets.navigationBars).imePadding(),
        ) {
            Box(Modifier.fillMaxWidth().then(drag.handle).padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(36.dp, 4.dp).clip(CircleShape).background(Color(0xFF3A3A3E)))
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (group != null) group = null else onDismiss() }, modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) {
                    Icon(if (group != null) Icons.Rounded.ArrowBack else Icons.Rounded.Close, null, tint = Color.White)
                }
                Text(
                    group?.label ?: stringResource(R.string.hyper_add_widgets),
                    Modifier.weight(1f), color = Color.White, textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                IconButton(onClick = { searching = !searching; query = ""; group = null }, modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) {
                    Icon(Icons.Rounded.Search, stringResource(R.string.widget_search_placeholder), tint = Color.White)
                }
            }
            if (searching) Box(
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().height(46.dp)
                    .clip(CircleShape).softFill(Tile, CircleShape).padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) Text(stringResource(R.string.widget_search_placeholder), color = Grey)
                BasicTextField(
                    query, { query = it }, singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = Color.White),
                    cursorBrush = SolidColor(Color.White), modifier = Modifier.fillMaxWidth(),
                )
            }
            val open = group
            key(open?.pkg) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    if (open == null) {
                        items(kinds, key = { it.id }, span = { GridItemSpan(if (it.w >= 4) maxLineSpan else 1) }) { k ->
                            val add = { onPickPixel("hyper:${k.id}", k.w, k.h) }
                            Entry(k.label, add) {
                                Box(Modifier.fillMaxWidth().aspectRatio(k.w.toFloat() / k.h)) {
                                    BuiltinWidget("hyper:${k.id}@preview", 0, null, Modifier.fillMaxSize())
                                    // Keeps touches away from the live widget: a tap adds it
                                    Box(Modifier.matchParentSize().clickable(remember { MutableInteractionSource() }, null) { add() })
                                }
                            }
                        }
                        items(others, key = { "app:" + it.pkg }) { g ->
                            Column(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).softFill(Tile, RoundedCornerShape(22.dp))
                                    .clickable { group = g }.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (g.appIcon != null) Image(g.appIcon, null, Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)))
                                Text(g.label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(stringResource(R.string.hyper_widget_count, g.providers.size), color = Grey, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    } else {
                        items(open.providers, span = { GridItemSpan(maxLineSpan) }) { (name, info) ->
                            Entry(name, { onPick(info) }) { AppPreview(info) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Entry(label: String, onAdd: () -> Unit, preview: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        preview()
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box(
            Modifier.clip(CircleShape).softFill(Tile, CircleShape).clickable(onClick = onAdd).padding(horizontal = 28.dp, vertical = 7.dp),
        ) { Text(stringResource(R.string.hyper_add), color = Link) }
    }
}

@Composable
private fun AppPreview(info: AppWidgetProviderInfo) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val preview by produceState<Bitmap?>(null, info) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                (info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0))?.let { d ->
                    val iw = d.intrinsicWidth.coerceAtLeast(1)
                    val ih = d.intrinsicHeight.coerceAtLeast(1)
                    val k = minOf(620f / iw, 440f / ih)
                    d.toBitmap((iw * k).toInt().coerceAtLeast(1), (ih * k).toInt().coerceAtLeast(1))
                }
            }.getOrNull()
        }
    }
    val (w, h) = widgetDefaultSpan(info, density.density)
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
            preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
        }
        Text("$w × $h", color = Grey, style = MaterialTheme.typography.bodySmall)
    }
}
