package com.haooz.chedule.widget

import android.content.Context
import android.widget.RemoteViews
import com.haooz.chedule.R
import com.haooz.chedule.i18n.AndroidNotifStr
import com.haooz.chedule.reminder.HomeworkReminders
import com.haooz.chedule.study.StudySync

internal fun pendingStudyText(): String {
    val rows = StudySync.widgetSnapshot().pending(System.currentTimeMillis())
    val next = rows.firstOrNull() ?: return ""
    return AndroidNotifStr.homeworkWidget(rows.size, next.subject.name)
}

internal fun RemoteViews.studyLink(context: Context, study: String, id: Int, text: String) {
    setTextViewText(id, if (study.isBlank()) text else "$study · $text")
    setOnClickPendingIntent(id, if (study.isNotBlank()) HomeworkReminders.open(context)
        else WidgetClickHelper.launchAndRefreshPending(context))
}
