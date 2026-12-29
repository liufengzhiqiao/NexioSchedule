package com.haooz.chedule.data.campus

import com.haooz.chedule.data.storage.AppStorage
import com.haooz.chedule.data.util.jsonArrayOf
import com.haooz.chedule.data.util.parseJsonElement
import com.haooz.chedule.data.util.toJsonElement
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

data class StudyCourse(val name: String, val teacher: String, val semester: String = "")
data class StudyItem(val subject: HomeworkSubject, val task: CampusHomework) {
    val due: Long? = HomeworkReminder.from(subject.key, subject.name, task)?.deadlineAt
    val key get() = jsonArrayOf(subject.key, task.sourceId.ifEmpty { task.title + "|" + task.deadline }).toString()
    fun expired(now: Long) = when (task.status) {
        "已截止", "已过期", "已结束" -> true
        else -> task.pending && due != null && due <= now
    }
}

data class StudySnapshot(
    val school: String = "",
    val schedule: String = "",
    val subjects: List<HomeworkSubject> = emptyList(),
    val items: List<StudyItem> = emptyList(),
    val updatedAt: Long = 0,
    val remoteSubjects: List<HomeworkSubject> = emptyList(),
) {
    // 快照更新时只建一次索引。截止时间仍由调用方提供的当前时间判断。
    private val pendingByCourse = items.filter { it.task.pending }.groupBy { it.subject }

    fun pending(now: Long) = items.filter { it.task.pending && !it.expired(now) }
    fun pendingCount(scheduleId: String, name: String, teacher: String, now: Long): Int {
        if (scheduleId.isNotBlank() && scheduleId != schedule) return 0
        val subject = HomeworkSubject(schedule, name.trim(), teacher.trim())
        return pendingByCourse[subject].orEmpty().count { !it.expired(now) }
    }
}

enum class StudyPhase { IDLE, COURSES, WORK, DONE, PARTIAL, LOGIN, UNREADABLE, OFFLINE }
data class StudyProgress(
    val phase: StudyPhase = StudyPhase.IDLE, val count: Int = 0, val total: Int = 0,
    val matched: Int = 0, val course: String = "",
) {
    val busy get() = phase == StudyPhase.COURSES || phase == StudyPhase.WORK
}
data class StudyRoute(val subject: HomeworkSubject? = null)

object StudyDesk {
    val progress = MutableStateFlow(StudyProgress())
    val route = MutableStateFlow<StudyRoute?>(null)
    var sync: ((Boolean) -> Unit)? = null
    // 仅保留当前进程已看到的课程目录路径，不含登录、票据及查询参数。
    var courseDirectory: String? = null
        private set

    fun rememberDirectory(url: String?) {
        courseDirectory = url?.takeIf {
            Regex("""https://(?:[a-z0-9-]+\.)*chaoxing\.com/(?:base|visit/courses(?:/study)?|courseList|course/list)/?""",
                RegexOption.IGNORE_CASE).matches(it)
        }
    }
    var destination: ((HomeworkSubject, CampusHomework?) -> String?)? = null
    private val state = MutableStateFlow(StudySnapshot())
    val snapshot = state.asStateFlow()
    private val prefs get() = AppStorage.store("study_sync")
    private val layout = Regex("""[\s·•_\-（）()【】\[\]]""")
    private fun normalized(text: String) = text.lowercase().replace(layout, "")
    private fun teachers(text: String) = text.removeSuffix("等").split("、", ",", "，", "/", " ")
        .map(::normalized).filter { it.length > 1 }.toSet()

    /** 按课程全名匹配。同名课程按教师消歧，仍有多项或教师不同时保留为独立课程。 */
    fun match(remote: StudyCourse, local: List<HomeworkSubject>): HomeworkSubject? {
        val names = local.distinct().filter { normalized(it.name) == normalized(remote.name) }
        val teacher = teachers(remote.teacher)
        val exact = names.filter { teachers(it.teacher).intersect(teacher).isNotEmpty() }
        if (exact.isNotEmpty()) return exact.singleOrNull()
        return names.singleOrNull()?.takeIf { teacher.isEmpty() || teachers(it.teacher).isEmpty() }
    }

    /** 明确标注其他学期的课不纳入本学期。未标学期时保留学习通「我学的课」里的待匹配课程。 */
    fun current(term: String, start: String): Boolean {
        val parts = Regex("""(\d{4})\D+(\d{1,2})""").find(start)?.groupValues ?: return true
        val year = parts[1].toInt()
        val month = parts[2].toInt()
        val first = month >= 8 || month == 1
        val startYear = if (month >= 8) year else year - 1
        val academic = Regex("""(20\d\d)\s*[-—至/]\s*20\d\d(?:学年)?[\s第/\-]*(一|二|1|2|秋|春)?""").find(term)
        if (academic != null) {
            if (academic.groupValues[1].toInt() != startYear) return false
            val half = academic.groupValues[2]
            return half.isEmpty() || (half in listOf("一", "1", "秋")) == first
        }
        val season = Regex("""(20\d\d)年?\s*(春|秋)""").find(term)?.groupValues ?: return true
        return season[1].toInt() == (if (first) startYear else startYear + 1) && (season[2] == "秋") == first
    }

    private fun prefix(pack: String, schedule: String) = "$pack:$schedule:"
    fun enabled(pack: String, schedule: String) = prefs.getBoolean(prefix(pack, schedule) + "auto", false)
    fun enable(pack: String, schedule: String, value: Boolean) {
        prefs.edit { putBoolean(prefix(pack, schedule) + "auto", value) }
    }
    fun remoteSubjects(pack: String, schedule: String): List<HomeworkSubject> = runCatching {
        val raw = prefs.getString(prefix(pack, schedule) + "courses", "[]")
        (parseJsonElement(raw) as JsonArray).map { row ->
            val tuple = row as JsonArray
            HomeworkSubject(schedule, (tuple[0] as JsonPrimitive).content, (tuple[1] as JsonPrimitive).content)
        }
    }.getOrDefault(emptyList())

    fun updateCourses(pack: String, schedule: String, courses: List<HomeworkSubject>, syncedAt: Long) {
        val rows = courses.distinct().map { listOf(it.name, it.teacher) }
        prefs.edit {
            putString(prefix(pack, schedule) + "courses", toJsonElement(rows).toString())
            if (syncedAt > 0) putLong(prefix(pack, schedule) + "updated", syncedAt)
        }
    }

    fun read(pack: String, schedule: String, local: List<HomeworkSubject>): StudySnapshot {
        val remote = remoteSubjects(pack, schedule)
        val subjects = (local + remote).distinct().sortedBy { it.name }
        val items = subjects.flatMap { sub -> CampusHomeworkStore.load(pack, sub).map { StudyItem(sub, it) } }
            .sortedBy { it.due ?: Long.MAX_VALUE }
        return StudySnapshot(pack, schedule, subjects, items, prefs.getLong(prefix(pack, schedule) + "updated", 0L), remote)
    }

    fun publish(value: StudySnapshot) { state.value = value }

    fun newlyPending(old: StudySnapshot, current: StudySnapshot, now: Long): List<StudyItem> {
        if (old.updatedAt == 0L || old.school != current.school || old.schedule != current.schedule) return emptyList()
        return current.pending(now).filter { row ->
            row.task.remote && old.items.none { before ->
                row.subject == before.subject && same(before.task, row.task) && before.task.pending
            }
        }
    }

    /** 仅用完整、可信的列表替换同步数据。手动添加的其他作业和翻页未读的记录保留。 */
    fun reconcile(old: List<CampusHomework>, fresh: List<CampusHomework>, complete: Boolean): List<CampusHomework> {
        val merged = fresh.distinctBy { it.sourceId.ifEmpty { it.title + "|" + it.deadline } }.map { task ->
            val previous = old.firstOrNull { same(it, task) }
            val status = if (task.status.isBlank()) previous?.status.orEmpty() else task.status
            task.copy(status = status, deadline = task.deadline.ifBlank { previous?.deadline.orEmpty() },
                remote = true, localDone = previous?.localDone == true && status != "已退回" && task.pending)
        }
        return (merged + old.filter { row -> (!complete || !row.remote) && merged.none { same(row, it) } }).take(200)
    }

    fun same(a: CampusHomework, b: CampusHomework): Boolean {
        if (a.sourceId.isNotBlank() && b.sourceId.isNotBlank()) return a.sourceId == b.sourceId
        return a.title == b.title && (a.deadline == b.deadline || a.deadline.isBlank() || b.deadline.isBlank())
    }

    fun clear(pack: String) {
        val keys = prefs.all().keys.filter { it.startsWith("$pack:") }
        prefs.edit { keys.forEach { remove(it) } }
        if (state.value.school == pack) {
            courseDirectory = null
            sync?.invoke(false)
            progress.value = StudyProgress()
            route.value = null
            publish(StudySnapshot())
        }
    }
}
