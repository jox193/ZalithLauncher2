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
import android.content.SharedPreferences
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.window.DialogProperties
import com.movtery.layer_controller.event.ClickEvent
import com.movtery.layer_controller.event.EventHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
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

data class RadialTriggerSpec(
    val menuIndex: Int,
    val primaryCode: Int,
    val secondaryCode: Int
)

/**
 * Shared bridge connecting physical gamepad input (GamepadEvents.kt)
 * to multiple customizable Radial Menus inside LayerController.
 * Supports:
 * - Multiple independent radial menus (up to 4)
 * - Single-button OR 2-button Combo hold-to-open triggers (e.g. L1+R1)
 * - Analog stick aiming + release-to-execute
 */
object RadialMenuBridge {
    val isMenuOpen = MutableStateFlow(false)
    val triggers = MutableStateFlow<List<RadialTriggerSpec>>(
        listOf(RadialTriggerSpec(0, KeyEvent.KEYCODE_BUTTON_THUMBR, KeyEvent.KEYCODE_UNKNOWN))
    )
    val stickAngleDeg = MutableStateFlow<Float?>(null)
    val openMenuTick = MutableStateFlow(0L to -1)
    val releaseConfirmTick = MutableStateFlow(0L)
    val cancelTick = MutableStateFlow(0L)

    private val heldButtons = mutableSetOf<Int>()
    @Volatile
    private var activeMenuIndex: Int = -1

    fun onControllerButton(code: Int, pressed: Boolean): Boolean {
        if (pressed) {
            heldButtons.add(code)
        } else {
            heldButtons.remove(code)
        }

        if (isMenuOpen.value && code == KeyEvent.KEYCODE_BUTTON_B) {
            if (pressed) {
                activeMenuIndex = -1
                cancelTick.value += 1L
            }
            return true
        }

        val currentTriggers = triggers.value
        if (pressed) {
            // Prefer 2-button combos over single-button triggers when both buttons are held
            val comboMatch = currentTriggers.firstOrNull { spec ->
                spec.primaryCode != KeyEvent.KEYCODE_UNKNOWN &&
                    spec.secondaryCode != KeyEvent.KEYCODE_UNKNOWN &&
                    spec.primaryCode in heldButtons &&
                    spec.secondaryCode in heldButtons
            }
            val singleMatch = if (comboMatch == null) {
                currentTriggers.firstOrNull { spec ->
                    spec.primaryCode != KeyEvent.KEYCODE_UNKNOWN &&
                        spec.secondaryCode == KeyEvent.KEYCODE_UNKNOWN &&
                        spec.primaryCode == code
                }
            } else null

            val matched = comboMatch ?: singleMatch
            if (matched != null) {
                activeMenuIndex = matched.menuIndex
                openMenuTick.value = (openMenuTick.value.first + 1L) to matched.menuIndex
                return true
            }
        } else if (activeMenuIndex >= 0) {
            val activeSpec = currentTriggers.firstOrNull { it.menuIndex == activeMenuIndex }
            if (activeSpec != null && (code == activeSpec.primaryCode || code == activeSpec.secondaryCode)) {
                activeMenuIndex = -1
                releaseConfirmTick.value += 1L
                return true
            }
        }

        return false
    }

    fun onControllerStick(x: Float, y: Float): Boolean {
        if (!isMenuOpen.value) return false
        val mag = hypot(x, y)
        if (mag > 0.2f) {
            var angle = Math.toDegrees(atan2(y.toDouble(), x.toDouble())).toFloat() + 90f
            if (angle < 0f) angle += 360f
            stickAngleDeg.value = angle
        }
        return true
    }

    fun clearHeld() {
        heldButtons.clear()
        activeMenuIndex = -1
    }
}

private const val RADIAL_PREFS_NAME = "controlforge_radial_prefs"
private const val RADIAL_KEY_MENUS = "menus_v3_json"
private const val RADIAL_KEY_VISIBLE = "trigger_visible"
private const val RADIAL_KEY_POS_X = "trigger_x"
private const val RADIAL_KEY_POS_Y = "trigger_y"

private data class RadialActionItem(
    val label: String,
    val keys: List<String>
)

private data class RadialMenuProfile(
    val name: String,
    val primaryButton: Int,
    val secondaryButton: Int,
    val scale: Float,
    val items: List<RadialActionItem>
)

private val defaultRadialActions = listOf(
    RadialActionItem("Inventory", listOf("GLFW_KEY_E")),
    RadialActionItem("Menu", listOf("GLFW_KEY_ESCAPE")),
    RadialActionItem("Camera", listOf("GLFW_KEY_F5")),
    RadialActionItem("Debug", listOf("GLFW_KEY_F3")),
    RadialActionItem("Drop", listOf("GLFW_KEY_Q")),
    RadialActionItem("Chat", listOf("GLFW_KEY_T")),
    RadialActionItem("Offhand", listOf("GLFW_KEY_F")),
    RadialActionItem("Players", listOf("GLFW_KEY_TAB"))
)

private fun defaultRadialProfiles(): List<RadialMenuProfile> = listOf(
    RadialMenuProfile(
        name = "Main",
        primaryButton = KeyEvent.KEYCODE_BUTTON_THUMBR,
        secondaryButton = KeyEvent.KEYCODE_UNKNOWN,
        scale = 1.0f,
        items = defaultRadialActions
    )
)

private val selectableControllerTriggers: List<Pair<String, Int>> = listOf(
    "None" to KeyEvent.KEYCODE_UNKNOWN,
    "R3" to KeyEvent.KEYCODE_BUTTON_THUMBR,
    "L3" to KeyEvent.KEYCODE_BUTTON_THUMBL,
    "Select" to KeyEvent.KEYCODE_BUTTON_SELECT,
    "Start" to KeyEvent.KEYCODE_BUTTON_START,
    "L1" to KeyEvent.KEYCODE_BUTTON_L1,
    "R1" to KeyEvent.KEYCODE_BUTTON_R1,
    "Y" to KeyEvent.KEYCODE_BUTTON_Y,
    "X" to KeyEvent.KEYCODE_BUTTON_X,
    "B" to KeyEvent.KEYCODE_BUTTON_B,
    "A" to KeyEvent.KEYCODE_BUTTON_A
)

private fun controllerButtonName(code: Int): String {
    return selectableControllerTriggers.firstOrNull { it.second == code }?.first ?: "None"
}

private val selectableRadialKeys: List<Pair<String, String>> = buildList {
    for (c in 'A'..'Z') add(c.toString() to "GLFW_KEY_$c")
    for (d in '0'..'9') add(d.toString() to "GLFW_KEY_$d")
    for (i in 1..12) add("F$i" to "GLFW_KEY_F$i")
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

private fun keyShortName(key: String): String {
    return selectableRadialKeys.firstOrNull { it.second == key }?.first
        ?: key.removePrefix("GLFW_KEY_").removePrefix("GLFW_MOUSE_BUTTON_")
}

private fun keysComboLabel(keys: List<String>): String {
    return if (keys.isEmpty()) "None" else keys.joinToString("+") { keyShortName(it) }
}

private fun loadRadialProfiles(context: Context): List<RadialMenuProfile> {
    val prefs = context.getSharedPreferences(RADIAL_PREFS_NAME, Context.MODE_PRIVATE)
    val raw = prefs.getString(RADIAL_KEY_MENUS, null) ?: return defaultRadialProfiles()
    return runCatching {
        val arr = JSONArray(raw)
        val result = mutableListOf<RadialMenuProfile>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val name = obj.optString("name", "Menu ${i + 1}").ifBlank { "Menu ${i + 1}" }
            val pBtn = obj.optInt("primary", KeyEvent.KEYCODE_BUTTON_THUMBR)
            val sBtn = obj.optInt("secondary", KeyEvent.KEYCODE_UNKNOWN)
            val scale = obj.optDouble("scale", 1.0).toFloat().coerceIn(0.75f, 1.6f)
            val itemsArr = obj.optJSONArray("items") ?: JSONArray()
            val items = mutableListOf<RadialActionItem>()
            for (j in 0 until itemsArr.length()) {
                val itObj = itemsArr.getJSONObject(j)
                val label = itObj.optString("label").takeIf { it.isNotBlank() } ?: continue
                val keysArr = itObj.optJSONArray("keys")
                val keys = mutableListOf<String>()
                if (keysArr != null) {
                    for (k in 0 until keysArr.length()) {
                        val kv = keysArr.optString(k)
                        if (kv.isNotBlank()) keys.add(kv)
                    }
                } else {
                    val single = itObj.optString("key")
                    if (single.isNotBlank()) keys.add(single)
                }
                if (keys.isNotEmpty()) {
                    items.add(RadialActionItem(label, keys.take(3)))
                }
            }
            if (items.isNotEmpty()) {
                result.add(RadialMenuProfile(name, pBtn, sBtn, scale, items))
            }
        }
        if (result.isEmpty()) defaultRadialProfiles() else result
    }.getOrDefault(defaultRadialProfiles())
}

private fun saveRadialProfiles(context: Context, profiles: List<RadialMenuProfile>) {
    val prefs = context.getSharedPreferences(RADIAL_PREFS_NAME, Context.MODE_PRIVATE)
    val arr = JSONArray()
    profiles.forEach { profile ->
        val itemsArr = JSONArray()
        profile.items.forEach { item ->
            val keysArr = JSONArray()
            item.keys.take(3).forEach { keysArr.put(it) }
            itemsArr.put(JSONObject().apply {
                put("label", item.label)
                put("keys", keysArr)
            })
        }
        arr.put(JSONObject().apply {
            put("name", profile.name)
            put("primary", profile.primaryButton)
            put("secondary", profile.secondaryButton)
            put("scale", profile.scale.toDouble())
            put("items", itemsArr)
        })
    }
    prefs.edit().putString(RADIAL_KEY_MENUS, arr.toString()).apply()
}

private fun syncBridgeTriggers(profiles: List<RadialMenuProfile>) {
    RadialMenuBridge.triggers.value = profiles.mapIndexed { idx, p ->
        RadialTriggerSpec(idx, p.primaryButton, p.secondaryButton)
    }
}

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

    val profiles = remember(context) {
        mutableStateListOf<RadialMenuProfile>().apply {
            addAll(loadRadialProfiles(context))
            syncBridgeTriggers(this)
        }
    }

    var triggerVisible by remember {
        mutableStateOf(prefs.getBoolean(RADIAL_KEY_VISIBLE, true))
    }
    var radialFullyHidden by remember {
        mutableStateOf(prefs.getBoolean("radial_fully_hidden", false))
    }
    androidx.compose.runtime.DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { sp, key ->
            when (key) {
                "radial_fully_hidden" -> radialFullyHidden = sp.getBoolean("radial_fully_hidden", false)
                RADIAL_KEY_VISIBLE -> triggerVisible = sp.getBoolean(RADIAL_KEY_VISIBLE, true)
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    var activeProfileIndex by remember { mutableIntStateOf(0) }
    var menuOpen by remember { mutableStateOf(false) }
    var openedByHold by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var selectedIndex by remember { mutableIntStateOf(-1) }

    val safeProfileIndex = activeProfileIndex.coerceIn(0, (profiles.size - 1).coerceAtLeast(0))
    val currentProfile = profiles.getOrNull(safeProfileIndex) ?: defaultRadialProfiles().first()

    LaunchedEffect(menuOpen) {
        RadialMenuBridge.isMenuOpen.value = menuOpen
        if (!menuOpen) {
            RadialMenuBridge.stickAngleDeg.value = null
            openedByHold = false
        }
    }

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

    fun fireKeys(keys: List<String>) {
        if (keys.isEmpty()) return
        val events = keys.map { ClickEvent(type = ClickEvent.Type.Key, key = it) }
        scope.launch {
            events.forEach { eventHandler.onKeyPressed(listOf(it), true) }
            delay(65L)
            events.reversed().forEach { eventHandler.onKeyPressed(listOf(it), false) }
        }
    }

    // Hold controller button (single or 2-button combo) -> open matching Radial Menu
    LaunchedEffect(Unit) {
        var lastTick = RadialMenuBridge.openMenuTick.value.first
        RadialMenuBridge.openMenuTick.collect { (tick, menuIdx) ->
            if (tick != lastTick) {
                lastTick = tick
                if (!settingsOpen && menuIdx in profiles.indices) {
                    activeProfileIndex = menuIdx
                    openedByHold = true
                    menuOpen = true
                    selectedIndex = -1
                }
            }
        }
    }
    // Release controller button -> execute highlighted shortcut & close
    LaunchedEffect(Unit) {
        var lastRelease = RadialMenuBridge.releaseConfirmTick.value
        RadialMenuBridge.releaseConfirmTick.collect { tick ->
            if (tick != lastRelease) {
                lastRelease = tick
                if (menuOpen && openedByHold) {
                    val items = profiles.getOrNull(activeProfileIndex.coerceIn(0, profiles.lastIndex))?.items
                    if (items != null && selectedIndex in items.indices) {
                        fireKeys(items[selectedIndex].keys)
                    }
                    menuOpen = false
                    selectedIndex = -1
                }
            }
        }
    }
    // B button cancels cleanly
    LaunchedEffect(Unit) {
        var lastCancel = RadialMenuBridge.cancelTick.value
        RadialMenuBridge.cancelTick.collect { tick ->
            if (tick != lastCancel) {
                lastCancel = tick
                menuOpen = false
                selectedIndex = -1
            }
        }
    }
    // Analog stick highlights the slice under the stick direction
    LaunchedEffect(safeProfileIndex, currentProfile.items.size) {
        RadialMenuBridge.stickAngleDeg.collect { angle ->
            if (menuOpen && angle != null && currentProfile.items.isNotEmpty()) {
                val sweep = 360f / currentProfile.items.size
                selectedIndex = (angle / sweep).toInt().coerceIn(0, currentProfile.items.lastIndex)
            }
        }
    }

    if (!radialFullyHidden && triggerVisible) {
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
                            openedByHold = false
                            menuOpen = !menuOpen
                            selectedIndex = -1
                        },
                        onLongPress = {
                            openedByHold = false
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
    } else if (!radialFullyHidden) {
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        (screenSize.width - with(density) { 30.dp.toPx() }).roundToInt().coerceAtLeast(0),
                        with(density) { 12.dp.toPx() }.roundToInt()
                    )
                }
                .size(26.dp)
                .clip(CircleShape)
                .background(Color(0x661A1F2E))
                .border(1.dp, Color(0x88FFFFFF), CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            menuOpen = !menuOpen
                            selectedIndex = -1
                        },
                        onLongPress = {
                            settingsOpen = true
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (menuOpen) "X" else "R",
                color = Color(0xEEFFFFFF),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }

    if (menuOpen && currentProfile.items.isNotEmpty()) {
        val items = currentProfile.items
        val radialScale = currentProfile.scale
        val radiusDp = 122.dp * radialScale
        val innerRadiusDp = 42.dp * radialScale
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
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick profile switcher when user has multiple menus
                if (profiles.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xCC111520))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        profiles.forEachIndexed { idx, prof ->
                            val isAct = idx == safeProfileIndex
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isAct) Color(0xFF3B82F6) else Color.Transparent)
                                    .clickable {
                                        activeProfileIndex = idx
                                        selectedIndex = -1
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = prof.name,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .size(diameterDp)
                        .pointerInput(items, radialScale) {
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
                                fireKeys(items[idx].keys)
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
                            val isSelected = index == selectedIndex
                            val sliceColor = if (isSelected) Color(0xEE3B82F6) else Color(0xCC1E2433)
                            drawArc(
                                color = sliceColor,
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                size = arcSize
                            )
                            drawArc(
                                color = if (isSelected) Color.White else Color(0x66FFFFFF),
                                startAngle = startAngle,
                                sweepAngle = sweep,
                                useCenter = true,
                                size = arcSize,
                                style = Stroke(width = if (isSelected) 3.dp.toPx() else 2.dp.toPx())
                            )
                        }

                        drawCircle(
                            color = Color(0xEE111520),
                            radius = innerRadiusDp.toPx(),
                            center = Offset(size.width / 2f, size.height / 2f)
                        )
                        drawCircle(
                            color = Color(0xCCFFFFFF),
                            radius = innerRadiusDp.toPx(),
                            center = Offset(size.width / 2f, size.height / 2f),
                            style = Stroke(width = 1.5.dp.toPx())
                        )
                    }

                    val labelRadiusPx = with(density) { ((radiusDp + innerRadiusDp) / 2f).toPx() }
                    items.forEachIndexed { index, item ->
                        val angleRad = ((-90f + (index + 0.5f) * (360f / items.size)) * PI / 180.0)
                        val offsetX = (cos(angleRad) * labelRadiusPx).roundToInt()
                        val offsetY = (sin(angleRad) * labelRadiusPx).roundToInt()
                        Text(
                            text = item.label,
                            color = Color.White,
                            fontSize = ((if (index == selectedIndex) 13.5f else 11.5f) * radialScale).sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.offset { IntOffset(offsetX, offsetY) }
                        )
                    }

                    Text(
                        text = if (selectedIndex in items.indices) items[selectedIndex].label else "⚙",
                        color = Color.White,
                        fontSize = if (selectedIndex in items.indices) (12f * radialScale).sp else (20f * radialScale).sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    if (settingsOpen) {
        RadialSettingsDialog(
            profiles = profiles,
            triggerVisible = triggerVisible,
            onToggleVisible = { visible ->
                triggerVisible = visible
                prefs.edit().putBoolean(RADIAL_KEY_VISIBLE, visible).apply()
            },
            onSaveAll = { updated ->
                profiles.clear()
                profiles.addAll(updated)
                if (activeProfileIndex !in profiles.indices) activeProfileIndex = 0
                saveRadialProfiles(context, updated)
                syncBridgeTriggers(updated)
            },
            onResetAll = {
                val defaults = defaultRadialProfiles()
                profiles.clear()
                profiles.addAll(defaults)
                activeProfileIndex = 0
                triggerVisible = true
                prefs.edit().putBoolean(RADIAL_KEY_VISIBLE, true).apply()
                saveRadialProfiles(context, defaults)
                syncBridgeTriggers(defaults)
            },
            onDismiss = { settingsOpen = false }
        )
    }
}

@Composable
private fun RadialSettingsDialog(
    profiles: List<RadialMenuProfile>,
    triggerVisible: Boolean,
    onToggleVisible: (Boolean) -> Unit,
    onSaveAll: (List<RadialMenuProfile>) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val draftProfiles = remember(profiles) {
        mutableStateListOf<RadialMenuProfile>().apply { addAll(profiles) }
    }
    var editIdx by remember { mutableIntStateOf(0) }
    val safeIdx = editIdx.coerceIn(0, (draftProfiles.size - 1).coerceAtLeast(0))
    val current = draftProfiles[safeIdx]

    var pickingControllerSlot by remember { mutableIntStateOf(0) } // 1 = primary, 2 = secondary
    var pickingKeysForItem by remember { mutableIntStateOf(-1) }

    fun updateCurrent(transform: (RadialMenuProfile) -> RadialMenuProfile) {
        draftProfiles[safeIdx] = transform(draftProfiles[safeIdx])
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.78f)
                .widthIn(min = 420.dp, max = 760.dp)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(20.dp),
            color = Color(0xFF1A1F2E),
            contentColor = Color.White
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Radial Menus Settings",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Show R Button on Screen", fontSize = 12.sp, color = Color(0xFFE5E7EB))
                    Switch(checked = triggerVisible, onCheckedChange = onToggleVisible)
                }

                // Tabs to switch / add / delete independent Radial Menus
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    draftProfiles.forEachIndexed { idx, prof ->
                        val active = idx == safeIdx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF3B82F6) else Color(0xFF2B3245))
                                .clickable { editIdx = idx }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = prof.name,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (draftProfiles.size < 4) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF374151))
                                .clickable {
                                    val newNum = draftProfiles.size + 1
                                    draftProfiles.add(
                                        RadialMenuProfile(
                                            name = "Menu $newNum",
                                            primaryButton = KeyEvent.KEYCODE_BUTTON_THUMBL,
                                            secondaryButton = KeyEvent.KEYCODE_UNKNOWN,
                                            scale = 1.0f,
                                            items = listOf(
                                                RadialActionItem("Action 1", listOf("GLFW_KEY_1")),
                                                RadialActionItem("Action 2", listOf("GLFW_KEY_2")),
                                                RadialActionItem("Action 3", listOf("GLFW_KEY_3")),
                                                RadialActionItem("Action 4", listOf("GLFW_KEY_4"))
                                            )
                                        )
                                    )
                                    editIdx = draftProfiles.lastIndex
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text("+ Menu", color = Color(0xFF93C5FD), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Menu name & delete button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = current.name,
                        onValueChange = { newName -> updateCurrent { it.copy(name = newName.take(12)) } },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        label = { Text("Menu Name", fontSize = 10.sp) }
                    )
                    if (draftProfiles.size > 1) {
                        OutlinedButton(onClick = {
                            draftProfiles.removeAt(safeIdx)
                            editIdx = (safeIdx - 1).coerceAtLeast(0)
                        }) {
                            Text("Del", color = Color(0xFFF87171), fontSize = 12.sp)
                        }
                    }
                }

                // Controller hold trigger: Button 1 + optional Button 2 (Combo!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("Hold:", fontSize = 12.sp, color = Color(0xFFE5E7EB))
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { pickingControllerSlot = 1 }
                    ) {
                        Text(controllerButtonName(current.primaryButton), color = Color.White, fontSize = 12.sp)
                    }
                    Text("+", fontSize = 14.sp, color = Color(0xFF9CA3AF))
                    OutlinedButton(
                        modifier = Modifier.weight(1f),
                        onClick = { pickingControllerSlot = 2 }
                    ) {
                        Text(controllerButtonName(current.secondaryButton), color = Color.White, fontSize = 12.sp)
                    }
                }

                // Size slider
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Radial Size: ${(current.scale * 100).roundToInt()}%",
                        fontSize = 12.sp,
                        color = Color(0xFFD1D5DB)
                    )
                    Slider(
                        value = current.scale,
                        onValueChange = { s -> updateCurrent { it.copy(scale = s.coerceIn(0.75f, 1.6f)) } },
                        valueRange = 0.75f..1.6f
                    )
                }

                // Shortcuts list (each supports custom Display Name + up to 3 keys combo!)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(current.items) { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = item.label,
                                onValueChange = { newLabel ->
                                    val next = current.items.toMutableList()
                                    next[idx] = item.copy(label = newLabel.take(14))
                                    updateCurrent { it.copy(items = next) }
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                label = { Text("Display Name", fontSize = 10.sp) }
                            )
                            OutlinedButton(onClick = { pickingKeysForItem = idx }) {
                                Text(
                                    text = keysComboLabel(item.keys),
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                            if (current.items.size > 1) {
                                OutlinedButton(onClick = {
                                    val next = current.items.toMutableList()
                                    next.removeAt(idx)
                                    updateCurrent { it.copy(items = next) }
                                }) {
                                    Text("X", color = Color(0xFFF87171), fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }

                if (current.items.size < 12) {
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val next = current.items + RadialActionItem("Custom", listOf("GLFW_KEY_A"))
                            updateCurrent { it.copy(items = next) }
                        }
                    ) {
                        Text("+ Add Shortcut", color = Color.White, fontSize = 12.sp)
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
                            onResetAll()
                            draftProfiles.clear()
                            draftProfiles.addAll(defaultRadialProfiles())
                            editIdx = 0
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
                            onSaveAll(draftProfiles.toList())
                            onDismiss()
                        }
                    ) {
                        Text("Save", fontSize = 12.sp)
                    }
                }
            }
        }
    }

    if (pickingControllerSlot == 1 || pickingControllerSlot == 2) {
        val currentCode = if (pickingControllerSlot == 1) current.primaryButton else current.secondaryButton
        Dialog(onDismissRequest = { pickingControllerSlot = 0 }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1A1F2E),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (pickingControllerSlot == 1) "Pick Primary Hold Button" else "Pick 2nd Combo Button (Optional)",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(selectableControllerTriggers) { (label, code) ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (currentCode == code) Color(0xFF3B82F6) else Color(0xFF2B3245))
                                    .clickable {
                                        if (pickingControllerSlot == 1) {
                                            updateCurrent { it.copy(primaryButton = code) }
                                        } else {
                                            updateCurrent { it.copy(secondaryButton = code) }
                                        }
                                        pickingControllerSlot = 0
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    OutlinedButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { pickingControllerSlot = 0 }
                    ) {
                        Text("Close", color = Color.White)
                    }
                }
            }
        }
    }

    if (pickingKeysForItem in current.items.indices) {
        val targetItem = current.items[pickingKeysForItem]
        val selectedKeys = remember(pickingKeysForItem, safeIdx) {
            mutableStateListOf<String>().apply { addAll(targetItem.keys) }
        }
        Dialog(onDismissRequest = { pickingKeysForItem = -1 }) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFF1A1F2E),
                contentColor = Color.White
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pick Keys (up to 3): ${keysComboLabel(selectedKeys)}",
                        fontSize = 14.sp,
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
                            val isChosen = keycode in selectedKeys
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isChosen) Color(0xFF3B82F6) else Color(0xFF2B3245))
                                    .clickable {
                                        if (isChosen) {
                                            selectedKeys.remove(keycode)
                                        } else if (selectedKeys.size < 3) {
                                            selectedKeys.add(keycode)
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(display, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = { selectedKeys.clear() }
                        ) {
                            Text("Clear", color = Color.White, fontSize = 12.sp)
                        }
                        Button(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (selectedKeys.isNotEmpty()) {
                                    val next = current.items.toMutableList()
                                    next[pickingKeysForItem] = targetItem.copy(keys = selectedKeys.toList())
                                    updateCurrent { it.copy(items = next) }
                                }
                                pickingKeysForItem = -1
                            }
                        ) {
                            Text("Done", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}
