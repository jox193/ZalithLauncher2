/*
 * Zalith Launcher 2 (NexaCraft)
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

package com.movtery.zalithlauncher.game.renderer.renderers

import com.movtery.zalithlauncher.game.renderer.RendererInterface

object LTWRenderer : RendererInterface {
    override fun getRendererId(): String = "opengles3_ltw_nexacraft"

    override fun getUniqueIdentifier(): String = "d7a4f2c1-9b3e-4e8a-8c5d-1f6e2b4a9013"

    override fun getRendererName(): String = "LTW (NexaCraft)"

    override fun getRendererSummary(): String = "OpenGL 3.3+ (Lightweight)"

    override fun getRendererEnv(): Lazy<Map<String, String>> = lazy {
        mapOf(
            "LIBGL_ES" to "3",
            "LIBGL_NOERROR" to "1",
            "LTW_NEVER_FLUSH_BUFFERS" to "1",
            "LTW_COHERENT_DYNAMIC_STORAGE" to "1",
            "LTW_DEBUG" to "0"
        )
    }

    override fun getDlopenLibrary(): Lazy<List<String>> = lazy { emptyList() }

    override fun getRendererLibrary(): String = "libltw.so"

    override fun getRendererEGL(): String = "libltw.so"
}
