package com.haooz.chedule.study

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.webkit.CookieManager
import com.haooz.chedule.data.campus.*
import com.haooz.chedule.data.repo.CourseRepository
import com.haooz.chedule.data.storage.AppStorage
import com.haooz.chedule.reminder.HomeworkReminders
import com.haooz.chedule.widget.WidgetUpdateCache
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object StudySync {
    private const val SCHOOL = "nuc"
    private const val JOB = 729410
    private const val PERIOD = 2 * 60 * 60 * 1000L
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val addresses = mutableMapOf<String, String>()
    private var active: Job? = null
    private var refresh: Job? = null
    private var resumeJob: Job? = null
    private val publishing = Mutex()
    private var lastAttempt = 0L
    private var lastSchedule = ""
    private val repo get() = CourseRepository.getInstance()
    private val current get() = repo.getCurrentScheduleId()
    private fun available() = CampusPackRepository.shared.run {
        (selectedPackId() ?: SCHOOL) == SCHOOL && installedPack(SCHOOL)?.chaoxingPortal != null
    }

    private fun local(id: String) = repo.getCoursesForSchedule(id)
        .filter { it.name.isNotBlank() }
        .map { HomeworkSubject(id, it.name.trim(), it.teacher.trim()) }.distinct()

    fun widgetSnapshot(): StudySnapshot {
        val id = current
        if (!available()) return StudySnapshot()
        return StudyDesk.snapshot.value.takeIf { it.school == SCHOOL && it.schedule == id }
            ?: StudyDesk.read(SCHOOL, id, local(id))
    }

    private suspend fun publish(app: Context, refreshWidgets: Boolean = false) = publishing.withLock {
        val id = current
        val previous = StudyDesk.snapshot.value
        val next = withContext(Dispatchers.IO) {
            if (available()) StudyDesk.read(SCHOOL, id, local(id)) else StudySnapshot()
        }
        // 避免把切换前的课表或手动标记完成之前的旧数据写回。
        if (id != current || previous !== StudyDesk.snapshot.value) return@withLock
        if (previous == next && !refreshWidgets) return@withLock
        StudyDesk.publish(next)
        if (next.items.isNotEmpty() || previous.items.isNotEmpty() || refreshWidgets) {
            withContext(Dispatchers.IO) { WidgetUpdateCache.updateInstalledWidgets(app) }
        }
    }

    fun install(app: Context) {
        StudyDesk.sync = { enabled ->
            scope.launch {
                if (!enabled) {
                    active?.cancel()
                    addresses.clear()
                    StudyDesk.progress.value = StudyProgress()
                    schedule(app, false)
                } else if (available() && StudyDesk.enabled(SCHOOL, current)) {
                    schedule(app, true)
                    start(app)
                }
            }
        }
        StudyDesk.destination = { subject, task ->
            if (subject.scheduleId != current) null else
                task?.let { addresses[StudyItem(subject, it).key] } ?: addresses[subject.key]
        }
        AppStorage.store(CampusHomeworkStore.NAMESPACE).registerListener {
            scope.launch {
                refresh?.cancel()
                refresh = scope.launch { delay(350); publish(app, refreshWidgets = true) }
            }
        }
        repo.addCourseChangedListener { _, _ -> resume(app) }
    }

    fun resume(app: Context) {
        scope.launch {
            resumeJob?.cancel()
            resumeJob = scope.launch { refreshSchedule(app) }
        }
    }

    private suspend fun refreshSchedule(app: Context) {
        val id = current
        if (id != lastSchedule) {
            active?.cancelAndJoin()
            addresses.clear()
            lastSchedule = id
            lastAttempt = 0
            HomeworkReminders.refresh(app)
            StudyDesk.progress.value = if (expired(id)) StudyProgress(StudyPhase.LOGIN) else StudyProgress()
        }
        publish(app)
        if (id != current) return
        val enabled = available() && StudyDesk.enabled(SCHOOL, id)
        schedule(app, enabled)
        val lastSync = maxOf(lastAttempt, StudyDesk.snapshot.value.updatedAt)
        if (enabled && !expired(id) && System.currentTimeMillis() - lastSync > 30 * 60_000L) {
            start(app)
        }
    }

    private fun schedule(app: Context, enabled: Boolean) {
        val scheduler = app.getSystemService(JobScheduler::class.java) ?: return
        if (!enabled) { scheduler.cancel(JOB); return }
        if (scheduler.getPendingJob(JOB) != null) return
        val info = JobInfo.Builder(JOB, ComponentName(app, StudySyncService::class.java))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setPeriodic(PERIOD).build()
        try { scheduler.schedule(info) } catch (_: IllegalStateException) {
            // 系统的作业配额已满时，前台刷新仍可用。
        }
    }

    private fun expired(id: String) = AppStorage.store("study_sync").getBoolean("$SCHOOL:$id:expired", false)

    internal fun start(app: Context, background: Boolean = false): Job {
        active?.takeIf { it.isActive }?.let { return it }
        return scope.launch {
            val id = current
            if (!available() || !StudyDesk.enabled(SCHOOL, id) || background && expired(id)) return@launch
            lastAttempt = System.currentTimeMillis()
            val prefs = AppStorage.store("study_sync")
            val loginFlag = "$SCHOOL:$id:expired"
            try {
                StudyDesk.progress.value = StudyProgress(StudyPhase.COURSES)
                val browser = StudyBrowser(app)
                try {
                    withTimeout(8 * 60_000L) { collect(app, browser, id) }
                    if (StudyDesk.progress.value.phase in listOf(StudyPhase.DONE, StudyPhase.PARTIAL)) {
                        prefs.edit { remove(loginFlag) }
                        app.getSystemService(android.app.NotificationManager::class.java)?.cancel("study_updates", 1)
                    }
                } finally {
                    browser.close()
                    withContext(Dispatchers.IO) { CookieManager.getInstance().flush() }
                }
            } catch (_: SignInRequired) {
                addresses.clear()
                StudyDesk.progress.value = StudyProgress(StudyPhase.LOGIN)
                if (!expired(id) && CampusHomeworkStore.reminderChoice(SCHOOL) == true) {
                    HomeworkReminders.notifyUpdate(app, emptyList())
                }
                prefs.edit { putBoolean(loginFlag, true) }
            } catch (_: TimeoutCancellationException) {
                StudyDesk.progress.value = StudyProgress(StudyPhase.OFFLINE)
            } catch (cancelled: CancellationException) {
                StudyDesk.progress.value = StudyProgress()
                throw cancelled
            } catch (_: StudyNetworkError) {
                StudyDesk.progress.value = StudyProgress(StudyPhase.OFFLINE)
            } catch (_: Exception) {
                StudyDesk.progress.value = StudyProgress(StudyPhase.UNREADABLE)
            }
        }.also { active = it }
    }

    private suspend fun collect(app: Context, browser: StudyBrowser, id: String) {
        val subjects = withContext(Dispatchers.IO) { local(id) }
        val before = withContext(Dispatchers.IO) { StudyDesk.read(SCHOOL, id, subjects) }
        val start = repo.getClassStartTime(id)
        val grid = browser.courses()
        val courses = grid.courses.filter { StudyDesk.current(it.course.semester, start) }
        if (courses.isEmpty()) { StudyDesk.progress.value = StudyProgress(StudyPhase.UNREADABLE); return }
        val grouped = withContext(Dispatchers.Default) {
            courses.groupBy { row -> StudyDesk.match(row.course, subjects)
                ?: HomeworkSubject(id, row.course.name, row.course.teacher) }
        }
        val matched = grouped.keys.count { it in subjects }
        val destinations = mutableMapOf<String, String>()
        val batches = mutableMapOf<HomeworkSubject, Pair<List<CampusHomework>, Boolean>>()
        var read = 0
        var complete = grid.complete
        var index = 0
        for ((subject, entries) in grouped) {
            val fresh = mutableListOf<CampusHomework>()
            var whole = true
            var reached = false
            for (entry in entries) {
                StudyDesk.progress.value = StudyProgress(StudyPhase.WORK, ++index, courses.size, matched, subject.name)
                entry.link.takeIf(String::isNotBlank)?.let { destinations[subject.key] = it }
                val list = try { browser.tasks(entry) } catch (_: StudyNetworkError) { null }
                if (list == null) { whole = false; continue }
                reached = true
                read++
                whole = whole && list.complete
                fresh.addAll(list.rows)
                list.listUrl?.let { destinations[subject.key] = it }
                for ((task, link) in list.links) destinations[StudyItem(subject, task).key] = link
            }
            if (reached) batches[subject] = fresh to whole
            complete = complete && whole
        }
        currentCoroutineContext().ensureActive()
        if (id != current || !StudyDesk.enabled(SCHOOL, id) || !available()) return
        // 网络或页面识别异常时保留未读课程，不把缺失信息推断成“已完成”。
        val previous = StudyDesk.remoteSubjects(SCHOOL, id)
        val remote = grouped.keys.toList() + if (!complete) previous else emptyList()
        val now = System.currentTimeMillis()
        for ((subject, batch) in batches) {
            val saved = CampusHomeworkStore.load(SCHOOL, subject)
            val next = StudyDesk.reconcile(saved, batch.first, batch.second)
            if (next != saved) CampusHomeworkStore.save(SCHOOL, subject, next)
        }
        if (complete) for (removed in previous - remote.toSet()) {
            val kept = CampusHomeworkStore.load(SCHOOL, removed).filterNot { it.remote }
            CampusHomeworkStore.save(SCHOOL, removed, kept)
        }
        StudyDesk.updateCourses(SCHOOL, id, remote, if (read > 0) now else 0L)
        addresses.clear()
        addresses.putAll(destinations)
        publish(app)
        if (id != current || !StudyDesk.enabled(SCHOOL, id)) return
        val added = StudyDesk.newlyPending(before, StudyDesk.snapshot.value, now)
        if (added.isNotEmpty() && CampusHomeworkStore.reminderChoice(SCHOOL) == true) {
            HomeworkReminders.notifyUpdate(app, added)
        }
        StudyDesk.progress.value = StudyProgress(
            if (complete) StudyPhase.DONE else StudyPhase.PARTIAL, read, courses.size, matched,
        )
    }
}

class StudySyncService : JobService() {
    private var job: Job? = null
    override fun onStartJob(params: JobParameters): Boolean {
        val running = StudySync.start(applicationContext, background = true)
        if (running.isCompleted) return false
        job = running
        running.invokeOnCompletion { if (job === running) { job = null; jobFinished(params, false) } }
        return true
    }
    override fun onStopJob(params: JobParameters): Boolean {
        val running = job
        job = null
        running?.cancel()
        return true
    }
}
