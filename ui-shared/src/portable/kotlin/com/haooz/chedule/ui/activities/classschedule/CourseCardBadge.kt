package com.haooz.chedule.ui.activities.classschedule

import com.haooz.chedule.data.campus.StudySnapshot
import com.haooz.chedule.i18n.SchedStr
import com.haooz.chedule.ui.utils.supportsChaoxingHomework

internal data class CourseCardBadge(
    val text: String,
    val usesWorkSwapStyle: Boolean,
)

/** 课程卡右上角的状态角标；假期的优先级高于调休。 */
internal fun resolveCourseCardBadge(
    isHoliday: Boolean,
    isCourseCancelled: Boolean,
    isWorkSwap: Boolean,
    isCurrentWeek: Boolean,
): CourseCardBadge? = when {
    isHoliday -> CourseCardBadge(SchedStr.badgeHoliday(), isWorkSwap && isCurrentWeek)
    isCourseCancelled -> CourseCardBadge(SchedStr.badgeHoliday(), usesWorkSwapStyle = false)
    isWorkSwap -> CourseCardBadge(SchedStr.badgeAdjusted(), isCurrentWeek)
    else -> null
}

/** 课程卡底部待办作业角标计数；不支持学习通作业的平台（iOS）恒返回 0。 */
internal fun resolveCourseCardHomeworkBadgeCount(
    snapshot: StudySnapshot,
    scheduleId: String,
    courseName: String,
    teacher: String,
    now: Long,
    isCurrentWeek: Boolean,
    isCourseCancelled: Boolean,
    isHoliday: Boolean,
    chaoxingSupported: Boolean = supportsChaoxingHomework,
): Int {
    if (!chaoxingSupported || !isCurrentWeek || isCourseCancelled || isHoliday) return 0
    if (snapshot.items.isEmpty()) return 0
    return snapshot.pendingCount(scheduleId, courseName, teacher, now)
}
