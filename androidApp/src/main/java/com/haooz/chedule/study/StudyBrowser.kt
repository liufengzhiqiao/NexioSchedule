package com.haooz.chedule.study

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.view.View.MeasureSpec
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.haooz.chedule.data.campus.CampusHomework
import com.haooz.chedule.data.campus.CampusHomeworkStore
import com.haooz.chedule.data.campus.StudyCourse
import com.haooz.chedule.data.campus.StudyDesk
import com.haooz.chedule.ui.activities.campus.openChaoxingHomework
import com.haooz.chedule.ui.activities.campus.readChaoxingHomework
import com.haooz.chedule.ui.activities.campus.studyPageScript
import com.haooz.chedule.ui.web.WebWindowMode
import com.haooz.chedule.ui.web.buildDesktopUserAgent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

internal class SignInRequired : Exception()
internal class StudyNetworkError : Exception()
internal data class CoursePage(
    val course: StudyCourse, val link: String, val origin: String, val page: Int, val key: String,
)
internal data class CourseList(val courses: List<CoursePage>, val complete: Boolean)
internal data class TaskList(
    val rows: List<CampusHomework>, val complete: Boolean,
    val listUrl: String?, val links: Map<CampusHomework, String>,
)

/** 仅用系统 WebView 已有的登录状态。没有原生桥，不读取 Cookie 值，不保存带参数的链接。 */
@SuppressLint("SetJavaScriptEnabled")
internal class StudyBrowser(context: Context) {
    private var finished = false
    private var failed = false
    private fun allowed(url: String?): Boolean {
        if (!WebWindowMode.CHAOXING.allowsAsyncOpen(url, null)) return false
        val uri = Uri.parse(url ?: return false)
        return uri.userInfo == null && !blocked.containsMatchIn(uri.path.orEmpty())
    }
    private val blocked = Regex("exam|score|grade|logout|testpaper|submit|delete|publish|remove", RegexOption.IGNORE_CASE)
    private val view = WebView(context).apply {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.allowFileAccess = false
        settings.allowContentAccess = false
        settings.setSupportMultipleWindows(false)
        settings.javaScriptCanOpenWindowsAutomatically = true
        settings.userAgentString = buildDesktopUserAgent(context)
        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(v: WebView, request: WebResourceRequest) =
                request.isForMainFrame && !allowed(request.url.toString())
            override fun onPageStarted(v: WebView, url: String?, favicon: Bitmap?) {
                finished = false
                if (!allowed(url)) { failed = true; v.stopLoading() }
            }
            override fun onPageFinished(v: WebView, url: String?) {
                if (url == v.url && allowed(url)) finished = true
            }
            override fun onReceivedError(v: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && request.url.toString() == v.url) failed = true
            }
        }
        measure(MeasureSpec.makeMeasureSpec(1440, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(1200, MeasureSpec.EXACTLY))
        layout(0, 0, 1440, 1200)
    }

    private suspend fun load(url: String): Boolean {
        if (!allowed(url)) return false
        finished = false
        failed = false
        view.loadUrl(url)
        return withTimeoutOrNull(14_000) {
            while (!finished && !failed) delay(160)
            if (failed) throw StudyNetworkError()
            true
        } ?: false
    }

    private suspend fun evaluate(script: String): String {
        if (failed) throw StudyNetworkError()
        if (!finished || !allowed(view.url)) return ""
        val callback = CompletableDeferred<String>()
        view.evaluateJavascript(script) { callback.complete(it.orEmpty()) }
        val raw = withTimeoutOrNull(3500) { callback.await() } ?: return ""
        return runCatching { JSONArray("[$raw]").optString(0) }.getOrDefault("")
    }

    private suspend fun page(action: String = "", key: String = ""): JSONObject {
        val result = runCatchingJson(evaluate(studyPageScript(action, key)))
        if (result.optBoolean("login")) throw SignInRequired()
        return result
    }

    private fun runCatchingJson(raw: String) = runCatching { JSONObject(raw) }.getOrElse { JSONObject() }

    private suspend fun grid(previous: String = ""): JSONObject? {
        var last = ""
        repeat(16) {
            delay(350)
            val result = page()
            val rows = result.optJSONArray("courses")
            val student = result.optBoolean("student") || view.url.orEmpty().contains("/visit/courses")
            if (student && rows != null && rows.length() > 0 && rows.toString() != previous) {
                if (last == rows.toString()) return result
                last = rows.toString()
            } else if (result.optString("frame").isNotEmpty()) return result
        }
        return null
    }

    suspend fun courses(): CourseList {
        val home = "https://i.chaoxing.com/base"
        val start = StudyDesk.courseDirectory ?: home
        if (!load(start)) throw StudyNetworkError()
        var data = grid()
        if (data == null && start != home && load(home)) data = grid()
        var frames = 0
        while (data != null && data.optString("frame").isNotEmpty() && frames++ < 3) {
            val frame = data.optString("frame")
            if (frame == view.url || !load(frame)) break
            data = grid()
        }
        if (data == null || data.optJSONArray("courses")?.length() == 0) {
            if (!load("https://i.chaoxing.com/visit/courses")) throw StudyNetworkError()
            data = grid()
        }
        val result = linkedMapOf<String, CoursePage>()
        val origin = view.url.orEmpty()
        var index = 0
        while (data != null && index < 20) {
            val rows = data.optJSONArray("courses") ?: break
            val before = result.size
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val descriptor = StudyCourse(row.getString("name"), row.optString("teacher"), row.optString("term"))
                val key = row.getString("key")
                val link = row.optString("link").takeIf(::allowed).orEmpty()
                result[key] = CoursePage(descriptor, link, origin, index, key)
            }
            if (before == result.size || rows.length() >= 200) break
            if (!data.optBoolean("next")) return CourseList(result.values.toList(), true)
            if (!page("next").optBoolean("clicked")) break
            data = grid(rows.toString())
            index++
        }
        return CourseList(result.values.toList(), false)
    }

    private suspend fun enter(item: CoursePage): Boolean {
        if (item.link.isNotEmpty()) return load(item.link)
        if (!load(item.origin)) return false
        var data = grid() ?: return false
        repeat(item.page) {
            if (!page("next").optBoolean("clicked")) return false
            data = grid(data.optJSONArray("courses")?.toString().orEmpty()) ?: return false
        }
        if (!page("course", item.key).optBoolean("clicked")) return false
        delay(700)
        return true
    }

    suspend fun tasks(item: CoursePage): TaskList? {
        if (!enter(item)) return null
        var clicked = false
        var previous = ""
        val collected = mutableListOf<CampusHomework>()
        val links = mutableMapOf<CampusHomework, String>()
        var firstUrl: String? = null
        var filtered = false
        var stable = ""
        var tries = 0
        var pages = 0
        while (tries++ < 23 && pages < 20) {
            delay(380)
            if (!finished) continue
            val state = page()
            val raw = evaluate(readChaoxingHomework)
            val rows = CampusHomeworkStore.decode(raw)
            val empty = state.optBoolean("empty")
            if (rows.isNotEmpty() || empty) {
                if (raw == previous || raw.isEmpty()) continue
                if (stable != raw) { stable = raw; continue }
                filtered = filtered || state.optBoolean("filtered") || !state.optBoolean("work") ||
                    rows.size >= 200 || state.optInt("rowCount") > rows.size
                if (state.optBoolean("work") && firstUrl == null) firstUrl = view.url?.takeIf(::allowed)
                collected.addAll(rows)
                val array = runCatching { JSONArray(raw) }.getOrNull()
                if (array != null) for (i in 0 until array.length()) {
                    val row = array.optJSONObject(i) ?: continue
                    val link = row.optString("link").takeIf(::allowed) ?: continue
                    val task = rows.singleOrNull { it.title == row.optString("title") &&
                        it.sourceId == row.optString("sourceId") && it.deadline == row.optString("deadline") } ?: continue
                    links[task] = link
                }
                if (!state.optBoolean("next")) return TaskList(collected, !filtered, firstUrl, links)
                if (!page("next").optBoolean("clicked")) break
                previous = raw
                tries = 0
                pages++
                continue
            }
            if (state.optBoolean("work")) continue
            // 菜单只点一次。若网站后来加载了跨域作业框架，沿其公开的列表地址进入。
            val script = if (clicked) openChaoxingHomework.replace("entries[0].click();", "return 'choose';") else openChaoxingHomework
            if (evaluate(script) == "opening") { clicked = true; delay(450) }
        }
        return if (collected.isEmpty()) null else TaskList(collected, false, firstUrl, links)
    }

    fun close() {
        view.stopLoading()
        view.destroy()
    }
}
