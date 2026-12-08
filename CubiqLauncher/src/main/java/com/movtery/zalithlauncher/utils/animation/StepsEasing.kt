/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.utils.animation

import androidx.compose.animation.core.Easing
import kotlin.math.floor
import kotlin.math.max

/**
 * Quantised easing: the animated value only changes in [count] equal hops instead of
 * gliding, which reads as the stepped pixel-art motion the Millida launcher uses for
 * its screen changes.
 */
class StepsEasing(private val count: Int) : Easing {
    override fun transform(fraction: Float): Float {
        if (fraction >= 1f) return 1f
        val steps = max(1, count)
        return floor(fraction * steps) / steps
    }

    override fun equals(other: Any?): Boolean = other is StepsEasing && other.count == count

    override fun hashCode(): Int = count
}
