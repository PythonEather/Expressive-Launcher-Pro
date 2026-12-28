package com.example.expressivelauncher.ui.home

import android.app.KeyguardManager
import android.graphics.RectF
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import java.io.File
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val SheetFill = Color(0xEB23252C)

private val Swatches = listOf(
    -1, 0xFFFFF2B0.toInt(), 0xFFE6FF9E.toInt(), 0xFFB9FFC2.toInt(), 0xFFA8FFF0.toInt(), 0xFFBFDFFF.toInt(),
    0xFFD9C8FF.toInt(), 0xFFFFC4E1.toInt(), 0xFFFF8A65.toInt(), 0xFFFFC107.toInt(), 0xFF111111.toInt(),
)

/** Changes one saved or ready-made look. Nothing is kept until Apply. */
@Composable
internal fun HyperEditor(
    start: HyperLockStyle,
    fallback: ImageBitmap?,
    now: Date,
    is24: Boolean,
    showDate: Boolean,
    glass: Boolean,
    onCancel: () -> Unit,
    onApply: (HyperLockStyle) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(start) }
    var sheet by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    val wall = rememberHyperWall(draft.wall, fallback)
    val time = remember(now, is24) { clockTime(context, now, is24) }
    val date = remember(now, showDate, draft.dateStyle) { if (showDate) hyperDate(now, draft.dateStyle) else "" }
    val screen = LocalWindowInfo.current.containerSize
    val ratio = screen.width.toFloat() / screen.height.coerceAtLeast(1)
    // A small bounce whenever the look of the clock changes
    val pop = remember { Animatable(1f) }
    LaunchedEffect(draft.font, draft.layout, draft.effect) {
        pop.snapTo(0.6f)
        pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
    }
    val shrink by animateFloatAsState(if (sheet) 0.62f else 1f, spring(dampingRatio = 0.85f, stiffness = 280f), label = "preview")

    val use: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) scope.launch {
            val name = "hyper_lock_${System.currentTimeMillis()}.img"
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        File(context.filesDir, name).outputStream().use { input.copyTo(it) }
                    }
                }.isSuccess
            }
            if (copied) draft = draft.copy(wall = "file:$name", zoom = 1f, panX = 0f, panY = 0f)
        }
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), use)
    val files = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), use)
    fun launchPicker() {
        val ok = runCatching { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
        if (!ok) runCatching { files.launch("image/*") }
    }
    fun pickPhoto() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val activity = context.findActivity()
        // Android opens no gallery over a locked screen, so unlock first
        if (keyguard != null && keyguard.isKeyguardLocked && activity != null) {
            keyguard.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { activity.runOnUiThread { launchPicker() } }
            })
        } else launchPicker()
    }

    run {
        Box(Modifier.fillMaxSize().background(Color(0xFF17181C))) {
            Column(Modifier.fillMaxSize().systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LockPill("Cancel", LockChip, onCancel)
                    Text("Lock screen", color = Color.White, fontSize = 15.sp)
                    LockPill("Apply", LockAccent) { onApply(draft) }
                }
                Text("Zoom and pan with two fingers", color = Color.White.copy(alpha = 0.55f), fontSize = 11.sp)
                Box(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.TopCenter) {
                    LockGlassScope(draft, fallback, glass) { BoxWithConstraints(
                        Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true)
                            .graphicsLayer {
                                scaleX = shrink
                                scaleY = shrink
                                transformOrigin = TransformOrigin(0.5f, 0f)
                            }
                            .clip(RoundedCornerShape(30.dp))
                            .lockGlassFrame(),
                    ) {
                        val w = constraints.maxWidth.toFloat()
                        val h = constraints.maxHeight.toFloat()
                        HyperLockFace(
                            draft, wall, time, date,
                            Modifier.fillMaxSize().pointerInput(w, h) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    draft = draft.copy(
                                        zoom = (draft.zoom * zoom).coerceIn(1f, 3f),
                                        panX = (draft.panX + pan.x / w).coerceIn(-1f, 1f),
                                        panY = (draft.panY + pan.y / h).coerceIn(-1f, 1f),
                                    )
                                }
                            },
                            enter = { pop.value },
                        )
                        val box = hyperClockBox(draft, w, h)
                        Box(
                            Modifier
                                .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                                .size(with(density) { box.width().toDp() }, with(density) { box.height().toDp() })
                                .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                                .pointerInput(h) {
                                    detectDragGestures { change, delta ->
                                        change.consume()
                                        draft = draft.copy(top = (draft.top + delta.y / h).coerceIn(0.09f, 0.5f))
                                    }
                                }
                                .clickable(remember { MutableInteractionSource() }, indication = null) {
                                    haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                    sheet = true
                                },
                        ) {
                            // Corner handle: drag to resize the clock
                            Canvas(
                                Modifier.align(Alignment.BottomEnd).size(40.dp).pointerInput(w, h) {
                                    detectDragGestures { change, delta ->
                                        change.consume()
                                        val scale = layoutHeight(draft.layout).coerceAtLeast(0.2f)
                                        draft = draft.copy(
                                            width = (draft.width + delta.x * 2f / w).coerceIn(0.3f, 0.92f),
                                            height = (draft.height + delta.y / h / scale).coerceIn(0.14f, 0.56f),
                                        )
                                    }
                                },
                            ) {
                                drawArc(
                                    Color.White, 0f, 90f, false,
                                    topLeft = Offset(size.width * 0.1f, size.height * 0.1f),
                                    size = Size(size.width * 0.8f, size.height * 0.8f),
                                    style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                        Box(
                            Modifier.align(Alignment.TopCenter)
                                .offset { IntOffset(0, (box.bottom + w * 0.125f).roundToInt()) },
                        ) {
                            LockPill(
                                if (draft.signature.isEmpty()) "Tap to enter signature" else "Edit signature",
                                Color.Black.copy(alpha = 0.35f),
                            ) { writing = true }
                        }
                    } }
                }
                Row(
                    Modifier.horizontalScroll(rememberScrollState()).padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LockPill("Photo", LockChip) { pickPhoto() }
                    LockPill("Wallpaper", LockChip) {
                        val walls = BuiltinWallpaper.entries
                        val at = walls.indexOfFirst { "preset:${it.name}" == draft.wall }
                        draft = draft.copy(wall = "preset:${walls[(at + 1) % walls.size].name}", zoom = 1f, panX = 0f, panY = 0f)
                    }
                    LockPill("Depth", if (draft.depth) LockAccent else LockChip) {
                        haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                        draft = draft.copy(depth = !draft.depth)
                    }
                    LockPill("Clock", LockChip) { sheet = true }
                }
            }
            AnimatedVisibility(
                visible = sheet,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) { it } + fadeIn(),
                exit = slideOutVertically(tween(200)) { it } + fadeOut(),
            ) {
                ClockSheet(draft, wall, time, ratio, onChange = { draft = it }, onClose = { sheet = false })
            }
        }
    }
    if (sheet) BackHandler { sheet = false }
    if (writing) {
        var text by remember { mutableStateOf(draft.signature) }
        AlertDialog(
            onDismissRequest = { writing = false },
            title = { Text("Signature") },
            text = { OutlinedTextField(text, { text = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { draft = draft.copy(signature = text.trim()); writing = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { writing = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ClockSheet(
    style: HyperLockStyle,
    wall: android.graphics.Bitmap?,
    time: ClockTime,
    ratio: Float,
    onChange: (HyperLockStyle) -> Unit,
    onClose: () -> Unit,
) {
    var fonts by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.48f)
            .lockGlass(shape, SheetFill)
            // Touches stay on the sheet instead of reaching the preview behind it
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            LockPill("✕", LockChip, onClose)
            Row {
                LockPill("Clock", if (!fonts) LockChip else Color.Transparent) { fonts = false }
                LockPill("Font", if (fonts) LockChip else Color.Transparent) { fonts = true }
            }
            Spacer(Modifier.width(56.dp))
        }
        key(fonts) {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.height(4.dp))
                if (fonts) {
                    Scrolling {
                        HyperClockFonts.indices.forEach { i -> FontChip(i, style.font == i) { onChange(style.copy(font = i)) } }
                    }
                    Label("Size")
                    Slider(
                        value = style.height,
                        onValueChange = {
                            val grow = it / style.height.coerceAtLeast(0.01f)
                            onChange(style.copy(height = it, width = (style.width * grow).coerceIn(0.3f, 0.92f)))
                        },
                        valueRange = 0.14f..0.56f,
                    )
                    Label("Boldness")
                    Slider(value = style.weight, onValueChange = { onChange(style.copy(weight = it)) })
                    Label("Effects")
                    Choices(EffectNames, style.effect) {
                        onChange(style.copy(effect = it, alpha = if (it == EFFECT_GLASS) 0.5f else 0.95f))
                    }
                    Label("Transparency")
                    Slider(value = 1.15f - style.alpha, onValueChange = { onChange(style.copy(alpha = 1.15f - it)) }, valueRange = 0.15f..1f)
                    Label("Hours color")
                    Colors(style.hourColor) { onChange(style.copy(hourColor = it)) }
                    Label("Minutes color")
                    Colors(style.minuteColor) { onChange(style.copy(minuteColor = it)) }
                } else {
                    LayoutGroups.forEach { (group, layouts) ->
                        Label(group)
                        Scrolling {
                            layouts.forEach { layout ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        Modifier.width(74.dp).aspectRatio(ratio)
                                            .border(2.dp, if (layout == style.layout) LockAccent else Color.Transparent, RoundedCornerShape(16.dp))
                                            .padding(3.dp).clip(RoundedCornerShape(13.dp)),
                                    ) {
                                        HyperLockFace(
                                            style.copy(layout = layout, effect = EFFECT_SOLID, depth = false),
                                            wall, time, "", Modifier.fillMaxSize(),
                                        )
                                        Box(Modifier.matchParentSize().clickable { onChange(style.copy(layout = layout)) })
                                    }
                                    Text(LayoutNames[layout], color = Color.White, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                    if (style.depth) {
                        Label("Depth reach (needs a picture with a clear subject)")
                        Slider(value = style.reach, onValueChange = { onChange(style.copy(reach = it)) })
                    }
                    Label("Date")
                    Choices(DateStyleNames, style.dateStyle) { onChange(style.copy(dateStyle = it)) }
                    Label("Notifications")
                    Choices(AlertNames, style.alerts) { onChange(style.copy(alerts = it)) }
                    Label("Wake animation")
                    Choices(WakeNames, style.wake) { onChange(style.copy(wake = it)) }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp)

@Composable
private fun Scrolling(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun Choices(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Scrolling {
        labels.forEachIndexed { i, label ->
            Box(Modifier.border(2.dp, if (i == selected) LockAccent else Color.Transparent, CircleShape).padding(2.dp)) {
                LockPill(label, LockChip) { onPick(i) }
            }
        }
    }
}

@Composable
private fun FontChip(index: Int, selected: Boolean, onClick: () -> Unit) {
    Canvas(
        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(LockChip)
            .border(2.dp, if (selected) LockAccent else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        val area = RectF(size.width * 0.22f, size.height * 0.3f, size.width * 0.78f, size.height * 0.7f)
        drawIntoCanvas {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            it.nativeCanvas.drawPath(hyperDigits("35", HyperClockFonts[index], area), paint)
        }
    }
}

@Composable
private fun Colors(selected: Int, onPick: (Int) -> Unit) {
    Scrolling {
        Swatches.forEach { color ->
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .border(2.dp, if (color == selected) LockAccent else Color.Transparent, CircleShape)
                    .padding(4.dp).clip(CircleShape).background(Color(color))
                    .clickable { onPick(color) },
            )
        }
    }
}
