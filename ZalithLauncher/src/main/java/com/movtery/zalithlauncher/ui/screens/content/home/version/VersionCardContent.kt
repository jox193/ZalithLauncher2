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

package com.movtery.zalithlauncher.ui.screens.content.home.version

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.movtery.cardgrid.model.CardInteraction
import com.movtery.cardgrid.model.CardSize
import com.movtery.cardgrid.model.CardSizeClass
import com.movtery.cardgrid.model.CardState
import com.movtery.zalithlauncher.R
import com.movtery.zalithlauncher.game.version.installed.Version
import com.movtery.zalithlauncher.ui.components.LittleTextLabel
import com.movtery.zalithlauncher.ui.components.MarqueeText
import com.movtery.zalithlauncher.ui.screens.content.elements.VersionIconImage
import com.movtery.zalithlauncher.ui.screens.content.home.CardIconShape
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** 版本卡片启动回调 */
val LocalHomeCardLauncher = staticCompositionLocalOf<(Version) -> Unit> { {} }
/** 版本卡片打开版本设置屏的回调 */
val LocalHomeCardVersionSettings = staticCompositionLocalOf<(Version) -> Unit> { {} }

/**
 * Compact NexaCraft Version Shortcut Card:
 * - Shows clean icon + concise name below (no cluttered metadata or giant buttons).
 * - Single tap: launches the game.
 * - Double tap: opens version/shortcut settings.
 * - Long press: handled by CardGrid edit/move mode.
 */
@Composable
fun CardState.VersionCardContent(cardId: String) {
    val states by VersionCardManager.cards.collectAsStateWithLifecycle()
    val card = remember(states, cardId) {
        states.firstOrNull { it.record.cardId == cardId }
    }
    val version = (card?.status as? VersionCardStatus.Available)?.version
    val onLaunch = LocalHomeCardLauncher.current
    val onOpenSettings = LocalHomeCardVersionSettings.current

    val currentVersion by rememberUpdatedState(version)
    val currentInteraction by rememberUpdatedState(interaction)
    val scope = rememberCoroutineScope()

    val iconSize = compactIconSizeFor(sizeClass)
    val showLabel = sizeClass.height >= CardSizeClass.MEDIUM || sizeClass.width >= CardSizeClass.MEDIUM

    Box(
        modifier = Modifier
            .fillMaxSize()
            .homeCardTapGestures(
                doubleTapDelayMs = 260L,
                onSingleTap = {
                    if (currentInteraction == CardInteraction.Idle) {
                        currentVersion?.let(onLaunch)
                    }
                },
                onDoubleTap = {
                    if (currentInteraction == CardInteraction.Idle) {
                        currentVersion?.let(onOpenSettings)
                    }
                },
                scope = scope
            )
            .padding(8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            VersionIconImage(
                modifier = Modifier
                    .size(iconSize)
                    .clip(CardIconShape),
                version = version
            )

            if (showLabel) {
                card?.record?.versionName?.let { name ->
                    MarqueeText(
                        modifier = Modifier
                            .fillMaxWidth()
                            .let { if (version == null) it.alpha(0.55f) else it },
                        text = name,
                        style = MaterialTheme.typography.labelMedium.copy(textAlign = TextAlign.Center)
                    )
                }
            }

            when (card?.status) {
                is VersionCardStatus.Deleted -> StatusPlaceholder(
                    text = stringResource(R.string.home_version_card_deleted)
                )
                is VersionCardStatus.Inaccessible -> StatusPlaceholder(
                    text = stringResource(R.string.home_version_card_inaccessible)
                )
                else -> Unit
            }
        }
    }
}

private fun compactIconSizeFor(sizeClass: CardSize): Dp {
    return when {
        sizeClass.width >= CardSizeClass.LARGE && sizeClass.height >= CardSizeClass.LARGE -> 64.dp
        sizeClass.width >= CardSizeClass.MEDIUM && sizeClass.height >= CardSizeClass.MEDIUM -> 52.dp
        sizeClass.height == CardSizeClass.COMPACT -> 36.dp
        else -> 44.dp
    }
}

/**
 * Distinguishes single-tap (launch) and double-tap (settings) while leaving
 * long-press completely untouched for CardGrid's native edit/move mode.
 */
private fun Modifier.homeCardTapGestures(
    doubleTapDelayMs: Long,
    onSingleTap: () -> Unit,
    onDoubleTap: () -> Unit,
    scope: kotlinx.coroutines.CoroutineScope
): Modifier = pointerInput(Unit) {
    var pendingSingleTap: Job? = null
    var lastTapTimeMs = 0L

    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (down.isConsumed) return@awaitEachGesture
        val startPosition = down.position
        val slopPx = viewConfiguration.touchSlop
        val longPressMillis = viewConfiguration.longPressTimeoutMillis

        val tapped = withTimeoutOrNull(longPressMillis) {
            while (true) {
                val event = awaitPointerEvent()
                val change = event.changes.firstOrNull { it.id == down.id } ?: continue
                if ((change.position - startPosition).getDistance() > slopPx) {
                    return@withTimeoutOrNull false
                }
                if (!change.pressed) return@withTimeoutOrNull true
            }
            @Suppress("UNREACHABLE_CODE") false
        } ?: false

        if (tapped) {
            val now = System.currentTimeMillis()
            if (now - lastTapTimeMs <= doubleTapDelayMs && pendingSingleTap?.isActive == true) {
                pendingSingleTap?.cancel()
                pendingSingleTap = null
                lastTapTimeMs = 0L
                onDoubleTap()
            } else {
                lastTapTimeMs = now
                pendingSingleTap?.cancel()
                pendingSingleTap = scope.launch {
                    delay(doubleTapDelayMs)
                    pendingSingleTap = null
                    lastTapTimeMs = 0L
                    onSingleTap()
                }
            }
        }
    }
}

@Composable
private fun StatusPlaceholder(text: String) {
    LittleTextLabel(
        text = text,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        textStyle = MaterialTheme.typography.labelSmall
    )
}
