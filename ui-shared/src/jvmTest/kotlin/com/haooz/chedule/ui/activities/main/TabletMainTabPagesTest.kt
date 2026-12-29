package com.haooz.chedule.ui.activities.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import org.jetbrains.skia.Bitmap

class TabletMainTabPagesTest {
    @Test
    fun keepsOutgoingPageUntilTheNewPageCanBeDrawn() {
        val colors = listOf(Color.Red, Color.Blue, Color.Yellow, Color.Cyan, Color.Green)
        val current = mutableIntStateOf(1)
        val previous = mutableIntStateOf(-1)
        val progress = mutableFloatStateOf(1f)
        val scene = ImageComposeScene(536, 360, density = Density(1f)) {
            TabletMainTabPages(
                modifier = Modifier.fillMaxSize(),
                currentPage = current.intValue,
                fromPage = previous.intValue,
                active = previous.intValue >= 0,
                progress = { progress.floatValue },
                pageCount = colors.size,
            ) { page -> Box(Modifier.fillMaxSize().background(colors[page])) }
        }
        fun pixel() = scene.render().use { image ->
            Bitmap.makeFromImage(image).use { it.getColor(268, 180) }
        }
        try {
            assertEquals(Color.Blue.toArgb(), pixel())
            for (target in listOf(3, 4, 2, 0, 1)) {
                val old = colors[current.intValue].toArgb()
                val next = colors[target].toArgb()
                previous.intValue = current.intValue
                current.intValue = target
                progress.floatValue = 0f
                assertEquals(old, pixel())
                progress.floatValue = 0.5f
                val middle = pixel()
                assertNotEquals(old, middle)
                assertNotEquals(next, middle)
                assertNotEquals(0, middle ushr 24)
                progress.floatValue = 1f
                assertEquals(next, pixel())
                previous.intValue = -1
                assertEquals(next, pixel())
            }
        } finally {
            scene.close()
        }
    }
}
