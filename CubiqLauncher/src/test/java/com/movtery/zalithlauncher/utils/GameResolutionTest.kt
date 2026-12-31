package com.movtery.zalithlauncher.utils

import androidx.compose.ui.unit.IntSize
import com.movtery.zalithlauncher.setting.enums.ResolutionRule
import org.junit.Assert.assertEquals
import org.junit.Test

class GameResolutionTest {
    @Test fun portraitHostUsesLandscapeBufferAndCenteredViewport() {
        val host = IntSize(1080, 2400)
        val render = computeGameRenderSize(host, ResolutionRule.PERCENTAGE, 75, 0, 0, true)
        assertEquals(IntSize(1800, 810), render)
        val layout = computeGameDisplayLayout(host, render)
        assertEquals(IntSize(1080, 486), layout.displaySize)
        assertEquals(957, layout.offset.y)
    }

    @Test fun portraitCustomSizeIsRotatedOnlyForLandscapePolicy() {
        val host = IntSize(2400, 1080)
        assertEquals(IntSize(1920, 1080),
            computeGameRenderSize(host, ResolutionRule.CUSTOM, 100, 1080, 1920, true))
        assertEquals(IntSize(1080, 1920),
            computeGameRenderSize(host, ResolutionRule.CUSTOM, 100, 1080, 1920, false))
    }

    @Test fun stableLandscapeSizeDoesNotChangeOnRotation() {
        val size = IntSize(2400, 1080)
        assertEquals(size, computeGameRenderSize(size, ResolutionRule.PERCENTAGE, 100, 0, 0, true))
        assertEquals(size, computeGameRenderSize(IntSize(1080, 2400), ResolutionRule.CUSTOM, 100, 0, 0, true))
    }
}
