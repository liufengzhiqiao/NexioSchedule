package com.haooz.chedule.reminder

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.haooz.chedule.R
import com.haooz.chedule.data.campus.CampusHomeworkStore
import com.haooz.chedule.data.campus.HomeworkReminder
import com.haooz.chedule.data.campus.HomeworkReminderPlan
import com.haooz.chedule.data.campus.StudyItem
import com.haooz.chedule.data.storage.AppStorage
import com.haooz.chedule.data.util.ignoreFailure
import com.haooz.chedule.i18n.AndroidNotifStr
import com.haooz.chedule.ui.activities.MainActivity
import java.util.concurrent.Executors

/** 闹钟不携带网页地址、会话或任务数据。 */
object HomeworkReminders {
    const val OPEN = "com.haooz.chedule.OPEN_HOMEWORK"
    private const val CHANNEL = "campus_homework_due"
    private const val DELIVERED = "notified"
    private val worker = Executors.newSingleThreadExecutor()

    fun allowed(context: Context): Boolean {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.areNotificationsEnabled() &&
            manager.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun install(context: Context) {
        val app = context.applicationContext
        AppStorage.store(CampusHomeworkStore.NAMESPACE).registerListener { refresh(app) }
    }

    fun refresh(context: Context, finished: () -> Unit = {}) {
        val app = context.applicationContext
        worker.execute {
            try {
                ignoreFailure { reconcile(app) }
            } finally {
                finished()
            }
        }
    }

    private fun reconcile(app: Context) {
        val manager = app.getSystemService(NotificationManager::class.java) ?: return
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val state = AppStorage.store("campus_homework_notifications")
        val previous = state.getStringSet(DELIVERED, emptySet())
        val now = System.currentTimeMillis()
        val schedule = com.haooz.chedule.data.repo.CourseRepository.getInstance().getCurrentScheduleId()
        val plan = HomeworkReminderPlan(CampusHomeworkStore.activeReminders(now, schedule), previous, now)
        val canNotify = allowed(app)
        val intent = Intent(app, HomeworkReminderReceiver::class.java)
        val next = plan.next
        if (canNotify && next != null) {
            val alarm = PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_IMMUTABLE)
            // 同一 PendingIntent 替换原闹钟，不额外申请精确闹钟权限。
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm)
        } else {
            PendingIntent.getBroadcast(app, 0, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { alarms.cancel(it) }
        }
        for (key in previous - plan.retained) manager.cancel(CHANNEL, key.hashCode())
        val delivered = plan.retained.toMutableSet()
        if (canNotify && plan.due.isNotEmpty()) {
            manager.createNotificationChannel(NotificationChannel(
                CHANNEL, AndroidNotifStr.homeworkChannel(), NotificationManager.IMPORTANCE_DEFAULT,
            ))
            for (reminder in plan.due) {
                if (post(app, manager, reminder, now)) delivered.add(reminder.key)
            }
        }
        if (delivered != previous) state.edit { putStringSet(DELIVERED, delivered) }
    }

    fun open(app: Context): PendingIntent = PendingIntent.getActivity(
            app, 0, Intent(app, MainActivity::class.java).apply {
                action = OPEN
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }, PendingIntent.FLAG_IMMUTABLE,
        )

    @SuppressLint("MissingPermission")
    fun notifyUpdate(app: Context, items: List<StudyItem>): Boolean {
        if (!allowed(app)) return false
        val manager = app.getSystemService(NotificationManager::class.java) ?: return false
        manager.createNotificationChannel(NotificationChannel(
            CHANNEL, AndroidNotifStr.homeworkChannel(), NotificationManager.IMPORTANCE_DEFAULT,
        ))
        val title = if (items.isEmpty()) AndroidNotifStr.homeworkLogin() else AndroidNotifStr.homeworkAdded(items.size)
        val body = if (items.isEmpty()) AndroidNotifStr.homeworkLoginHint() else
            items.take(5).joinToString("\n") { it.subject.name + " · " + it.task.title }
        val notification = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_calendar)
            .setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true)
            .setContentIntent(open(app)).setTimeoutAfter(24 * 60 * 60_000L).build()
        return try { manager.notify("study_updates", if (items.isEmpty()) 1 else 2, notification); true }
        catch (_: SecurityException) { false }
    }

    @SuppressLint("MissingPermission")
    private fun post(app: Context, manager: NotificationManager, reminder: HomeworkReminder, now: Long): Boolean {
        if (!allowed(app)) return false
        val body = AndroidNotifStr.homeworkDue(reminder.task.title, reminder.task.deadline)
        val notification = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification_calendar)
            .setContentTitle(AndroidNotifStr.homeworkTitle(reminder.course))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(reminder.deadlineAt - now)
            .setContentIntent(open(app))
            .setAutoCancel(true)
            .build()
        return try {
            manager.notify(CHANNEL, reminder.key.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}

class HomeworkReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val result = goAsync()
        HomeworkReminders.refresh(context) { result.finish() }
    }
}
