package com.haooz.chedule.data.campus

import com.haooz.chedule.data.storage.AppStorage
import com.haooz.chedule.data.storage.InMemoryKeyValueStore
import com.haooz.chedule.data.util.toJsonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class CampusHomeworkTest {
    private fun millis(value: String) = Instant.parse(value).toEpochMilliseconds()

    @Test
    fun timetableBadgesDoNotRescanEveryTaskForEveryCard() {
        val courses = (1..24).map { HomeworkSubject("fall", "课程$it", "教师$it") }
        val rows = courses.flatMap { subject ->
            (1..20).map { n -> StudyItem(subject, CampusHomework("作业$n", "", if (n % 2 == 0) "未交" else "已提交")) }
        }
        var visits = 0
        val observed = object : AbstractList<StudyItem>() {
            override val size get() = rows.size
            override fun get(index: Int): StudyItem { visits++; return rows[index] }
        }
        val data = StudySnapshot("nuc", "fall", courses, observed, 1L)
        for (course in courses) assertEquals(10, data.pendingCount("fall", course.name, course.teacher, 2L))
        assertTrue(visits <= rows.size, "24 badges scanned $visits entries for " + rows.size + " tasks")
    }

    @Test
    fun badgeIndexHonorsDeadlineTeacherAndSnapshotReplacement() {
        val a = HomeworkSubject("s", "实验", "甲")
        val b = a.copy(teacher = "乙")
        val task = CampusHomework("报告", "2026-12-24 12:00", "未提交")
        val end = millis("2026-12-24T04:00:00Z")
        val data = StudySnapshot("nuc", "s", listOf(a,b), listOf(StudyItem(a, task),
            StudyItem(a, task.copy(localDone = true)), StudyItem(b, task.copy(deadline = ""))))
        assertEquals(1, data.pendingCount("s", " 实验 ", " 甲", end - 1))
        assertEquals(0, data.pendingCount("s", "实验", "甲", end))
        assertEquals(1, data.pendingCount("", "实验", "乙", end))
        assertEquals(0, data.pendingCount("other", "实验", "乙", end))
        assertEquals(0, data.copy(items = emptyList()).pendingCount("s", "实验", "乙", end))
    }

    @Test
    fun multiStageDeadlinesReplaceStaleAlertsAndSkipMissedStages() {
        val task = CampusHomework("阅读", "2026-12-26 16:00", "待提交")
        val reminder = assertNotNull(HomeworkReminder.from("s", "写作", task))
        var delivered = emptySet<String>()
        val minutes = listOf(1440L, 360L, 120L, 30L)
        for ((index, offset) in minutes.withIndex()) {
            val time = reminder.deadlineAt - offset * 60_000
            val plan = HomeworkReminderPlan(listOf(reminder), delivered, time)
            val stage = plan.due.single()
            assertEquals(time, stage.remindAt)
            assertEquals(minutes.getOrNull(index + 1)?.let { reminder.deadlineAt - it * 60_000 }, plan.next)
            delivered = plan.retained + stage.key
            assertTrue(HomeworkReminderPlan(listOf(reminder), delivered, time + 1).due.isEmpty())
        }
        assertEquals(1, HomeworkReminderPlan(listOf(reminder), emptySet(), reminder.deadlineAt - 1000).due.size)
        assertTrue(HomeworkReminderPlan(listOf(reminder), delivered, reminder.deadlineAt).retained.isEmpty())
        val date = assertNotNull(HomeworkReminder.from("s", "写作", task.copy(deadline = "2026-12-26")))
        assertNull(HomeworkReminderPlan(listOf(date), emptySet(), date.remindAt).next)
    }

    @Test
    fun rememberOnlyAChaoxingDirectoryWithoutSessionParameters() {
        val url = "https://mooc1-1.chaoxing.com/visit/courses"
        StudyDesk.rememberDirectory(url)
        assertEquals(url, StudyDesk.courseDirectory)
        for (other in listOf("$url?session=example", "https://chaoxing.com.invalid/base",
            "https://i.chaoxing.com/exam", "http://i.chaoxing.com/base", "https://evil@i.chaoxing.com/base")) {
            StudyDesk.rememberDirectory(other)
            assertNull(StudyDesk.courseDirectory)
        }
    }

    @Test
    fun termAndTeacherMatchingDoesNotGuessAmbiguousCourses() {
        val first = HomeworkSubject("fall", "材料物理（一）", "教师甲")
        val second = first.copy(teacher = "教师乙")
        val local = listOf(first, second, first)
        assertEquals(first, StudyDesk.match(StudyCourse(" 材料 物理(一)", "教师甲等"), local))
        assertNull(StudyDesk.match(StudyCourse("材料物理一", ""), local))
        assertNull(StudyDesk.match(StudyCourse("材料物理一", "教师丙"), listOf(first)))
        assertNull(StudyDesk.match(StudyCourse("材料物理", "教师甲"), local))
        assertTrue(StudyDesk.current("2026-2027学年第一学期", "2026/09/01"))
        assertTrue(StudyDesk.current("2027春", "2027/02/20"))
        assertTrue(StudyDesk.current("", "2026/09/01"))
        assertTrue(!StudyDesk.current("2026-2027-2", "2026/09/01"))
        assertTrue(!StudyDesk.current("2025秋", "2026/09/01"))
    }

    @Test
    fun partialPagesPreserveMissingTasksAndSubmittedTasksStopCounting() {
        val subject = HomeworkSubject("fall", "材料物理", "教师甲")
        val old = CampusHomework("实验", "2026-12-30 10:00", "未交", "12", remote = true)
        val other = old.copy(sourceId = "14")
        val manual = CampusHomework("笔记", "", "未交")
        val submitted = old.copy(status = "已提交", deadline = "2026-12-31 11:00")
        val partial = StudyDesk.reconcile(listOf(old, other, manual), listOf(submitted), false)
        assertEquals(listOf(submitted, other, manual), partial)
        val full = StudyDesk.reconcile(partial, listOf(submitted), true)
        assertEquals(listOf(submitted, manual), full)
        val snapshot = StudySnapshot("nuc", "fall", listOf(subject), full.map { StudyItem(subject, it) }, 10)
        assertEquals(1, snapshot.pendingCount("fall", "材料物理", "教师甲", 1L))
        assertEquals(0, snapshot.pendingCount("spring", "材料物理", "教师甲", 1L))
        assertTrue(StudyDesk.reconcile(listOf(old.copy(localDone = true)), listOf(old), true).single().localDone)
        assertTrue(StudyDesk.reconcile(listOf(old.copy(localDone = true)),
            listOf(old.copy(status = "已退回")), true).single().pending)
    }

    @Test
    fun newNotificationsExcludeInitialImportOldItemsCompletionsAndExpiredWork() {
        val subject = HomeworkSubject("fall", "材料物理", "教师甲")
        val task = CampusHomework("报告", "2026-12-30", "未交", "123", remote = true)
        val now = millis("2026-12-23T03:00:00Z")
        fun snapshot(vararg rows: CampusHomework) =
            StudySnapshot("nuc", "fall", listOf(subject), rows.map { StudyItem(subject, it) }, now)
        val fresh = task.copy(title = "新作业", sourceId = "124")
        val all = snapshot(task, fresh, task.copy(status = "已完成", sourceId = "125"),
            task.copy(deadline = "2025-12-30", sourceId = "126"))
        assertTrue(StudyDesk.newlyPending(snapshot().copy(updatedAt = 0), all, now).isEmpty())
        assertEquals(listOf(fresh), StudyDesk.newlyPending(snapshot(task), all, now).map { it.task })
        assertTrue(StudyDesk.newlyPending(all, all, now).isEmpty())
    }

    @Test
    fun syncSurvivesRestartWithoutPersistingTaskUrls() {
        val stores = mutableMapOf<String, InMemoryKeyValueStore>()
        AppStorage.init { stores.getOrPut(it) { InMemoryKeyValueStore() } }
        val subject = HomeworkSubject("fall", "实验", "教师甲")
        val decoded = CampusHomeworkStore.decode("""[{"title":"报告","status":"未交","sourceId":"123","link":"https://example.org/test"}]""")
        StudyDesk.enable("nuc", "fall", true)
        StudyDesk.updateCourses("nuc", "fall", listOf(subject), 10L)
        CampusHomeworkStore.save("nuc", subject, decoded.map { it.copy(remote = true, localDone = true) })
        assertTrue(stores.values.none { it.all().toString().contains("https://") })
        assertTrue(StudyDesk.enabled("nuc", "fall"))
        assertTrue(!StudyDesk.enabled("nuc", "spring"))
        val restored = StudyDesk.read("nuc", "fall", emptyList())
        assertEquals(10L, restored.updatedAt)
        assertEquals(listOf(subject), restored.remoteSubjects)
        assertEquals(subject, restored.subjects.single())
        assertTrue(restored.items.single().task.localDone && restored.items.single().task.remote)
        assertTrue(restored.pending(0).isEmpty())
        StudyDesk.clear("nuc")
        assertTrue(!StudyDesk.enabled("nuc", "fall"))
    }

    @Test
    fun reminderTimesUseCampusTimeAndIgnoreInvalidOrSubmittedTasks() {
        fun alarm(deadline: String, status: String = "未交") =
            HomeworkReminder.from("key", "实验", CampusHomework("报告", deadline, status))
        val timed = assertNotNull(alarm("2026年12月25日 15:30:00"))
        assertEquals(millis("2026-12-25T05:30:00Z"), timed.remindAt)
        assertEquals(millis("2026-12-25T07:30:00Z"), timed.deadlineAt)
        assertEquals(millis("2026-12-25T01:00:00Z"), assertNotNull(alarm("2026/12/25")).remindAt)
        for (bad in listOf("", "2026/2/30", "2026-12-20 25:10")) assertNull(alarm(bad))
        for (status in listOf("", "已交", "已提交", "已完成", "已批阅", "待批阅", "已截止", "已结束")) {
            assertNull(alarm("2026-12-25", status))
        }
    }

    @Test
    fun remindersRecheckCurrentTasksAcrossRebootsAndSettingsChanges() {
        val store = InMemoryKeyValueStore()
        AppStorage.init { store }
        val course = HomeworkSubject("fall", "实验", "教师一")
        val first = CampusHomework("实验报告", "2026-12-25 15:30", "未提交")
        val later = first.copy(title = "第三章", deadline = "2026-12-26 15:30")
        val now = millis("2026-12-25T06:00:00Z")
        fun plan(delivered: Set<String> = emptySet()) =
            HomeworkReminderPlan(CampusHomeworkStore.activeReminders(now), delivered, now)
        CampusHomeworkStore.save("nuc", course, listOf(first, later, first.copy(title = "旧", deadline = "2025-12-25")))
        assertNull(CampusHomeworkStore.reminderChoice("nuc"))
        assertTrue(plan().due.isEmpty())
        CampusHomeworkStore.setReminders("nuc", true)
        assertTrue(CampusHomeworkStore.activeReminders(now, "spring").isEmpty())
        assertEquals(2, CampusHomeworkStore.activeReminders(now, "fall").size)
        val reminder = plan().due.single()
        assertEquals("实验", reminder.course)
        assertEquals(first, reminder.task)
        assertEquals(millis("2026-12-25T07:00:00Z"), plan().next)
        assertTrue(plan(setOf(reminder.key)).due.isEmpty())
        CampusHomeworkStore.save("nuc", course, listOf(first.copy(status = "已提交"), later))
        assertTrue(plan(setOf(reminder.key)).retained.isEmpty())
        assertTrue(plan().due.isEmpty())
        CampusHomeworkStore.setReminders("nuc", false)
        assertNull(plan().next)
        CampusHomeworkStore.setReminders("nuc", true)
        CampusHomeworkStore.save("nuc", course, emptyList())
        assertNull(plan().next)
        CampusHomeworkStore.clear("nuc")
        assertTrue(store.all().isEmpty())
    }

    @Test
    fun readOnlyAssignmentFieldsAndHandleBothWebHosts() {
        val data = """[{"title":"复习题","deadline":"2026-12-30 23:00","status":"未提交","score":"99"},
            {"title":"期末考试","status":"未提交"},{"title":"成绩通知","status":"已完成"},
            {"title":"无效","status":"80"},{"title":"https://example.com","status":"已提交"}]"""
        val expected = listOf(CampusHomework("复习题", "2026-12-30 23:00", "未提交"))
        assertEquals(expected, CampusHomeworkStore.decode(data))
        assertEquals(expected, CampusHomeworkStore.decode(toJsonElement(data).toString()))
        assertTrue(CampusHomeworkStore.decode("<html>登录</html>").isEmpty())
        assertTrue(CampusHomeworkStore.decode(null).isEmpty())
    }

    @Test
    fun mergeAndStorageAreIsolatedBySchoolTimetableAndTeacher() {
        val stores = mutableMapOf<String, InMemoryKeyValueStore>()
        AppStorage.init { stores.getOrPut(it) { InMemoryKeyValueStore() } }
        val first = CampusHomework("实验报告", "2026-12-25", "未提交")
        val second = first.copy(deadline = "2026-12-28")
        val done = first.copy(status = "已提交")
        val course = HomeworkSubject("fall", "实验", "教师一")
        val tasks = CampusHomeworkStore.merge(listOf(first, second), listOf(done))
        assertEquals(listOf(done, second), tasks)
        CampusHomeworkStore.save("nuc", course, tasks)
        assertEquals(tasks, CampusHomeworkStore.load("nuc", course))
        assertTrue(CampusHomeworkStore.load("other", course).isEmpty())
        assertTrue(CampusHomeworkStore.load("nuc", course.copy(scheduleId = "spring")).isEmpty())
        assertTrue(CampusHomeworkStore.load("nuc", course.copy(teacher = "教师二")).isEmpty())
        assertEquals(setOf("campus_homework"), stores.keys.toSet())
        CampusHomeworkStore.clear("nuc")
        assertTrue(CampusHomeworkStore.load("nuc", course).isEmpty())
    }
}
