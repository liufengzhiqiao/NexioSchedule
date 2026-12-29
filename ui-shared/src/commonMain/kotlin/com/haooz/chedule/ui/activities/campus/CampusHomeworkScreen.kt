package com.haooz.chedule.ui.activities.campus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.haooz.chedule.data.campus.CampusHomework
import com.haooz.chedule.data.campus.CampusHomeworkStore
import com.haooz.chedule.data.campus.HomeworkSubject
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import com.haooz.chedule.data.campus.StudyDesk
import com.haooz.chedule.data.campus.StudyPhase
import com.haooz.chedule.data.campus.StudyProgress
import com.haooz.chedule.data.campus.StudyRoute
import com.haooz.chedule.data.campus.StudySnapshot
import com.haooz.chedule.data.campus.StudyItem
import com.haooz.chedule.data.util.localDateTimeAt
import com.haooz.chedule.ui.activities.classschedule.rememberAppMinuteClock
import com.haooz.nexioui.navigationback.NavigationBackHandlerFor
import com.haooz.chedule.data.platform.showToast
import com.haooz.chedule.data.repo.CourseRepository
import com.haooz.chedule.i18n.CampusStr
import com.haooz.chedule.i18n.CommonStr
import com.haooz.chedule.ui.activities.eduimport.WebViewScreen
import com.haooz.chedule.ui.components.DocumentPageScaffold
import com.haooz.chedule.ui.components.text.material.Text
import com.haooz.chedule.ui.utils.supportsChaoxingHomework
import com.haooz.chedule.ui.web.LocalWebHostFactory
import com.haooz.chedule.ui.web.WebHost
import com.haooz.chedule.ui.web.WebWindowMode
import com.haooz.chedule.viewmodel.CourseViewModel
import com.haooz.nexioui.button.FlatTextButton
import com.haooz.nexioui.card.Card
import com.haooz.nexioui.theme.NexioTheme
import com.haooz.softglass.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Clock

class HomeworkNotificationAccess(val allowed: Boolean, val request: ((Boolean) -> Unit) -> Unit)

val LocalHomeworkNotificationAccess = staticCompositionLocalOf<HomeworkNotificationAccess?> { null }

// 课表的所有可见卡片共用一份订阅，在角标内部读取 State，避免整页随同步重组。
internal val LocalStudySnapshot = staticCompositionLocalOf<State<StudySnapshot>?> { null }

@Composable
internal fun CampusHomeworkScreen(
    viewModel: CourseViewModel,
    school: SchoolSummary,
    onBack: () -> Unit,
    initial: HomeworkSubject? = null,
    chaoxingSupported: Boolean = supportsChaoxingHomework,
) {
    if (!chaoxingSupported) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    val portal = school.chaoxingPortal ?: return
    val pack = school.packId
    val notifications = LocalHomeworkNotificationAccess.current
    var reminderChoice by remember(pack) { mutableStateOf(CampusHomeworkStore.reminderChoice(pack)) }
    fun setReminders(enable: Boolean) {
        fun update(enabled: Boolean) {
            reminderChoice = enabled
            CampusHomeworkStore.setReminders(pack, enabled)
        }
        if (!enable) update(false) else notifications?.request { granted ->
            update(granted)
            if (!granted) showToast(CampusStr.homeworkDenied(), longDuration = true)
        }
    }

    val courses by viewModel.courses.collectAsState()
    val published by StudyDesk.snapshot.collectAsState()
    val progress by StudyDesk.progress.collectAsState()
    val schedule = CourseRepository.getInstance().getCurrentScheduleId()
    val local = remember(courses, schedule) {
        courses.filter { it.name.isNotBlank() && (it.scheduleId.isBlank() || it.scheduleId == schedule) }
            .map { HomeworkSubject(schedule, it.name.trim(), it.teacher.trim()) }.distinct()
    }
    // 已发布的数据可直接显示。冷启动或课表变动时异步补读，进度通知不触发磁盘读取。
    val ready = published.takeIf { it.school == pack && it.schedule == schedule }
    var fallback by remember(pack, schedule, local) {
        mutableStateOf(StudySnapshot(pack, schedule, local))
    }
    val needsRead = remember(ready, local) {
        ready == null || ready.subjects.toSet() != (local + ready.remoteSubjects).toSet()
    }
    LaunchedEffect(pack, schedule, local, needsRead) {
        if (needsRead) fallback = withContext(Dispatchers.Default) { StudyDesk.read(pack, schedule, local) }
    }
    val snapshot = if (needsRead) fallback else ready ?: fallback
    val now = studyNow()
    val remote = snapshot.remoteSubjects
    var auto by remember(pack, schedule) { mutableStateOf(StudyDesk.enabled(pack, schedule)) }
    var selected by remember(pack, schedule) { mutableStateOf(initial?.takeIf { it.scheduleId == schedule }) }
    val subject = selected
    var browsing by remember(pack, schedule) { mutableStateOf<StudyVisit?>(null) }
    var preview by remember(subject) { mutableStateOf(emptyList<CampusHomework>()) }
    var filter by remember(subject) { mutableStateOf(0) }
    val reviewing = preview.isNotEmpty()
    fun save(course: HomeworkSubject, next: List<CampusHomework>) {
        CampusHomeworkStore.save(pack, course, next)
        val updated = snapshot.items.filterNot { it.subject == course } + next.map { StudyItem(course, it) }
        StudyDesk.publish(snapshot.copy(items = updated.sortedBy { it.due ?: Long.MAX_VALUE }))
    }
    fun sync(enabled: Boolean) {
        auto = enabled
        StudyDesk.enable(pack, schedule, enabled)
        StudyDesk.sync?.invoke(enabled)
        if (enabled && reminderChoice == null && notifications != null) setReminders(true)
    }
    fun back() {
        when {
            browsing != null -> browsing = null
            reviewing -> preview = emptyList()
            subject != null && initial == null -> selected = null
            else -> onBack()
        }
    }
    NavigationBackHandlerFor(enabled = true, onBackCompleted = ::back, onBackCancelled = {})
    val visit = browsing
    if (visit != null) {
        val course = visit.course
        val url = remember(visit) {
            course?.let { StudyDesk.destination?.invoke(it, visit.task) }
                ?: if (visit.task?.remote == true) "https://i.chaoxing.com/base" else portal
        }
        HomeworkBrowser(url, course?.name ?: CampusStr.homework(), onClose = { browsing = null },
            connecting = course == null, target = visit.task, onSync = { browsing = null; sync(true) }) {
            selected = course
            browsing = null
            preview = it
        }
        return
    }

    val groups = remember(snapshot, subject, now) {
        val rows = if (subject == null) snapshot.items else snapshot.items.filter { it.subject == subject }
        val (expired, current) = rows.partition { it.expired(now) }
        val (pending, done) = current.partition { it.task.pending || it.task.status.isEmpty() }
        listOf(pending, done, expired)
    }
    val titles = listOf(CampusStr.studyPending(), CampusStr.studyDoneTab(), CampusStr.studyOverdue())
    DocumentPageScaffold(
        title = subject?.name ?: CampusStr.homework(),
        onBack = ::back,
        recordKey = listOf(snapshot, subject, preview, filter, progress, auto, reminderChoice, notifications?.allowed, now),
    ) { behavior, _ ->
        CampusList(behavior) {
            if (reviewing && subject != null) {
                item {
                    TaskHint(CampusStr.homeworkReview())
                    FlatTextButton(text = CampusStr.homeworkSave(), onClick = {
                        val saved = CampusHomeworkStore.load(pack, subject)
                        save(subject, CampusHomeworkStore.merge(saved, preview))
                        if (reminderChoice == null && notifications != null && preview.any { it.pending }) setReminders(true)
                        preview = emptyList()
                    })
                    FlatTextButton(text = CommonStr.cancel(), onClick = { preview = emptyList() })
                }
                items(preview) { task ->
                    Card(modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
                        TaskText(task.title, listOf(task.status, task.deadline))
                    }
                }
            } else {
                if (subject == null) {
                    item {
                        val login = progress.phase == StudyPhase.LOGIN
                        val stamp = snapshot.updatedAt.takeIf { it > 0 }?.let {
                            CampusStr.studyUpdated(localDateTimeAt(it).toString().replace('T', ' ').take(16))
                        }.orEmpty()
                        TaskCard(
                            when {
                                !auto -> CampusStr.studyConnect()
                                login -> CampusStr.studyVerify()
                                progress.busy -> progress.message()
                                else -> CampusStr.studyNow()
                            },
                            listOf(
                                if (auto) CampusStr.studyAuto() else CampusStr.studyStart(),
                                if (progress.busy) "" else progress.message(), stamp,
                            ),
                        ) {
                            if (!auto || login) browsing = StudyVisit() else if (!progress.busy) sync(true)
                        }
                        if (auto) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            FlatTextButton(text = CampusStr.homeworkOpen(), onClick = { browsing = StudyVisit() })
                            FlatTextButton(text = CampusStr.studyStop(), onClick = { sync(false) })
                        }
                    }
                    if (notifications != null) item {
                        val enabled = reminderChoice == true && notifications.allowed
                        TaskCard(if (enabled) CampusStr.homeworkRemindersOn() else CampusStr.homeworkRemindersOff(),
                            listOf(CampusStr.homeworkReminderHint())) { setReminders(!enabled) }
                    }
                } else {
                    item {
                        TaskCard(CampusStr.homeworkOpen(), listOf(subject.teacher, CampusStr.homeworkSteps())) {
                            browsing = StudyVisit(subject)
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        titles.forEachIndexed { index, title ->
                            val chosen = filter == index
                            val colors = NexioTheme.colorScheme
                            Text(title + " " + groups[index].size,
                                modifier = Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                                    .background(if (chosen) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant)
                                    .clickable { filter = index }.padding(vertical = 12.dp),
                                textAlign = TextAlign.Center, style = NexioTheme.textStyles.body2,
                                color = if (chosen) colors.primary else colors.onSurfaceVariantSummary)
                        }
                    }
                }
                if (groups[filter].isEmpty()) item { TaskHint(CampusStr.studyEmpty()) }
                items(groups[filter]) { row ->
                    val task = row.task
                    val details = listOf(
                        if (subject == null) row.subject.name else "",
                        if (task.localDone) CampusStr.studyLocal() else task.status.ifBlank { CampusStr.studyUnclear() },
                        if (task.deadline.isBlank()) "" else CampusStr.studyDue(task.deadline),
                    )
                    Card(onClick = { browsing = StudyVisit(row.subject, task) }, modifier = Modifier.fillMaxWidth(),
                        insideMargin = PaddingValues(16.dp)) {
                        TaskText(task.title, details)
                        if (subject != null) {
                            if (task.pending || task.localDone) {
                                FlatTextButton(text = if (task.localDone) CampusStr.studyUndo() else CampusStr.homeworkMarkDone(),
                                    onClick = {
                                        save(subject, CampusHomeworkStore.load(pack, subject).map {
                                            if (it == task) it.copy(localDone = !it.localDone) else it
                                        })
                                    })
                            }
                            FlatTextButton(text = CampusStr.homeworkDelete(), onClick = {
                                save(subject, CampusHomeworkStore.load(pack, subject) - task)
                            })
                        }
                    }
                }
                if (subject == null) {
                    item {
                        TaskText(CampusStr.studyCourses(snapshot.subjects.size),
                            listOf(CampusStr.studyBrowseHint(), CampusStr.studyUnlabelled()))
                    }
                    items(snapshot.subjects, key = { it.key }) { course ->
                        val count = snapshot.pendingCount(schedule, course.name, course.teacher, now)
                        val match = when {
                            course !in remote -> ""
                            course in local -> CampusStr.studyMatched()
                            else -> CampusStr.studyIndependent()
                        }
                        TaskCard(course.name, listOf(course.teacher, match, CampusStr.studyCount(count))) { selected = course }
                    }
                }
            }
        }
    }
}

private data class StudyVisit(val course: HomeworkSubject? = null, val task: CampusHomework? = null)

private fun StudyProgress.message() = when (phase) {
    StudyPhase.COURSES -> CampusStr.studyLoading()
    StudyPhase.WORK -> CampusStr.studyProgress(count, total, course)
    StudyPhase.DONE -> CampusStr.studyDone(count, matched)
    StudyPhase.PARTIAL -> CampusStr.studyPartial(count, total)
    StudyPhase.LOGIN -> CampusStr.homeworkLogin()
    StudyPhase.OFFLINE -> CampusStr.studyOffline()
    StudyPhase.UNREADABLE -> CampusStr.studyRetry()
    StudyPhase.IDLE -> ""
}

@Composable
internal fun studyNow(): Long {
    val minute = rememberAppMinuteClock().minute.intValue
    return remember(minute) { Clock.System.now().toEpochMilliseconds() }
}

@Composable
internal fun StudyOverlay(
    viewModel: CourseViewModel,
    chaoxingSupported: Boolean = supportsChaoxingHomework,
) = StudyOverlay(
    chaoxingSupported = chaoxingSupported,
    schoolLoader = { loadSchoolSummary(chaoxingSupported = chaoxingSupported) },
) { school, route, onBack ->
    CampusHomeworkScreen(
        viewModel,
        school,
        onBack = onBack,
        initial = route.subject,
        chaoxingSupported = chaoxingSupported,
    )
}

@Composable
internal fun StudyOverlay(
    chaoxingSupported: Boolean,
    schoolLoader: () -> SchoolSummary,
    content: @Composable (SchoolSummary, StudyRoute, onBack: () -> Unit) -> Unit,
) {
    val request by StudyDesk.route.collectAsState()
    val route = request ?: return
    if (!chaoxingSupported) {
        LaunchedEffect(route) { StudyDesk.route.value = null }
        return
    }
    val school = remember(route) { schoolLoader() }
    if (school.chaoxingPortal == null) {
        LaunchedEffect(route) { StudyDesk.route.value = null }
        return
    }
    Box(Modifier.fillMaxSize().background(NexioTheme.colorScheme.surface)) {
        content(school, route) { StudyDesk.route.value = null }
    }
}

@Composable
internal fun StudyToday(
    modifier: Modifier = Modifier,
    chaoxingSupported: Boolean = supportsChaoxingHomework,
) {
    if (!chaoxingSupported) return
    val data by StudyDesk.snapshot.collectAsState()
    val tasks = data.pending(studyNow())
    val next = tasks.firstOrNull() ?: return
    Box(modifier) {
        TaskCard(CampusStr.studyToday(tasks.size), listOf(next.subject.name, next.task.title, next.task.deadline)) {
            StudyDesk.route.value = StudyRoute()
        }
    }
}

@Composable
private fun TaskHint(text: String) {
    Text(text, Modifier.padding(horizontal = 12.dp), style = NexioTheme.textStyles.body2,
        color = NexioTheme.colorScheme.onSurfaceVariantSummary)
}

@Composable
private fun TaskCard(title: String, details: List<String>, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth(), insideMargin = PaddingValues(16.dp)) {
        TaskText(title, details)
    }
}

@Composable
private fun TaskText(title: String, details: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = NexioTheme.textStyles.headline1, color = NexioTheme.colorScheme.onSurface)
        Text(details.filter { it.isNotBlank() }.joinToString(" · "), style = NexioTheme.textStyles.body2,
            color = NexioTheme.colorScheme.onSurfaceVariantSummary)
    }
}

@Composable
private fun HomeworkBrowser(
    portal: String,
    course: String,
    onClose: () -> Unit,
    connecting: Boolean,
    target: CampusHomework?,
    onSync: () -> Unit,
    onRead: (List<CampusHomework>) -> Unit,
) {
    val factory = LocalWebHostFactory.current
    if (factory == null) {
        DocumentPageScaffold(title = course, onBack = onClose) { behavior, _ ->
            CampusList(behavior) { item { TaskHint(CampusStr.homeworkNoHost()) } }
        }
        return
    }
    var host by remember { mutableStateOf<WebHost?>(null) }
    var reading by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf(CampusStr.homeworkSteps()) }
    var pageTitle by remember { mutableStateOf("") }
    var loginHintShown by remember { mutableStateOf(false) }
    fun connect() {
        val browser = host ?: return
        if (reading) return
        reading = true
        browser.evaluateJavascriptWithResult(currentStudyDirectory) { raw ->
            reading = false
            val directory = raw?.trim('"')
            if (directory == "login") {
                showToast(CampusStr.homeworkLogin(), longDuration = true)
            } else {
                StudyDesk.rememberDirectory(directory)
                onSync()
            }
        }
    }
    LaunchedEffect(host, pageTitle) {
        val browser = host ?: return@LaunchedEffect
        delay(500)
        val domain = browser.currentHostOrNull().orEmpty()
        if (domain == "chaoxing.com" || domain.endsWith(".chaoxing.com")) {
            val needsLogin = pageTitle.contains("登录") || domain.startsWith("passport")
            hint = if (needsLogin) CampusStr.homeworkLogin() else CampusStr.homeworkSteps()
            if (needsLogin && !loginHintShown) {
                showToast(hint, longDuration = true)
                loginHintShown = true
            }
        }
    }
    LaunchedEffect(host, target) {
        val browser = host ?: return@LaunchedEffect
        if (target == null) return@LaunchedEffect
        var opened = false
        repeat(18) {
            delay(600)
            val result = kotlinx.coroutines.CompletableDeferred<String?>()
            browser.evaluateJavascriptWithResult(locateStudyTask(target, course, opened)) { result.complete(it) }
            when (kotlinx.coroutines.withTimeoutOrNull(1500) { result.await() }?.trim('"')) {
                "located" -> { hint = target.title; return@LaunchedEffect }
                "opening" -> opened = true
                "login" -> return@LaunchedEffect
            }
        }
        hint = target.title + " · " + CampusStr.homeworkPick()
    }
    LaunchedEffect(reading) {
        if (reading) {
            delay(8000)
            reading = false
        }
    }
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            FlatTextButton(text = CommonStr.close(), onClick = onClose)
            FlatTextButton(text = CommonStr.back(), onClick = {
                val browser = host
                if (browser != null && browser.canGoBack()) browser.goBack() else onClose()
            })
            Box(Modifier.weight(1f))
            if (connecting) FlatTextButton(text = CampusStr.studySync(), onClick = ::connect)
            else FlatTextButton(text = CampusStr.homeworkLocate(), onClick = {
                val browser = host
                if (browser != null && !reading) {
                    reading = true
                    browser.evaluateJavascriptWithResult(openChaoxingHomework) { raw ->
                        reading = false
                        hint = when (raw?.trim('"')) {
                            "opening" -> CampusStr.homeworkOpening()
                            "ready" -> CampusStr.homeworkReady()
                            else -> CampusStr.homeworkPick()
                        }
                        showToast(hint)
                    }
                }
            })
        }
        WebViewScreen(
            schoolName = course,
            resourceFolder = "",
            adapterId = "",
            importUrl = portal,
            assetJsPath = null,
            webContentBackdrop = rememberLayerBackdrop(),
            webHostFactory = factory,
            windowMode = WebWindowMode.CHAOXING,
            onHostReady = { host = it },
            onPageTitleChanged = { pageTitle = it },
            onBack = onClose,
            onImportComplete = {},
            dockSubtitle = if (connecting) CampusStr.studyStart() else hint,
            primaryActionText = if (connecting) CampusStr.studySync() else CampusStr.homeworkRead(),
            primaryActionEnabled = host != null && !reading,
            onPrimaryAction = {
                val browser = host
                if (connecting) connect()
                else if (browser != null && !reading) {
                    reading = true
                    browser.evaluateJavascriptWithResult(readChaoxingHomework) { raw ->
                        reading = false
                        val tasks = CampusHomeworkStore.decode(raw)
                        if (tasks.isEmpty()) showToast(CampusStr.homeworkNone()) else onRead(tasks)
                    }
                }
            },
        )
    }
}
