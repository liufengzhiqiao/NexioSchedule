package com.haooz.chedule.data.campus

import com.haooz.chedule.data.util.jsonArrayOf
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant

/** 学习通显示的是校方当地时间。只有日期时在当天上午提醒，不把午夜当成截止时间。 */
data class HomeworkReminder(
    val key: String,
    val course: String,
    val task: CampusHomework,
    val remindAt: Long,
    val deadlineAt: Long,
) {
    companion object {
        private val zone by lazy { TimeZone.of("Asia/Shanghai") }
        private val timestamp = Regex("""(\d{4})[-/.年](\d{1,2})[-/.月](\d{1,2})日?(?:\s+(\d{1,2}):(\d{2})(?::(\d{2}))?)?""")

        fun from(subjectKey: String, course: String, task: CampusHomework): HomeworkReminder? {
            if (!task.pending) return null
            val parts = timestamp.matchEntire(task.deadline)?.groupValues ?: return null
            return runCatching {
                val dateOnly = parts[4].isEmpty()
                fun at(hour: Int, minute: Int, second: Int) = LocalDateTime(
                    parts[1].toInt(), parts[2].toInt(), parts[3].toInt(), hour, minute, second,
                ).toInstant(zone).toEpochMilliseconds()
                val due = if (dateOnly) at(23, 59, 59) else at(
                    parts[4].toInt(), parts[5].toInt(), parts[6].toIntOrNull() ?: 0,
                )
                val alert = if (dateOnly) at(9, 0, 0) else due - 2 * 60 * 60 * 1000L
                HomeworkReminder(jsonArrayOf(subjectKey, task.sourceId.ifBlank { task.title }, due).toString(), course, task, alert, due)
            }.getOrNull()
        }
    }
}

/** 每轮重新核对当前任务，系统只需持有最近一次闹钟。 */
class HomeworkReminderPlan(active: List<HomeworkReminder>, delivered: Set<String>, now: Long) {
    private val pending = active.filter { it.deadlineAt > now }.distinctBy { it.key }
    // 只取最近到达的阶段，首次导入或关机恢复时不补发一串过时的提醒。
    private val stages = pending.map { item ->
        if (':' !in item.task.deadline) listOf(item) else listOf(1440, 360, 120, 30).map { minutes ->
            if (minutes == 120) item else item.copy(
                key = item.key + "#" + minutes, remindAt = item.deadlineAt - minutes * 60_000L,
            )
        }
    }
    private val current = stages.mapNotNull { steps -> steps.lastOrNull { it.remindAt <= now } }
    val retained = delivered.intersect(current.map { it.key }.toSet())
    val due = current.filterNot { it.key in retained }.sortedBy { it.deadlineAt }
    val next = stages.flatten().filter { it.remindAt > now }.minOfOrNull { it.remindAt }
}
