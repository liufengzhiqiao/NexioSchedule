package com.haooz.chedule.ui.activities.campus

import com.haooz.chedule.data.campus.CampusHomework
import com.haooz.chedule.data.campus.CampusPackParser
import com.haooz.chedule.data.campus.HomeworkSubject
import com.haooz.chedule.data.campus.StudyItem
import com.haooz.chedule.data.campus.StudySnapshot
import com.haooz.chedule.ui.activities.classschedule.resolveCourseCardHomeworkBadgeCount
import com.haooz.chedule.ui.utils.AppPlatform
import com.haooz.chedule.ui.utils.supportsChaoxingHomework
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChaoxingPlatformGateTest {
    private val nucPackJson = """
        {
          "protocol_version": 2,
          "id": "nuc",
          "name": "中北大学（本科教务）",
          "version": "1.1.1",
          "category": "school",
          "webSession": true,
          "weComPortal": {
            "entry": "https://xmh.nuc.edu.cn/",
            "authPage": "https://zhrz.nuc.edu.cn/cas/login"
          },
          "chaoxingPortal": "https://nuc.fanya.chaoxing.com/portal",
          "fields": [
            { "key": "cookie", "label": "企业微信登录", "kind": "secret", "required": true },
            { "key": "baseUrl", "label": "教务地址", "kind": "url", "required": true, "default": "https://zhjw.nuc.edu.cn/jwglxt/" }
          ],
          "capabilities": [
            {
              "id": "timetable",
              "kind": "timetable",
              "title": "学期课表",
              "request": { "method": "POST", "url": "'https://zhjw.nuc.edu.cn/jwglxt/kb'" },
              "once": true,
              "probe": false,
              "term": "'2026-3'",
              "maxSections": "14",
              "rows": "[]",
              "row": {
                "name": "row['kcmc']",
                "code": "row['kch']",
                "sections": "[1, 2]",
                "day": "1",
                "weeks": "[1]"
              }
            },
            {
              "id": "grades",
              "kind": "records",
              "title": "成绩查询",
              "request": { "method": "POST", "url": "'https://zhjw.nuc.edu.cn/jwglxt/cj'" },
              "rows": "[]",
              "rowTitle": "row['kcmc']",
              "columns": []
            },
            {
              "id": "exams",
              "kind": "records",
              "title": "考试安排",
              "request": { "method": "POST", "url": "'https://zhjw.nuc.edu.cn/jwglxt/ks'" },
              "rows": "[]",
              "rowTitle": "row['kcmc']",
              "columns": []
            }
          ]
        }
    """.trimIndent()

    @Test
    fun chaoxingHomeworkIsDisabledOnlyOnIos() {
        assertFalse(AppPlatform.Ios.supportsChaoxingHomework())
        assertTrue(AppPlatform.Android.supportsChaoxingHomework())
        assertTrue(AppPlatform.Desktop.supportsChaoxingHomework())
    }

    @Test
    fun nucSummaryDropsChaoxingPortalOnIosWhilePreservingNonChaoxingCapabilities() {
        val pack = CampusPackParser.parsePack(nucPackJson)
        assertEquals("https://nuc.fanya.chaoxing.com/portal", pack.chaoxingPortal)
        assertNotNull(pack.weComPortal)
        assertEquals("https://zhjw.nuc.edu.cn/jwglxt/", pack.webSessionUrl)
        assertNotNull(pack.timetableCapability())
        assertEquals(setOf("grades", "exams"), pack.recordsCapabilities().map { it.id }.toSet())

        val iosSummary = schoolSummaryFor(
            pack = pack,
            stored = mapOf("cookie" to "JSESSIONID=test"),
            configured = true,
            chaoxingSupported = false,
        )
        assertEquals("nuc", iosSummary.packId)
        assertEquals("中北大学（本科教务）", iosSummary.packName)
        assertTrue(iosSummary.configured)
        assertNull(iosSummary.chaoxingPortal)
        assertFalse(shouldShowChaoxingHomeworkEntry(iosSummary, chaoxingSupported = false))

        val androidSummary = schoolSummaryFor(
            pack = pack,
            stored = mapOf("cookie" to "JSESSIONID=test"),
            configured = true,
            chaoxingSupported = true,
        )
        assertEquals("https://nuc.fanya.chaoxing.com/portal", androidSummary.chaoxingPortal)
        assertTrue(shouldShowChaoxingHomeworkEntry(androidSummary, chaoxingSupported = true))
    }

    @Test
    fun campusServicesKeepAllNonChaoxingEntriesEnabledOnIos() {
        val schoolWithRemotePortal = SchoolSummary(
            packName = "中北大学（本科教务）",
            configured = true,
            packId = "nuc",
            chaoxingPortal = "https://nuc.fanya.chaoxing.com/portal",
        )
        assertFalse(isCampusServiceEnabled(CampusService.Homework, chaoxingSupported = false))
        assertFalse(shouldShowChaoxingHomeworkEntry(schoolWithRemotePortal, chaoxingSupported = false))
        for (service in listOf(
            CampusService.Login,
            CampusService.Exams,
            CampusService.Grades,
            CampusService.Update,
            CampusService.Credits,
            CampusService.Pickup,
        )) {
            assertTrue(isCampusServiceEnabled(service, chaoxingSupported = false), "$service should stay enabled on iOS")
            assertTrue(isCampusServiceEnabled(service, chaoxingSupported = true))
        }
        assertTrue(isCampusServiceEnabled(CampusService.Homework, chaoxingSupported = true))
        assertTrue(shouldShowChaoxingHomeworkEntry(schoolWithRemotePortal, chaoxingSupported = true))
        assertNull(effectiveChaoxingPortal("https://nuc.fanya.chaoxing.com/portal", chaoxingSupported = false))
        assertNull(effectiveChaoxingPortal("   ", chaoxingSupported = true))
    }

    @Test
    fun courseCardHomeworkBadgeIsSuppressedWhenChaoxingIsUnsupported() {
        val subject = HomeworkSubject(scheduleId = "s1", name = "大学物理", teacher = "王老师")
        val task = CampusHomework(
            title = "第一章作业",
            deadline = "2099-01-01 23:59",
            status = "未提交",
            sourceId = "1001",
            remote = true,
        )
        val snapshot = StudySnapshot(
            school = "nuc",
            schedule = "s1",
            subjects = listOf(subject),
            items = listOf(StudyItem(subject, task)),
            updatedAt = 1_000L,
        )

        assertEquals(
            1,
            resolveCourseCardHomeworkBadgeCount(
                snapshot = snapshot,
                scheduleId = "s1",
                courseName = "大学物理",
                teacher = "王老师",
                now = 2_000L,
                isCurrentWeek = true,
                isCourseCancelled = false,
                isHoliday = false,
                chaoxingSupported = true,
            ),
        )
        assertEquals(
            0,
            resolveCourseCardHomeworkBadgeCount(
                snapshot = snapshot,
                scheduleId = "s1",
                courseName = "大学物理",
                teacher = "王老师",
                now = 2_000L,
                isCurrentWeek = true,
                isCourseCancelled = false,
                isHoliday = false,
                chaoxingSupported = false,
            ),
        )
        assertEquals(
            0,
            resolveCourseCardHomeworkBadgeCount(
                snapshot = snapshot,
                scheduleId = "s1",
                courseName = "大学物理",
                teacher = "王老师",
                now = 2_000L,
                isCurrentWeek = false,
                isCourseCancelled = false,
                isHoliday = false,
                chaoxingSupported = true,
            ),
        )
    }
}
