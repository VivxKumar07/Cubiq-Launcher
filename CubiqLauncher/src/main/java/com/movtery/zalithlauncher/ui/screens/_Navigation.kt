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
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.ui.screens

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.scene.Scene
import com.movtery.zalithlauncher.setting.AllSettings
import com.movtery.zalithlauncher.utils.animation.StepsEasing
import com.movtery.zalithlauncher.utils.animation.TransitionAnimationType
import com.movtery.zalithlauncher.utils.animation.getAnimateSpeed
import kotlin.reflect.KClass

/**
 * 兼容嵌套NavDisplay的返回事件处理
 */
fun <E: TitledNavKey> onBack(currentBackStack: NavBackStack<E>) {
    when (val key = currentBackStack.lastOrNull()) {
        //普通的屏幕，直接退出当前堆栈的上层
        is NormalNavKey -> currentBackStack.removeLastOrNull()
        is BackStackNavKey<*> -> {
            if (key.backStack.size <= 1) {
                //嵌套屏幕的堆栈处于最后一个屏幕的状态
                //可以退出当前堆栈的上层了
                currentBackStack.removeLastOrNull()
            } else {
                //退出子堆栈的上层屏幕
                key.backStack.removeLastOrNull()
            }
        }
    }
}

/**
 * 检查是否可以从当前堆栈返回（而不是退出应用）
 * Returns true if back navigation is possible within the stack.
 */
fun <E: TitledNavKey> canNavigateBack(currentBackStack: NavBackStack<E>): Boolean {
    return when (val key = currentBackStack.lastOrNull()) {
        is NormalNavKey -> currentBackStack.size > 1
        is BackStackNavKey<*> -> key.backStack.size > 1 || currentBackStack.size > 1
        else -> false
    }
}

fun <E: TitledNavKey> NavBackStack<E>.navigateOnce(key: E) {
    if (key == lastOrNull()) return //防止反复加载
    clearWith(key)
}

fun <E: TitledNavKey> NavBackStack<E>.navigateTo(screenKey: E, useClassEquality: Boolean = false) {
    val current = lastOrNull()
    if (useClassEquality) {
        if (current != null && screenKey::class == current::class) return //防止反复加载
    } else {
        if (screenKey == current) return //防止反复加载
    }
    add(screenKey)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(remove: KClass<*>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class == remove
    }
    navigateTo(screenKey, useClassEquality)
}

fun <E: TitledNavKey> NavBackStack<E>.removeAndNavigateTo(removes: List<KClass<*>>, screenKey: E, useClassEquality: Boolean = false) {
    removeIf { key ->
        key::class in removes
    }
    navigateTo(screenKey, useClassEquality)
}

/**
 * 清除所有栈，并加入指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearWith(navKey: E) {
    val targetClass = navKey::class.java
    if (none { it::class.java == targetClass }) {
        //提前加入，避免让 Nav3 看到空帧
        add(navKey)
    }
    removeIf { it::class.java != targetClass }
}

/**
 * 清除指定的key
 */
fun <E: TitledNavKey> NavBackStack<E>.clearKeys(vararg navKeys: E) {
    val classes = navKeys.map { it::class.java }
    removeIf { it::class.java in classes }
}

fun <E: TitledNavKey> NavBackStack<E>.addIfEmpty(navKey: E) {
    if (isEmpty()) {
        add(navKey)
    }
}

@Composable
fun rememberSwapTween(): FiniteAnimationSpec<Float> {
    val speed = AllSettings.launcherAnimateSpeed.state
    return remember(speed) {
        tween(durationMillis = (getAnimateSpeed() / 5) * 2)
    }
}

@Composable
fun <T : Any> rememberTransitionSpec(
    reverse: Boolean = false
): AnimatedContentTransitionScope<Scene<T>>.() -> ContentTransform {
    val type = AllSettings.launcherSwapAnimateType.state
    val speed = AllSettings.launcherAnimateSpeed.state
    return remember(type, speed, reverse) {
        val durationMs: Int = (getAnimateSpeed() / 5) * 2
        val fadeSpec: FiniteAnimationSpec<Float> = when (type) {
            TransitionAnimationType.CLOSE -> snap()
            else -> tween(durationMillis = durationMs)
        }
        val millida = type == TransitionAnimationType.MILLIDA_SLIDE
        // Millida's screen hop is short and quantised; keep it inside that window even if
        // the global animation speed slider is wired to something much longer.
        val millidaMs: Int = when {
            durationMs < 120 -> 120
            durationMs > 260 -> 260
            else -> durationMs
        }

        {
            if (millida) {
                val direction = if (reverse) -1 else 1
                val smoothSpec = tween<androidx.compose.ui.unit.IntOffset>(
                    durationMillis = millidaMs,
                    easing = androidx.compose.animation.core.CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                )
                val smoothFade = tween<Float>(
                    durationMillis = millidaMs,
                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                )
                ContentTransform(
                    targetContentEnter = slideInHorizontally(
                        animationSpec = smoothSpec,
                        initialOffsetX = { full -> direction * (full / 10) }
                    ) + fadeIn(animationSpec = smoothFade),
                    initialContentExit = slideOutHorizontally(
                        animationSpec = smoothSpec,
                        targetOffsetX = { full -> -direction * (full / 16) }
                    ) + fadeOut(animationSpec = smoothFade),
                )
            } else {
                ContentTransform(
                    fadeIn(animationSpec = fadeSpec),
                    fadeOut(animationSpec = fadeSpec),
                )
            }
        }
    }
}