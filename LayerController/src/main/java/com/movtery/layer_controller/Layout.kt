/*
 * Zalith Launcher 2
 * Copyright (C) 2025-2026 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.layer_controller

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.layer_controller.data.HideLayerWhen
import com.movtery.layer_controller.data.VisibilityType
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import com.movtery.layer_controller.layout.JoystickWidgetRenderer
import com.movtery.layer_controller.layout.TextButton
import com.movtery.layer_controller.observable.ObservableButtonStyle
import com.movtery.layer_controller.observable.ObservableControlLayer
import com.movtery.layer_controller.observable.ObservableControlLayout
import com.movtery.layer_controller.observable.ObservableJoystickStyle
import com.movtery.layer_controller.observable.ObservableWidget
import com.movtery.layer_controller.observable.PointerEventBus
import com.movtery.layer_controller.observable.TouchProcessor
import com.movtery.layer_controller.utils.getWidgetPosition

/**
 * 控制布局画布
 * @param observedLayout 需要监听并绘制的控制布局
 * @param eventHandler 处理控制布局事件用到的处理器
 * @param checkOccupiedPointers 检查已占用的指针
 * @param opacity 控制布局画布整体不透明度 0f~1f
 * @param markPointerAsMoveOnly 标记指针为仅接受滑动处理
 * @param hideLayerWhen 根据情况决定是否隐藏指定控件层
 */
@Composable
fun ControlBoxLayout(
    modifier: Modifier = Modifier,
    observedLayout: ObservableControlLayout? = null,
    eventHandler: EventHandler = EventHandler(),
    isCursorGrabbing: Boolean,
    checkOccupiedPointers: (PointerId) -> Boolean,
    opacity: () -> Float = { 1f },
    markPointerAsMoveOnly: (PointerId) -> Unit = {},
    onOccupiedPointer: (PointerId) -> Unit = {},
    onReleasePointer: (PointerId) -> Unit = {},
    hideLayerWhen: HideLayerWhen = HideLayerWhen.None,
    isDark: Boolean = isSystemInDarkTheme(),
    content: @Composable BoxScope.() -> Unit
) {
    when {
        observedLayout == null -> {
            Box(
                modifier = modifier,
                contentAlignment = Alignment.BottomCenter
            ) {
                LinearProgressIndicator(
                    modifier = Modifier.padding(all = 16.dp)
                )
            }
        }
        else -> {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                key(observedLayout.hashCode()) {
                    BoxWithConstraints(
                        modifier = modifier
                    ) {
                        BaseControlBoxLayout(
                            modifier = Modifier.fillMaxSize(),
                            observedLayout = observedLayout,
                            eventHandler = eventHandler,
                            checkOccupiedPointers = checkOccupiedPointers,
                            opacity = opacity,
                            markPointerAsMoveOnly = markPointerAsMoveOnly,
                            onOccupiedPointer = onOccupiedPointer,
                            onReleasePointer = onReleasePointer,
                            isCursorGrabbing = isCursorGrabbing,
                            hideLayerWhen = hideLayerWhen,
                            isDark = isDark,
                            content = content
                        )
                    }
                }
            }
        }
    }
}

/**
 * 控制布局画布
 */
@Composable
private fun BoxWithConstraintsScope.BaseControlBoxLayout(
    modifier: Modifier = Modifier,
    observedLayout: ObservableControlLayout,
    eventHandler: EventHandler,
    checkOccupiedPointers: (PointerId) -> Boolean,
    opacity: () -> Float,
    markPointerAsMoveOnly: (PointerId) -> Unit,
    onOccupiedPointer: (PointerId) -> Unit,
    onReleasePointer: (PointerId) -> Unit,
    isCursorGrabbing: Boolean,
    hideLayerWhen: HideLayerWhen,
    isDark: Boolean,
    content: @Composable BoxScope.() -> Unit
) {
    val layers by observedLayout.layers.collectAsStateWithLifecycle()
    val reversedLayers = remember(layers) { layers.reversed() }
    val styles by observedLayout.styles.collectAsStateWithLifecycle()
    val joystickStyles by observedLayout.joystickStyles.collectAsStateWithLifecycle()

    val currentCheckOccupiedPointers by rememberUpdatedState(checkOccupiedPointers)
    val currentIsCursorGrabbing by rememberUpdatedState(isCursorGrabbing)
    val currentHideLayerWhen by rememberUpdatedState(hideLayerWhen)

    val density = LocalDensity.current
    val screenSize = remember(maxWidth, maxHeight) {
        with(density) {
            IntSize(
                width = maxWidth.roundToPx(),
                height = maxHeight.roundToPx()
            )
        }
    }

    // 共享的多指针状态管理器
    val pointerEventBus = remember { PointerEventBus() }
    pointerEventBus.checkOccupiedPointers = currentCheckOccupiedPointers
    pointerEventBus.markPointerAsMoveOnly = markPointerAsMoveOnly

    val touchProcessor = remember(screenSize) {
        TouchProcessor(eventHandler) { widget ->
            getWidgetPosition(widget, widget.internalRenderSize, screenSize)
        }
    }

    val currentTouchProcessor by rememberUpdatedState(touchProcessor)
    val currentMarkPointerAsMoveOnly by rememberUpdatedState(markPointerAsMoveOnly)

    Box(
        modifier = modifier
            .pointerInput(reversedLayers, hideLayerWhen) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)

                        event.changes.forEach { change ->
                            val pointerId = change.id
                            //手指抬起，清理该指针所有状态
                            if (!change.pressed) {
                                pointerEventBus.endPointer(pointerId).forEach { widget ->
                                    //释放该指针事件
                                    widget.onReleaseEvent(eventHandler, reversedLayers)
                                }
                                return@forEach
                            }

                            if (change.isConsumed || currentCheckOccupiedPointers(pointerId)) {
                                return@forEach //跳过已消费或被占用的指针
                            }

                            //收集可见控件
                            val visibleWidgets = collectVisibleWidgets(
                                layers = layers,
                                hideLayerWhen = currentHideLayerWhen,
                                isCursorGrabbing = currentIsCursorGrabbing,
                            )

                            currentTouchProcessor.processFrame(
                                session = pointerEventBus,
                                change = change,
                                visibleWidgets = visibleWidgets,
                                allLayers = reversedLayers,
                                consumeEvent = { it.consume() },
                                markPointerAsMoveOnly = currentMarkPointerAsMoveOnly,
                            )
                        }
                    }
                }
            }
    ) {
        content()

        ControlsRendererLayer(
            isDark = isDark,
            opacity = opacity,
            layers = reversedLayers,
            styles = styles,
            joystickStyles = joystickStyles,
            screenSize = screenSize,
            pointerEventBus = pointerEventBus,
            eventHandler = eventHandler,
            isCursorGrabbing = currentIsCursorGrabbing,
            hideLayerWhen = currentHideLayerWhen,
            onOccupiedPointer = onOccupiedPointer,
            onReleasePointer = onReleasePointer
        )

        RadialMenuOverlay(
            eventHandler = eventHandler,
            screenSize = screenSize
        )
    }
}

@Composable
private fun ControlsRendererLayer(
    isDark: Boolean,
    opacity: () -> Float,
    layers: List<ObservableControlLayer>,
    styles: List<ObservableButtonStyle>,
    joystickStyles: List<ObservableJoystickStyle>,
    screenSize: IntSize,
    pointerEventBus: PointerEventBus,
    eventHandler: EventHandler,
    isCursorGrabbing: Boolean,
    hideLayerWhen: HideLayerWhen,
    onOccupiedPointer: (PointerId) -> Unit,
    onReleasePointer: (PointerId) -> Unit
) {
    Layout(
        modifier = Modifier.alpha(alpha = opacity()),
        content = {
            //按图层顺序渲染所有可见的控件
            layers.forEach { layer ->
                val layerVisibility = checkLayerVisibility(
                    layer = layer,
                    hideLayerWhen = hideLayerWhen,
                    isCursorGrabbing = isCursorGrabbing,
                    visibilityType = layer.visibilityType
                )
                val normalButtons by layer.normalButtons.collectAsStateWithLifecycle()
                val textBoxes by layer.textBoxes.collectAsStateWithLifecycle()
                val joystickButtons by layer.joystickButtons.collectAsStateWithLifecycle()

                textBoxes.forEach { data ->
                    TextButton(
                        isEditMode = false,
                        data = data,
                        allStyles = styles,
                        screenSize = screenSize,
                        isDark = isDark,
                        visible = layerVisibility && checkVisibility(isCursorGrabbing, data.visibilityType),
                        getOtherWidgets = { emptyList() }, //不需要计算吸附
                        snapThresholdValue = 4.dp,
                        eventHandler = eventHandler
                    )
                }

                normalButtons.forEach { data ->
                    TextButton(
                        isEditMode = false,
                        data = data,
                        allStyles = styles,
                        screenSize = screenSize,
                        isDark = isDark,
                        visible = layerVisibility && checkVisibility(isCursorGrabbing, data.visibilityType),
                        getOtherWidgets = { emptyList() }, //不需要计算吸附
                        snapThresholdValue = 4.dp,
                        eventHandler = eventHandler
                    )
                }

                joystickButtons.forEach { data ->
                    JoystickWidgetRenderer(
                        data = data,
                        joystickStyles = joystickStyles,
                        screenSize = screenSize,
                        isDark = isDark,
                        visible = layerVisibility && checkVisibility(isCursorGrabbing, data.visibilityType),
                        pointerEventBus = pointerEventBus,
                        eventHandler = eventHandler,
                        reversedLayers = layers,
                        onOccupiedPointer = onOccupiedPointer,
                        onReleasePointer = onReleasePointer
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val placeables = measurables.map { measurable ->
            measurable.measure(constraints)
        }

        var index = 0
        fun ObservableWidget.putSize() {
            if (index < placeables.size) {
                val placeable = placeables[index]
                this.internalRenderSize = IntSize(placeable.width, placeable.height)
                index++
            }
        }

        layers.fastForEach { layer ->
            layer.textBoxes.value.fastForEach { it.putSize() }
            layer.normalButtons.value.fastForEach { it.putSize() }
            layer.joystickButtons.value.fastForEach { it.putSize() }
        }

        layout(constraints.maxWidth, constraints.maxHeight) {
            var placeableIndex = 0
            fun ObservableWidget.place() {
                if (placeableIndex < placeables.size) {
                    val placeable = placeables[placeableIndex]
                    val position = getWidgetPosition(
                        data = this,
                        widgetSize = IntSize(placeable.width, placeable.height),
                        screenSize = screenSize
                    )
                    placeable.place(position.x.toInt(), position.y.toInt())
                    placeableIndex++
                }
            }

            layers.fastForEach { layer ->
                layer.textBoxes.value.fastForEach { it.place() }
                layer.normalButtons.value.fastForEach { it.place() }
                layer.joystickButtons.value.fastForEach { it.place() }
            }
        }
    }
}

/**
 * 收集所有可见控件层中的可触控控件
 */
private fun collectVisibleWidgets(
    layers: List<ObservableControlLayer>,
    hideLayerWhen: HideLayerWhen,
    isCursorGrabbing: Boolean,
): List<ObservableWidget> {
    return layers
        .filter { layer ->
            checkLayerVisibility(
                layer = layer,
                hideLayerWhen = hideLayerWhen,
                isCursorGrabbing = isCursorGrabbing,
                visibilityType = layer.visibilityType,
            )
        }
        .flatMap { layer ->
            //反转，从顶到底
            layer.normalButtons.value.reversed()
        }
        .filter { widget ->
            widget.canTouch() && checkVisibility(
                isCursorGrabbing = isCursorGrabbing,
                visibilityType = widget.onCheckVisibilityType()
            )
        }
}

private fun checkLayerVisibility(
    layer: ObservableControlLayer,
    hideLayerWhen: HideLayerWhen,
    isCursorGrabbing: Boolean,
    visibilityType: VisibilityType
): Boolean {
    if (layer.hide || !checkVisibility(isCursorGrabbing, visibilityType)) {
        return false
    }

    return !when (hideLayerWhen) {
        HideLayerWhen.WhenMouse -> layer.hideWhenMouse
        HideLayerWhen.WhenGamepad -> layer.hideWhenGamepad
        HideLayerWhen.None -> false
    }
}

/**
 * 通过虚拟鼠标抓获情况，判断当前是否应当展示控件
 */
private fun checkVisibility(
    isCursorGrabbing: Boolean,
    visibilityType: VisibilityType
): Boolean {
    return when (visibilityType) {
        VisibilityType.ALWAYS -> true
        VisibilityType.IN_GAME -> isCursorGrabbing
        VisibilityType.IN_MENU -> !isCursorGrabbing
    }
}

private const val RADIAL_PREFS_NAME = "controlforge_radial_prefs"
private const val RADIAL_KEY_ITEMS = "items_json"
private const val RADIAL_KEY_VISIBLE = "trigger_visible"
private const val RADIAL_KEY_POS_X = "trigger_x"
private const val RADIAL_KEY_POS_Y = "trigger_y"

private data class RadialActionItem(
    val label: String,
    val key: String
)

private val defaultRadialActions = listOf(
    RadialActionItem("E", "GLFW_KEY_E"),
    RadialActionItem("ESC", "GLFW_KEY_ESCAPE"),
    RadialActionItem("F5", "GLFW_KEY_F5"),
    RadialActionItem("F3", "GLFW_KEY_F3"),
    RadialActionItem("Q", "GLFW_KEY_Q"),
    RadialActionItem("T", "GLFW_KEY_T"),
    RadialActionItem("F", "GLFW_KEY_F"),
    RadialActionItem("TAB", "GLFW_KEY_TAB")
)

private val selectableRadialKeys: List<Pair<String, String>> = buildList {
    // Letters A-Z
    for (c in 'A'..'Z') {
        add(c.toString() to "GLFW_KEY_$c")
    }
    // Digits 0-9
    for (d in '0'..'9') {
        add(d.toString() to "GLFW_KEY_$d")
    }
    // Function keys F1-F12
    for (i in 1..12) {
        add("F$i" to "GLFW_KEY_F$i")
    }
    // Common control keys
    add("ESC" to "GLFW_KEY_ESCAPE")
    add("TAB" to "GLFW_KEY_TAB")
    add("SPACE" to "GLFW_KEY_SPACE")
    add("ENTER" to "GLFW_KEY_ENTER")
    add("BKSP" to "GLFW_KEY_BACKSPACE")
    add("SHIFT" to "GLFW_KEY_LEFT_SHIFT")
    add("CTRL" to "GLFW_KEY_LEFT_CONTROL")
    add("ALT" to "GLFW_KEY_LEFT_ALT")
    add("UP" to "GLFW_KEY_UP")
    add("DOWN" to "GLFW_KEY_DOWN")
    add("LEFT" to "GLFW_KEY_LEFT")
    add("RIGHT" to "GLFW_KEY_RIGHT")
    add("LMB" to "GLFW_MOUSE_BUTTON_LEFT")
    add("RMB" to "GLFW_MOUSE_BUTTON_RIGHT")
    add("MMB" to "GLFW_MOUSE_BUTTON_MIDDLE")
}

private fun loadRadialItems(context: Context): List<RadialActionItem> {
    val prefs = context.getSharedPreferences(RADIAL_PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(RADIAL_KEY_ITEMS, null) ?: return defaultRadialActions
    return runCatching {
        val array = JSONArray(raw)
        val result = mutableListOf<RadialActionItem>()
        for (i in 0 until array.length()) {
            val obj = array.getJSONObject(i)
            val label = obj.optString("label").takeIf { it.isNotBlank() } ?: continue
            val key = obj.optString("key").takeIf { it.isNotBlank() } ?: continue
            result.add(RadialActionItem(label, key))
        }
        if (result.isEmpty()) defaultRadialActions else result
    }.getOrDefault(defaultRadialActions)
}

private fun saveRadialItems(context: Context, items: List<RadialActionItem>) {
    val prefs = context.getSharedPreferences(RADIAL_PREFS_NAME, Context.MODE_PRIVATE)
    val array = JSONArray()
    items.forEach { item ->
        array.put(JSONObject().apply {
            put("label", item.label)
            put("key", item.key)
        })
    }
    prefs.edit().putString(RADIAL_KEY_ITEMS, array.toString()).apply()
}

private fun keyShortName(key: String): String {
    return selectableRadialKeys.firstOrNull { it.second == key }?.first
        ?: key.removePrefix("GLFW_KEY_").removePrefix("GLFW_MOUSE_BUTTON_")
}

/**
 * Floating draggable button with long-press / tap customizable Radial Menu
 * Supports adding/removing/renaming slots and picking any key (A-Z, 0-9, F1-F12, etc.)
 */
@Composable
private fun RadialMenuOverlay(
    eventHandler: EventHandler,
    screenSize: IntSize
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val prefs = remember(context) {
        context.getSharedPreferences(RADIAL_PREFS_NAME, Context.MODE_PRIVATE)
    }

    val items = remember(context) {
        mutableStateListOf<RadialActionItem>().apply {
            addAll(loadRadialItems(context))
        }
    }

    var triggerVisible by remember {
        mutableStateOf(prefs.getBoolean(RADIAL_KEY_VISIBLE, true))
    }
    var menuOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(-1) }

    val triggerSizePx = with(density) { 46.dp.toPx() }
    val defaultX = (screenSize.width - triggerSizePx - with(density) { 18.dp.toPx() }).coerceAtLeast(0f)
    val defaultY = (screenSize.height * 0.35f).coerceAtLeast(0f)

    var buttonX by remember(screenSize) {
        val saved = prefs.getFloat(RADIAL_KEY_POS_X, -1f)
        mutableFloatStateOf(
            if (saved >= 0f) saved.coerceIn(0f, (screenSize.width - triggerSizePx).coerceAtLeast(0f))
            else defaultX
        )
    }
    var buttonY by remember(screenSize) {
        val saved = prefs.getFloat(RADIAL_KEY_POS_Y, -1f)
        mutableFloatStateOf(
            if (saved >= 0f) saved.coerceIn(0f, (screenSize.height - triggerSizePx).coerceAtLeast(0f))
            else defaultY
        )
    }

    fun fireKey(key: String) {
        val clickEvent = listOf(ClickEvent(type = ClickEvent.Type.Key, key = key))
        scope.launch {
            eventHandler.onKeyPressed(clickEvent, true)
            delay(60L)
            eventHandler.onKeyPressed(clickEvent, false)
        }
    }

    // Floating trigger button (can be toggled off from quick settings)
    if (triggerVisible) {
        Box(
            modifier = Modifier
                .offset { IntOffset(buttonX.roundToInt(), buttonY.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0x881A1F2E))
                .border(1.5.dp, Color(0xBBFFFFFF), CircleShape)
                .pointerInput(screenSize) {
                    detectTapGestures(
                        onTap = {
                            menuOpen = !menuOpen
                            selectedIndex = -1
                        },
                        onLongPress = {
                            menuOpen = true
                            selectedIndex = -1
                        },
                        onDoubleTap = {
                            menuOpen = false
                            settingsOpen = true
                        }
                    )
                }
                .pointerInput(screenSize) {
                    detectDragGestures(
                        onDragEnd = {
                            prefs.edit()
                                .putFloat(RADIAL_KEY_POS_X, buttonX)
                                .putFloat(RADIAL_KEY_POS_Y, buttonY)
                                .apply()
                        }
                    ) { change, dragAmount ->
                        change.consume()
                        val maxX = (screenSize.width - triggerSizePx).coerceAtLeast(0f)
                        val maxY = (screenSize.height - triggerSizePx).coerceAtLeast(0f)
                        buttonX = (buttonX + dragAmount.x).coerceIn(0f, maxX)
                        buttonY = (buttonY + dragAmount.y).coerceIn(0f, maxY)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (menuOpen) "X" else "R",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    } else {
        // Tiny discreet edge dot so the user can always reopen quick settings to show R again
        Box(
            modifier = Modifier
                .offset { IntOffset((screenSize.width - with(density) { 26.dp.toPx() }).roundToInt().coerceAtLeast(0), with(density) { 12.dp.toPx() }.roundToInt()) }
                .size(22.dp)
                .clip(CircleShape)
                .background(Color(0x441A1F2E))
                .border(1.dp, Color(0x66FFFFFF), CircleShape)
                .clickable { settingsOpen = true },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "R",
                color = Color(0xAAFFFFFF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (menuOpen && items.isNotEmpty()) {
        val radiusDp = 118.dp
        val innerRadiusDp = 42.dp
        val diameterDp = radiusDp * 2

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.35f))
                .pointerInput(Unit) {
                    detectTapGestures {
                        menuOpen = false
                        selectedIndex = -1
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(diameterDp)
                    .pointerInput(items.toList()) {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val innerPx = innerRadiusDp.toPx()
                        val outerPx = radiusDp.toPx()
                        val sweepDeg = 360f / items.size

                        detectTapGestures { tapOffset ->
                            val dx = tapOffset.x - cx
                            val dy = tapOffset.y - cy
                            val dist = hypot(dx, dy)
                            if (dist < innerPx) {
                                // Center button opens quick customization settings!
                                menuOpen = false
                                settingsOpen = true
                                return@detectTapGestures
                            }
                            if (dist > outerPx) {
                                menuOpen = false
                                selectedIndex = -1
                                return@detectTapGestures
                            }
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                            if (angle < 0f) angle += 360f
                            val idx = (angle / sweepDeg).toInt().coerceIn(0, items.lastIndex)
                            selectedIndex = idx
                            fireKey(items[idx].key)
                            menuOpen = false
                            selectedIndex = -1
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val sweep = 360f / items.size
                    val outerRadius = size.minDimension / 2f
                    val arcSize = Size(outerRadius * 2f, outerRadius * 2f)

                    items.forEachIndexed { index, _ ->
                        val startAngle = -90f + index * sweep
                        val sliceColor = if (index == selectedIndex) {
                            Color(0xDD3B82F6)
                        } else {
                            Color(0xCC1E2433)
                        }
                        drawArc(
                            color = sliceColor,
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            size = arcSize
                        )
                        drawArc(
                            color = Color(0x66FFFFFF),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = true,
                            size = arcSize,
                            style = Stroke(width = 2.dp.toPx())
                        )
                    }

                    drawCircle(
                        color = Color(0xEE111520),
                        radius = innerRadiusDp.toPx(),
                        center = Offset(size.width / 2f, size.height / 2f)
                    )
                    drawCircle(
                        color = Color(0xAAFFFFFF),
                        radius = innerRadiusDp.toPx(),
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = 1.5.dp.toPx())
                    )
                }

                // Labels placed inside each radial slice
                val labelRadiusPx = with(density) { ((radiusDp + innerRadiusDp) / 2f).toPx() }
                items.forEachIndexed { index, item ->
                    val angleRad = ((-90f + (index + 0.5f) * (360f / items.size)) * PI / 180.0)
                    val offsetX = (cos(angleRad) * labelRadiusPx).roundToInt()
                    val offsetY = (sin(angleRad) * labelRadiusPx).roundToInt()
                    Text(
                        text = item.label,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
                    )
                }

                // Center button opens Quick Settings
                Text(
                    text = "⚙",
                    color = Color.White,
                    fontSize = 18.sp
                )
            }
        }
    }

    if (settingsOpen) {
        RadialSettingsDialog(
            items = items,
            triggerVisible = triggerVisible,
            onToggleVisible = { visible ->
                triggerVisible = visible
                prefs.edit().putBoolean(RADIAL_KEY_VISIBLE, visible).apply()
            },
            onSave = { updated ->
                items.clear()
                items.addAll(updated)
                saveRadialItems(context, updated)
            },
            onReset = {
                items.clear()
                items.addAll(defaultRadialActions)
                saveRadialItems(context, defaultRadialActions)
                triggerVisible = true
                prefs.edit().putBoolean(RADIAL_KEY_VISIBLE, true).apply()
            },
            onDismiss = { settingsOpen = false }
        )
    }
}

@Composable
private fun RadialSettingsDialog(
    items: List<RadialActionItem>,
    triggerVisible: Boolean,
    onToggleVisible: (Boolean) -> Unit,
    onSave: (List<RadialActionItem>) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val draft = remember(items) {
        mutableStateListOf<RadialActionItem>().apply { addAll(items) }
    }
    var pickingKeyForIndex by remember { mutableIntStateOf(-1) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(18.dp),
            color = Color(0xFF1A1F2E),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Radial Menu Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Show R Button on Screen",
                        fontSize = 13.sp,
                        color = Color(0xFFE5E7EB)
                    )
                    Switch(
                        checked = triggerVisible,
                        onCheckedChange = onToggleVisible
                    )
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(draft) { index, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = item.label,
                                onValueChange = { newLabel ->
                                    draft[index] = item.copy(label = newLabel.take(8))
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Name", fontSize = 12.sp) }
                            )
                            OutlinedButton(
                                onClick = { pickingKeyForIndex = index }
                            ) {
                                Text(
                                    text = keyShortName(item.key),
                                    color = Color.White,
                                    fontSize = 12.sp
                                )
                            }
                            if (draft.size > 1) {
                                OutlinedButton(
                                    onClick = { draft.removeAt(index) }
                                ) {
                                    Text("X", color = Color(0xFFF87171), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (draft.size < 12) {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { draft.add(RadialActionItem("A", "GLFW_KEY_A")) }
                    ) {
                        Text("+ Add Shortcut", color = Color.White, fontSize = 13.sp)
                    }
                }

                Spacer(modifier = Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            onReset()
                            draft.clear()
                            draft.addAll(defaultRadialActions)
                        }
                    ) {
                        Text("Reset", color = Color.White, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss
                    ) {
                        Text("Cancel", color = Color.White, fontSize = 12.sp)
                    }
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val clean = draft.filter { it.label.isNotBlank() }
                            if (clean.isNotEmpty()) {
                                onSave(clean)
                            }
                            onDismiss()
                        }
                    ) {
                        Text("Save", fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (pickingKeyForIndex in draft.indices) {
        Dialog(onDismissRequest = { pickingKeyForIndex = -1 }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1A1F2E),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Pick Key",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(4),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(selectableRadialKeys) { (display, keycode) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (draft[pickingKeyForIndex].key == keycode) Color(0xFF3B82F6)
                                        else Color(0xFF2B3245)
                                    )
                                    .clickable {
                                        val current = draft[pickingKeyForIndex]
                                        val updatedLabel = if (current.label.isBlank() || current.label == keyShortName(current.key)) {
                                            display
                                        } else {
                                            current.label
                                        }
                                        draft[pickingKeyForIndex] = current.copy(label = updatedLabel, key = keycode)
                                        pickingKeyForIndex = -1
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = display,
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { pickingKeyForIndex = -1 }
                    ) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        }
    }
}
