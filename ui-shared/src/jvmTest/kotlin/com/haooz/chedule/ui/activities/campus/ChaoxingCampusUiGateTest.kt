package com.haooz.chedule.ui.activities.campus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import com.haooz.chedule.data.campus.CampusHomework
import com.haooz.chedule.data.campus.HomeworkSubject
import com.haooz.chedule.data.campus.StudyDesk
import com.haooz.chedule.data.campus.StudyItem
import com.haooz.chedule.data.campus.StudyRoute
import com.haooz.chedule.data.campus.StudySnapshot
import com.haooz.nexioui.theme.NexioTheme
import kotlinx.datetime.LocalDate
import org.jetbrains.skia.Bitmap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChaoxingCampusUiGateTest {
    private val nucSchool = SchoolSummary(
        packName = "中北大学（本科教务）",
        configured = true,
        packId = "nuc",
        chaoxingPortal = "https://nuc.fanya.chaoxing.com/portal",
    )

    private fun hasVisiblePixels(scene: ImageComposeScene): Boolean =
        scene.render().use { frame ->
            Bitmap.makeFromImage(frame).use { pixels ->
                for (y in 0 until pixels.height step 4) {
                    for (x in 0 until pixels.width step 4) {
                        if ((pixels.getColor(x, y) ushr 24) > 0) return true
                    }
                }
                false
            }
        }

    @Test
    fun campusEntriesHideHomeworkCardWhenChaoxingIsUnsupportedAndKeepNucServices() {
        val renderedIos = mutableSetOf<CampusService>()
        val iosScene = ImageComposeScene(420, 720, density = Density(1f)) {
            NexioTheme(isDark = false) {
                CampusEntries(
                    exams = emptyList(),
                    today = LocalDate(2026, 9, 10),
                    school = nucSchool,
                    entryModifier = { service ->
                        renderedIos += service
                        Modifier
                    },
                    onOpen = {},
                    chaoxingSupported = false,
                )
            }
        }
        try {
            iosScene.render().close()
        } finally {
            iosScene.close()
        }
        assertFalse(CampusService.Homework in renderedIos)
        assertEquals(
            setOf(
                CampusService.Login,
                CampusService.Exams,
                CampusService.Grades,
                CampusService.Update,
                CampusService.Credits,
                CampusService.Pickup,
            ),
            renderedIos,
        )

        val renderedSupported = mutableSetOf<CampusService>()
        val androidScene = ImageComposeScene(420, 720, density = Density(1f)) {
            NexioTheme(isDark = false) {
                CampusEntries(
                    exams = emptyList(),
                    today = LocalDate(2026, 9, 10),
                    school = nucSchool,
                    entryModifier = { service ->
                        renderedSupported += service
                        Modifier
                    },
                    onOpen = {},
                    chaoxingSupported = true,
                )
            }
        }
        try {
            androidScene.render().close()
        } finally {
            androidScene.close()
        }
        assertTrue(CampusService.Homework in renderedSupported)
        assertEquals(CampusService.entries.toSet(), renderedSupported)
    }

    @Test
    fun studyTodayIsNoOpWhenChaoxingIsUnsupported() {
        val previous = StudyDesk.snapshot.value
        val subject = HomeworkSubject("s1", "大学物理", "王老师")
        val task = CampusHomework("实验报告", "2099-01-01 23:59", "未提交", "42", remote = true)
        StudyDesk.publish(
            StudySnapshot(
                school = "nuc",
                schedule = "s1",
                subjects = listOf(subject),
                items = listOf(StudyItem(subject, task)),
                updatedAt = 1_000L,
            ),
        )
        try {
            val iosScene = ImageComposeScene(380, 180, density = Density(1f)) {
                NexioTheme(isDark = false) {
                    StudyToday(chaoxingSupported = false)
                }
            }
            try {
                assertFalse(hasVisiblePixels(iosScene))
            } finally {
                iosScene.close()
            }

            val androidScene = ImageComposeScene(380, 180, density = Density(1f)) {
                NexioTheme(isDark = false) {
                    StudyToday(chaoxingSupported = true)
                }
            }
            try {
                assertTrue(hasVisiblePixels(androidScene))
            } finally {
                androidScene.close()
            }
        } finally {
            StudyDesk.publish(previous)
        }
    }

    @Test
    fun studyOverlayClearsRouteAndRendersNothingWhenChaoxingIsUnsupported() {
        val previousRoute = StudyDesk.route.value
        try {
            var loadedSchool = false
            var openedContent = false
            StudyDesk.route.value = StudyRoute(HomeworkSubject("s1", "大学物理", "王老师"))
            val iosScene = ImageComposeScene(380, 240, density = Density(1f)) {
                NexioTheme(isDark = false) {
                    StudyOverlay(
                        chaoxingSupported = false,
                        schoolLoader = {
                            loadedSchool = true
                            nucSchool
                        },
                    ) { _, _, _ ->
                        openedContent = true
                        Box(Modifier.fillMaxSize().background(Color.Red))
                    }
                }
            }
            try {
                assertFalse(hasVisiblePixels(iosScene))
                iosScene.render(100_000_000L).close()
            } finally {
                iosScene.close()
            }
            assertFalse(loadedSchool)
            assertFalse(openedContent)
            assertNull(StudyDesk.route.value)

            var openedSupportedContent = false
            StudyDesk.route.value = StudyRoute(HomeworkSubject("s1", "大学物理", "王老师"))
            val androidScene = ImageComposeScene(380, 240, density = Density(1f)) {
                NexioTheme(isDark = false) {
                    StudyOverlay(
                        chaoxingSupported = true,
                        schoolLoader = { nucSchool },
                    ) { _, _, _ ->
                        openedSupportedContent = true
                        Box(Modifier.fillMaxSize().background(Color.Red))
                    }
                }
            }
            try {
                assertTrue(hasVisiblePixels(androidScene))
            } finally {
                androidScene.close()
            }
            assertTrue(openedSupportedContent)
        } finally {
            StudyDesk.route.value = previousRoute
        }
    }
}
