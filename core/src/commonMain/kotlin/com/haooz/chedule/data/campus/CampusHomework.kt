package com.haooz.chedule.data.campus

import com.haooz.chedule.data.storage.AppStorage
import com.haooz.chedule.data.util.jsonArrayOf
import com.haooz.chedule.data.util.jsonObjectOf
import com.haooz.chedule.data.util.optString
import com.haooz.chedule.data.util.parseJsonElement
import com.haooz.chedule.data.util.toJsonElement
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 同一门课一周多次排课，共用作业。课表和教师不同则分开保存。 */
data class HomeworkSubject(val scheduleId: String, val name: String, val teacher: String) {
    val key: String get() = jsonArrayOf(scheduleId, name, teacher).toString()
}

data class CampusHomework(
    val title: String, val deadline: String, val status: String,
    val sourceId: String = "", val remote: Boolean = false, val localDone: Boolean = false,
) {
    val pending: Boolean get() = !localDone && status in pendingStates

    companion object {
        internal val pendingStates = setOf("未完成", "待完成", "未提交", "待提交", "已退回", "未交", "进行中", "未开始")
    }
}

/** 学习任务单独存放，既不参与教务记录汇总，也不写入考试日程。 */
object CampusHomeworkStore {
    const val NAMESPACE = "campus_homework"
    private val prefs get() = AppStorage.store(NAMESPACE)
    private val statuses = CampusHomework.pendingStates + setOf("已提交", "已完成", "已截止", "已过期", "已批阅", "待批阅", "已交", "已结束", "已批改")
    private val date = Regex("""\d{4}[-/.年]\d{1,2}[-/.月]\d{1,2}日?(?:\s+\d{1,2}:\d{2}(?::\d{2})?)?""")

    fun decode(raw: String?): List<CampusHomework> {
        if (raw.isNullOrBlank() || raw.length > 131072) return emptyList()
        return runCatching {
            // Android 的 evaluateJavascript 多一层 JSON 字符串，WKWebView 直接返回字符串。
            val parsed = parseJsonElement(raw)
            val rows = if (parsed is JsonPrimitive) parseJsonElement(parsed.content) else parsed
            (rows as JsonArray).take(200).mapNotNull { element ->
                val row = element as? JsonObject ?: return@mapNotNull null
                val title = row.optString("title").trim()
                val deadline = row.optString("deadline").takeIf { date.matches(it) }.orEmpty()
                val status = row.optString("status").takeIf { it in statuses }.orEmpty()
                if (title.length !in 1..120 || title.contains("://") ||
                    listOf("考试", "成绩", "得分", "分数", "测验", "试卷").any { it in title } ||
                    (deadline.isEmpty() && status.isEmpty())
                ) return@mapNotNull null
                val id = row.optString("sourceId").takeIf { it.length in 1..32 && it.all(Char::isDigit) }.orEmpty()
                CampusHomework(title, deadline, status, id, row.optString("remote") == "1", row.optString("done") == "1")
            }.distinctBy { it.sourceId.ifBlank { it.title + "|" + it.deadline } }
        }.getOrDefault(emptyList())
    }

    fun load(packId: String, subject: HomeworkSubject): List<CampusHomework> =
        decode(prefs.getString("$packId:${subject.key}", ""))

    /** null 表示还未选择，只在首次保存带截止时间的待交作业时请求通知权限。 */
    fun reminderChoice(packId: String): Boolean? =
        if (prefs.contains("$packId:reminders")) prefs.getBoolean("$packId:reminders", false) else null

    fun setReminders(packId: String, enabled: Boolean) {
        prefs.edit { putBoolean("$packId:reminders", enabled) }
    }

    fun activeReminders(now: Long, schedule: String? = null): List<HomeworkReminder> = buildList {
        val snapshot = prefs.all()
        for ((key, value) in snapshot) {
            if (value !is String || snapshot[key.substringBefore(':') + ":reminders"] != true) continue
            val course = runCatching {
                val parts = parseJsonElement(key.substringAfter(':')) as JsonArray
                if (schedule != null && (parts[0] as JsonPrimitive).content != schedule) return@runCatching null
                (parts[1] as JsonPrimitive).content
            }.getOrNull() ?: continue
            for (task in decode(value)) {
                val reminder = HomeworkReminder.from(key, course, task) ?: continue
                if (reminder.deadlineAt > now) add(reminder)
            }
        }
    }

    fun merge(previous: List<CampusHomework>, fresh: List<CampusHomework>): List<CampusHomework> =
        (fresh + previous.filter { old -> fresh.none { StudyDesk.same(old, it) } })
            .distinctBy { it.sourceId.ifBlank { it.title + "|" + it.deadline } }.take(200)

    fun save(packId: String, subject: HomeworkSubject, tasks: List<CampusHomework>) {
        val key = "$packId:${subject.key}"
        val rows = tasks.map {
            jsonObjectOf("title" to it.title, "deadline" to it.deadline, "status" to it.status,
                "sourceId" to it.sourceId, "remote" to if (it.remote) "1" else "0", "done" to if (it.localDone) "1" else "0")
        }
        prefs.edit {
            if (rows.isEmpty()) remove(key) else putString(key, toJsonElement(rows).toString())
        }
    }

    fun clear(packId: String) {
        val keys = prefs.all().keys.filter { it.startsWith("$packId:") }
        prefs.edit { keys.forEach { remove(it) } }
    }
}
