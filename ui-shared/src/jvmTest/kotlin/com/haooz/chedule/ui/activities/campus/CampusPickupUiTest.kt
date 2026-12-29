package com.haooz.chedule.ui.activities.campus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.haooz.chedule.data.campus.PickupDestination
import com.haooz.nexioui.theme.NexioTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CampusPickupUiTest {
    @Test
    fun pickupEntryIsVisibleBeforeSchoolLoginOnBothIosAndAndroid() {
        for (chaoxingSupported in listOf(false, true)) {
            val rendered = mutableSetOf<CampusService>()
            val scene = ImageComposeScene(420, 820, density = Density(1f)) {
                NexioTheme(isDark = false) {
                    CampusEntries(
                        exams = emptyList(),
                        today = LocalDate(2026, 9, 10),
                        school = SchoolSummary(),
                        entryModifier = { service ->
                            rendered += service
                            Modifier
                        },
                        onOpen = {},
                        chaoxingSupported = chaoxingSupported,
                    )
                }
            }
            try {
                scene.render().close()
            } finally {
                scene.close()
            }
            assertTrue(CampusService.Pickup in rendered)
            assertFalse(CampusService.Homework in rendered)
        }
    }

    @Test
    fun pickupSectionsSplitCodesAndPendingAndDispatchShortcutsByPlatform() {
        assertEquals(
            listOf(PickupDestination.CAINIAO, PickupDestination.TAOBAO, PickupDestination.PINDUODUO),
            PickupCodeDestinations,
        )
        assertEquals(
            listOf(PickupDestination.TAOBAO_PENDING, PickupDestination.PINDUODUO_PENDING),
            PickupPendingDestinations,
        )

        val pinned = mutableListOf<PickupDestination>()
        val copied = mutableListOf<String>()
        for (dest in PickupDestination.entries) {
            dispatchPickupShortcutAction(
                destination = dest,
                canPinShortcut = true,
                onPinShortcut = { pinned += it },
                onCopyShortcutUrl = { copied += it },
            )
            dispatchPickupShortcutAction(
                destination = dest,
                canPinShortcut = false,
                onPinShortcut = { pinned += it },
                onCopyShortcutUrl = { copied += it },
            )
        }
        assertEquals(PickupDestination.entries.toList(), pinned)
        assertEquals(
            PickupDestination.entries.map { PickupDestination.deepLinkUrl(it) },
            copied,
        )
    }

    @Test
    fun pickupSectionsRenderCleanlyInLightAndDarkForAndroidAndIosModes() {
        for (dark in listOf(false, true)) {
            for (canPin in listOf(true, false)) {
                var surfaceColor = 0
                val scene = ImageComposeScene(420, 960, density = Density(1f)) {
                    NexioTheme(isDark = dark) {
                        surfaceColor = NexioTheme.colorScheme.surface.toArgb()
                        LazyColumn(
                            modifier = Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            campusPickupSections(
                                canPinShortcut = canPin,
                                onOpen = {},
                                onPinShortcut = {},
                                onCopyShortcutUrl = {},
                            )
                        }
                    }
                }
                try {
                    scene.render().use { frame ->
                        Bitmap.makeFromImage(frame).use { pixels ->
                            var nonSurface = 0
                            for (y in 0 until pixels.height step 8) {
                                for (x in 0 until pixels.width step 8) {
                                    if (pixels.getColor(x, y) != surfaceColor) nonSurface++
                                }
                            }
                            assertTrue(nonSurface > 100, "Expected rendered cards for dark=$dark canPin=$canPin")
                            assertNotEquals(0, surfaceColor ushr 24)
                        }
                    }
                } finally {
                    scene.close()
                }
            }
        }
    }
}
