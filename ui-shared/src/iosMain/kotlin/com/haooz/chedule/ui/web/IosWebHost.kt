@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.haooz.chedule.ui.web

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.UIKitView
import com.haooz.chedule.data.model.Course
import com.haooz.chedule.data.platform.NexioLog
import com.haooz.chedule.data.platform.showToast
import com.haooz.chedule.data.util.ignoreFailure
import com.haooz.chedule.data.util.parseJsonArray
import com.haooz.chedule.i18n.L
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSDate
import platform.Foundation.NSError
import platform.Foundation.NSTimer
import platform.Foundation.NSHTTPCookie
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIEdgeInsetsMake
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.WebKit.WKNavigation
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKUIDelegateProtocol
import platform.WebKit.WKWindowFeatures
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.WebKit.WKWebsiteDataStore
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.NSObject

private const val TAG = "IosWebHost"

/** scriptMessageHandler 注册名；[IOS_BRIDGE_JS] 里必须同名 */
private const val HANDLER_NAME = "NexioEduBridge"

/** 临时弹窗 WebView 超时回收（秒）：防止校方异步跳转失败后常驻内存 */
private const val POPUP_TIMEOUT_SECONDS = 30.0

/** 系统大版本号（"26.0" → "26"），UA 版本号取它。 */
private fun iosMajorVersion(): String =
    UIDevice.currentDevice.systemVersion.substringBefore('.').takeIf { it.isNotBlank() } ?: "18"

/** 手机版 UA：需显式设置，WKWebView 默认 UA 缺 Safari 版本段，教务系统会判「浏览器版本过低」拒渲染。 */
private fun mobileUserAgent(): String {
    val v = iosMajorVersion()
    return "Mozilla/5.0 (iPhone; CPU iPhone OS ${v}_0 like Mac OS X) AppleWebKit/605.1.15 " +
        "(KHTML, like Gecko) Version/$v.0 Mobile/15E148 Safari/604.1"
}

/** 桌面版 UA（伪装成桌面 Safari，与 Android 侧 `buildDesktopUserAgent` 同一思路：版本取真实系统版本） */
private fun desktopUserAgent(): String {
    val v = iosMajorVersion()
    return "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 " +
        "(KHTML, like Gecko) Version/$v.0 Safari/605.1.15"
}

/** 进度/标题轮询间隔（秒）：iOS 没有 Android 的 onProgressChanged，只能自己采 */
private const val POLL_INTERVAL_SECONDS = 0.25

/**
 * 伪造 `window.AndroidBridge`：WKWebView 没有 `addJavascriptInterface`，只有
 * `messageHandlers.X.postMessage` 单向通道；造签名逐字相同的桥把 `(方法名, 参数)` 转出来，
 * 云端脚本与共享 [JS_PROMISE_BRIDGE] 零改动（同 `IosWakeUpImport`）。
 */
private val IOS_BRIDGE_JS = """
    (function() {
        function post(name, args) {
            try {
                window.webkit.messageHandlers.$HANDLER_NAME.postMessage({ m: name, a: args || [] });
            } catch (e) {}
        }
        window.AndroidBridge = {
            showToast: function(message) { post('showToast', [message]); },
            notifyTaskCompletion: function() { post('notifyTaskCompletion', []); },
            saveImportedCourses: function(json, promiseId) { post('saveImportedCourses', [json, promiseId]); },
            saveCourseConfig: function(json, promiseId) { post('saveCourseConfig', [json, promiseId]); },
            savePresetTimeSlots: function(json, promiseId) { post('savePresetTimeSlots', [json, promiseId]); },
            saveComboSchedule: function(json, promiseId) { post('saveComboSchedule', [json, promiseId]); },
            showAlert: function(title, content, confirmText, promiseId) { post('showAlert', [title, content, confirmText, promiseId]); },
            showPrompt: function(title, tip, defaultText, validatorJs, promiseId) { post('showPrompt', [title, tip, defaultText, validatorJs, promiseId]); },
            showSingleSelection: function(title, itemsJson, defaultIndex, promiseId) { post('showSingleSelection', [title, itemsJson, defaultIndex, promiseId]); },
            isPostForwardEnabled: false,
            netLog: function(json) { post('netLog', [json]); }
        };
        window.WebPostService = { register: function(id, body, contentType) {} };
    })();
""".trimIndent()

/** 桌面版视口：与 Android 的 document-start 注入对齐（只声明宽度，缩放交给 UA/页面自身） */
private val DESKTOP_VIEWPORT_JS = """
    (function() {
        var metas = document.getElementsByTagName('meta');
        for (var i = metas.length - 1; i >= 0; i--) {
            if (metas[i].getAttribute('name') === 'viewport') metas[i].parentNode.removeChild(metas[i]);
        }
        var meta = document.createElement('meta');
        meta.name = 'viewport';
        meta.content = 'width=1280';
        document.head.appendChild(meta);
    })();
""".trimIndent()

/**
 * iOS 网页宿主（WKWebView），对应 Android `AndroidWebHost`。与 Android 差异：顶栏取色无等价物（不上报 onTopColor）、
 * 进度/标题靠轮询（estimatedProgress 为 KVO）、无 POST 转发（isPostForwardEnabled 恒 false）。
 * WKWebView 仅在主线程创建与调用，组合/回调均在主线程。
 */
@Composable
fun rememberIosWebHost(config: WebHostConfig, events: WebHostEvents): WebHost {
    val currentConfig by rememberUpdatedState(config)
    val currentEvents by rememberUpdatedState(events)
    val importBridge = config.assetJsPath != null || config.netRecorderEnabled
    val mode = if (importBridge) WebWindowMode.DEFAULT else config.windowMode
    val controller = remember(importBridge) { IosWebHostController(importBridge = importBridge) }

    // 回调随重组刷新：WebView 的 delegate 是长生命周期对象，持旧闭包会写到过期 state 上
    controller.onTitle = { currentEvents.onTitle(it) }
    controller.onProgress = { currentEvents.onProgress(it) }
    controller.onCoursesImported = { currentEvents.onCoursesImported(it) }
    controller.onTaskCompleted = { currentEvents.onTaskCompleted() }
    controller.onAlert = { t, c, ok, onResult -> currentEvents.onAlert(t, c, ok, onResult) }
    controller.onPrompt = { t, tip, d, v, onResult -> currentEvents.onPrompt(t, tip, d, v, onResult) }
    controller.onSingleSelection = { t, items, idx, onResult ->
        currentEvents.onSingleSelection(t, items, idx, onResult)
    }

    LaunchedEffect(controller) { controller.attach() }

    // 窗口模式与入口地址需早于首轮 load，确保首跳即可按模式控制异步弹窗权限
    LaunchedEffect(controller, mode, currentConfig.importUrl) {
        controller.setWindowMode(mode, currentConfig.importUrl)
    }

    LaunchedEffect(controller, currentConfig.isDesktopMode) {
        controller.setDesktopMode(currentConfig.isDesktopMode)
    }

    // 需早于首轮 load：document-start 脚本只对之后的文档生效
    LaunchedEffect(controller, currentConfig.netRecorderEnabled) {
        controller.setNetRecorderEnabled(currentConfig.netRecorderEnabled)
    }

    LaunchedEffect(controller, currentConfig.importUrl) {
        controller.load(currentConfig.importUrl)
    }

    LaunchedEffect(controller, currentConfig.contentTopPadding, currentConfig.contentBottomPadding) {
        controller.setContentPaddings(
            topPoints = currentConfig.contentTopPadding.value.toDouble(),
            bottomPoints = currentConfig.contentBottomPadding.value.toDouble(),
        )
    }

    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    return remember(controller) {
        object : WebHost {
            @Composable
            override fun Content(modifier: Modifier) {
                // 刻意不用传入的 modifier：它带 Offscreen（Android 录 WebView 像素用），iOS 原生视图入离屏 layer 不参与合成会变黑。
                UIKitView(factory = { controller.webView }, modifier = Modifier.fillMaxSize())
            }

            override fun reload() = controller.reload()

            override fun canGoBack(): Boolean = controller.canGoBack()

            override fun goBack() = controller.goBack()

            override fun currentHostOrNull(): String? =
                controller.currentHost()?.lowercase()?.removePrefix("www.")

            override fun evaluateJavascript(js: String) = controller.eval(js)

            override fun evaluateJavascriptWithResult(js: String, onResult: (String?) -> Unit) =
                controller.evalWithResult(js, onResult)

            override fun setImportTableId(tableId: String) = controller.core.setImportTableId(tableId)

            override fun currentCookies(url: String?, onResult: (String?) -> Unit) =
                controller.currentCookies(url, onResult)
        }
    }
}

/**
 * WKWebView 宿主本体。handler / navDelegate / uiDelegate / pendingPopups / timer 均由本对象强引用：
 * addScriptMessageHandler 与 navigationDelegate / UIDelegate 为 weak，不持有时回调不会到达。
 */
private class IosWebHostController(
    private val importBridge: Boolean,
) {

    var onTitle: (String) -> Unit = {}
    var onProgress: (Float) -> Unit = {}
    var onCoursesImported: (List<Course>) -> Unit = {}
    var onTaskCompleted: () -> Unit = {}
    var onAlert: ((String, String, String, (Boolean) -> Unit) -> Unit)? = null
    var onPrompt: ((String, String, String, String, (String?) -> Unit) -> Unit)? = null
    var onSingleSelection: ((String, List<String>, Int, (Int?) -> Unit) -> Unit)? = null

    /** 负载解析 / 落盘 / 作息顺序约束在共享内核里（Android 走同一份） */
    val core = EduImportBridgeCore(
        onCoursesImported = { onCoursesImported(it) },
        onTaskCompleted = { onTaskCompleted() },
    )

    private var windowMode: WebWindowMode = WebWindowMode.DEFAULT
    private var entryUrl: String? = null
    private var bridgeHandlerRegistered = false
    private var disposed = false
    private val pendingPopups = mutableSetOf<PendingPopup>()

    private val handler: BridgeHandler? = if (importBridge) {
        BridgeHandler { name, args -> handle(name, args) }
    } else {
        null
    }
    private val uiDelegate = SameWebViewUIDelegate(
        onDirectOpen = { request ->
            updateAsyncWindowOpen(request.URL?.absoluteString)
            webView.loadRequest(request)
        },
        onCreatePopup = { configuration -> createTransientPopup(configuration) },
        onExternalUrl = { url -> openExternalUrl(url) },
    )
    private val navDelegate = NavDelegate(
        onMainFrameStart = { url -> updateAsyncWindowOpen(url) },
        onFinish = { url, title ->
            // CAS 经多次 302 跳转返回门户时，以实际落地页再核对一次异步弹窗权限（同 Android onPageFinished）
            updateAsyncWindowOpen(url)
            NexioLog.d(TAG, "didFinish: $title")
            title?.takeIf { it.isNotBlank() }?.let(onTitle)
            onProgress(1f)
        },
        onFail = { error -> NexioLog.w(TAG, "加载失败: $error") },
        onExternalUrl = { url -> openExternalUrl(url) },
    )

    private var timer: NSTimer? = null
    private var desktopMode = false
    private var netRecorderEnabled = false

    /** 首次需应用一次 UA（手机版也如此），否则是 WKWebView「版本过低」的默认 UA。 */
    private var userAgentApplied = false

    val webView: WKWebView = WKWebView(
        frame = CGRectMake(0.0, 0.0, 0.0, 0.0),
        configuration = WKWebViewConfiguration().apply {
            preferences.javaScriptCanOpenWindowsAutomatically = false
            userContentController = WKUserContentController().apply {
                if (importBridge && handler != null) {
                    addScriptMessageHandler(handler, HANDLER_NAME)
                    bridgeHandlerRegistered = true
                    // 桥与 Promise 基础设施都走 document-start：脚本可能在页面早期就调用，
                    // 只靠 didFinish 注入会漏（Android 侧同理，见 WebCompatDelegate）。
                    addUserScript(userScript(IOS_BRIDGE_JS))
                    addUserScript(userScript(JS_PROMISE_BRIDGE))
                }
            }
        },
    ).apply {
        navigationDelegate = navDelegate
        UIDelegate = this@IosWebHostController.uiDelegate
        // 登录态与 Android 一样跨页面保存：默认 WKWebsiteDataStore 就是共享的
        opaque = false
        backgroundColor = platform.UIKit.UIColor.clearColor
        // 网页铺满整屏（含 home indicator 区域），滚动让位按系统安全区算（见 applySafeAreaInsets），不再手写 padding
        scrollView.contentInsetAdjustmentBehavior =
            UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
    }

    /** 页面额外要求的让位（pt）：顶部一般 0（交给系统），底部 = 悬浮条高度 */
    private var topPadding = 0.0
    private var bottomBarPadding = 0.0
    private var appliedTopInset = -1.0
    private var appliedBottomInset = -1.0

    fun setContentPaddings(topPoints: Double, bottomPoints: Double) {
        if (topPadding == topPoints && bottomBarPadding == bottomPoints) return
        topPadding = topPoints
        bottomBarPadding = bottomPoints
        appliedTopInset = -1.0
        appliedBottomInset = -1.0
    }

    /**
     * 把「系统安全区重叠部分 + 页面让位」写进滚动 inset，使全屏网页避让安全区，
     * 同时避免已处于 safeDrawing 内的局部 WebView（如 CampusPortalSignIn）重复叠加留白。
     */
    private fun applySafeAreaInsets() {
        val window = webView.window ?: return
        val boundsHeight = webView.bounds.useContents { size.height }
        if (boundsHeight <= 1.0) return
        val rectInWindow = webView.convertRect(webView.bounds, toView = window)
        val minY = rectInWindow.useContents { origin.y }
        val maxY = rectInWindow.useContents { origin.y + size.height }
        val windowSafeTop = window.safeAreaInsets.useContents { top }
        val windowSafeBottom = window.safeAreaInsets.useContents { bottom }
        val windowHeight = window.bounds.useContents { size.height }
        val ownTop = webView.safeAreaInsets.useContents { top }
        val topOverlap = (windowSafeTop - minY).coerceAtLeast(0.0)
        val safeTop = if (ownTop > 1.0) maxOf(ownTop, topOverlap) else topOverlap
        val safeBottom = (maxY - (windowHeight - windowSafeBottom)).coerceAtLeast(0.0)
        val top = safeTop + topPadding
        val bottom = safeBottom + bottomBarPadding
        if (kotlin.math.abs(top - appliedTopInset) < 0.5 &&
            kotlin.math.abs(bottom - appliedBottomInset) < 0.5
        ) {
            return
        }
        appliedTopInset = top
        appliedBottomInset = bottom
        NexioLog.w(TAG, "contentInset top=$top (safe=$safeTop) bottom=$bottom (safe=$safeBottom)")
        val insets = UIEdgeInsetsMake(top, 0.0, bottom, 0.0)
        webView.scrollView.contentInset = insets
        webView.scrollView.verticalScrollIndicatorInsets = insets
    }

    fun attach() {
        startPolling()
    }

    fun setWindowMode(mode: WebWindowMode, importUrl: String?) {
        windowMode = mode
        entryUrl = importUrl
        updateAsyncWindowOpen(webView.URL?.absoluteString)
    }

    /**
     * 按当前窗口模式与 URL 实时切换 `javaScriptCanOpenWindowsAutomatically`：
     * 仅允许在目标校方门户或受信任页面内执行无手势异步 `window.open()`，跨出范围立即关闭。
     */
    private fun updateAsyncWindowOpen(url: String?) {
        val allowed = windowMode.allowsAsyncOpen(url, entryUrl)
        webView.configuration.preferences.javaScriptCanOpenWindowsAutomatically = allowed
    }

    fun setDesktopMode(enabled: Boolean) {
        if (userAgentApplied && desktopMode == enabled) return
        userAgentApplied = true
        desktopMode = enabled
        webView.customUserAgent = if (enabled) desktopUserAgent() else mobileUserAgent()
        // 切模式时打一次，用于排查教务系统判浏览器版本过低
        NexioLog.w(TAG, "UA: ${webView.customUserAgent}")
        // 换 UA 只对新文档生效，需重新取页（同 Android 换 UA 后重载）
        installScripts(enabled)
        if (webView.URL != null) webView.reload()
    }

    /** AI 教务导入网络记录器开关，只影响之后的文档：调用方需在首轮 `load` 前打开。 */
    fun setNetRecorderEnabled(enabled: Boolean) {
        if (netRecorderEnabled == enabled) return
        netRecorderEnabled = enabled
        installScripts(desktopMode)
    }

    /** 全量重装 document-start 脚本；仅导入模式注入桥与网络记录器，登录页不暴露 AndroidBridge。 */
    private fun installScripts(desktop: Boolean) {
        webView.configuration.userContentController.removeAllUserScripts()
        webView.configuration.userContentController.apply {
            if (importBridge) {
                addUserScript(userScript(IOS_BRIDGE_JS))
                addUserScript(userScript(JS_PROMISE_BRIDGE))
            }
            if (desktop) addUserScript(userScript(DESKTOP_VIEWPORT_JS))
            // 记录器要盖住子 frame：不少教务系统把课表塞在 iframe 里
            if (importBridge && netRecorderEnabled) {
                addUserScript(userScript(EDU_NET_RECORDER_JS, allFrames = true))
            }
        }
    }

    fun load(url: String?) {
        if (url.isNullOrBlank() || url == "about:blank") return
        val full = if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
            url
        } else {
            "https://$url"
        }
        val nsUrl = NSURL.URLWithString(full) ?: return
        updateAsyncWindowOpen(full)
        NexioLog.d(TAG, "load: $full")
        webView.loadRequest(NSURLRequest.requestWithURL(nsUrl))
    }

    fun reload() {
        webView.reload()
    }

    fun canGoBack(): Boolean = webView.canGoBack

    fun goBack() {
        webView.goBack()
    }

    fun currentHost(): String? = webView.URL?.host

    fun eval(js: String) {
        webView.evaluateJavaScript(js, null)
    }

    /**
     * 按目标 URL 匹配有效 Cookie（过滤过期、按域名/路径前缀/Secure 过滤，并按路径与域名特异度去重），
     * 避免门户或过期同名 Cookie 污染教务会话。
     */
    fun currentCookies(url: String?, onResult: (String?) -> Unit) {
        val targetUrl = url?.takeIf { it.isNotBlank() } ?: webView.URL?.absoluteString
        val parsedUrl = targetUrl?.let { NSURL.URLWithString(it) }
        val targetHost = parsedUrl?.host?.lowercase()
        if (targetUrl.isNullOrBlank() || parsedUrl == null || targetHost.isNullOrBlank()) {
            dispatch_async(dispatch_get_main_queue()) { onResult(null) }
            return
        }
        val isHttps = parsedUrl.scheme?.lowercase() == "https"
        val targetPath = extractUrlPath(targetUrl)
        val nowSeconds = NSDate().timeIntervalSince1970
        WKWebsiteDataStore.defaultDataStore().httpCookieStore.getAllCookies { cookies ->
            val matched = cookies.orEmpty()
                .filterIsInstance<NSHTTPCookie>()
                .filter { cookie ->
                    val name = cookie.name.orEmpty()
                    if (name.isBlank()) return@filter false
                    if (cookie.isSecure() && !isHttps) return@filter false
                    val expiresAt = cookie.expiresDate?.timeIntervalSince1970
                    if (expiresAt != null && expiresAt <= nowSeconds) return@filter false
                    if (!cookieDomainMatches(cookie.domain.orEmpty(), targetHost)) return@filter false
                    cookiePathMatches(cookie.path.orEmpty(), targetPath)
                }
                .sortedWith(
                    compareByDescending<NSHTTPCookie> { cookie ->
                        cookie.path.orEmpty().ifEmpty { "/" }.length
                    }.thenByDescending { cookie ->
                        cookie.domain.orEmpty().removePrefix(".").length
                    }.thenByDescending { cookie ->
                        if (cookie.domain.orEmpty().startsWith(".")) 0 else 1
                    },
                )
                .distinctBy { it.name.orEmpty() }
            val header = matched.joinToString("; ") { "${it.name.orEmpty()}=${it.value.orEmpty()}" }
            val result = header.takeIf { it.isNotBlank() }
            dispatch_async(dispatch_get_main_queue()) { onResult(result) }
        }
    }

    /**
     * 执行 JS 并回传结果（AI 教务导入读页面/打接口）。WKWebView completion 回主线程，结果可能是 NSString/NSNumber/NSArray，
     * 统一 `toString()`：正常取脚本 `return` 的字符串，对象也能看到内容而非静默 null。
     */
    fun evalWithResult(js: String, onResult: (String?) -> Unit) {
        webView.evaluateJavaScript(js) { result: Any?, _: NSError? ->
            onResult(result?.toString())
        }
    }

    /**
     * 为异步 `window.open()`（初始 URL 为空或 about:blank）创建临时 WKWebView，
     * 截获首个 http/https 目标并在主 WebView 加载，随后销毁临时实例（对齐 Android onCreateWindow 路由）。
     */
    private fun createTransientPopup(configuration: WKWebViewConfiguration): WKWebView? {
        if (disposed) return null
        val popup = WKWebView(
            frame = CGRectMake(-10000.0, -10000.0, 1.0, 1.0),
            configuration = configuration,
        ).apply {
            customUserAgent = webView.customUserAgent
            alpha = 0.01
            userInteractionEnabled = false
        }
        var holder: PendingPopup? = null
        var routed = false
        fun release() {
            val current = holder ?: return
            holder = null
            pendingPopups.remove(current)
            current.dispose()
        }
        val delegate = PopupDelegate(
            onRoute = { request ->
                if (!routed && !disposed) {
                    routed = true
                    dispatch_async(dispatch_get_main_queue()) {
                        if (!disposed) {
                            updateAsyncWindowOpen(request.URL?.absoluteString)
                            webView.loadRequest(request)
                        }
                        release()
                    }
                }
            },
            onExternalUrl = { url ->
                if (!routed && !disposed) {
                    routed = true
                    dispatch_async(dispatch_get_main_queue()) {
                        if (!disposed) openExternalUrl(url)
                        release()
                    }
                }
            },
            onClose = {
                dispatch_async(dispatch_get_main_queue()) { release() }
            },
        )
        popup.navigationDelegate = delegate
        popup.UIDelegate = delegate
        // 挂到视图树（屏外 1×1、不拦触摸）：保证弹窗内异步 location 赋值或 document.write 表单提交能正常触发
        webView.addSubview(popup)
        val timeoutTimer = NSTimer.scheduledTimerWithTimeInterval(POPUP_TIMEOUT_SECONDS, repeats = false) {
            release()
        }
        val entry = PendingPopup(popup = popup, delegate = delegate, timeoutTimer = timeoutTimer)
        holder = entry
        pendingPopups.add(entry)
        return popup
    }

    private fun openExternalUrl(url: NSURL) {
        ignoreFailure {
            UIApplication.sharedApplication.openURL(
                url,
                options = emptyMap<Any?, Any>(),
                completionHandler = null,
            )
        }
    }

    fun dispose() {
        disposed = true
        timer?.invalidate()
        timer = null
        pendingPopups.toList().forEach { it.dispose() }
        pendingPopups.clear()
        webView.stopLoading()
        webView.navigationDelegate = null
        webView.UIDelegate = null
        if (bridgeHandlerRegistered) {
            bridgeHandlerRegistered = false
            webView.configuration.userContentController
                .removeScriptMessageHandlerForName(HANDLER_NAME)
        }
    }

    // ── 进度 / 标题轮询 ─────────────────────────────────────────────

    private fun startPolling() {
        timer = NSTimer.scheduledTimerWithTimeInterval(POLL_INTERVAL_SECONDS, repeats = true) {
            onProgress(webView.estimatedProgress.toFloat())
            webView.title?.takeIf { it.isNotBlank() }?.let(onTitle)
            applySafeAreaInsets()
        }
    }

    // ── 脚本 → Native ──────────────────────────────────────────────

    private fun handle(name: String, args: List<Any?>) {
        NexioLog.d(TAG, "bridge: $name")
        when (name) {
            "netLog" -> ignoreFailure { recordEduNetLog(args.getOrNull(0)?.toString().orEmpty()) }
            "showToast" -> showToast(args.getOrNull(0)?.toString().orEmpty())
            "showAlert" -> {
                val promiseId = args.getOrNull(3)?.toString()
                val callback = onAlert
                if (callback == null) {
                    resolve(promiseId, "true")
                } else {
                    callback(
                        args.getOrNull(0)?.toString().orEmpty(),
                        args.getOrNull(1)?.toString().orEmpty(),
                        args.getOrNull(2)?.toString().orEmpty(),
                    ) { confirmed -> resolve(promiseId, if (confirmed) "true" else "false") }
                }
            }
            "showPrompt" -> {
                val promiseId = args.getOrNull(4)?.toString()
                val validator = args.getOrNull(3)?.toString().orEmpty()
                val callback = onPrompt
                if (callback == null) {
                    resolve(promiseId, "'${escapeJs(args.getOrNull(2)?.toString().orEmpty())}'")
                } else {
                    callback(
                        args.getOrNull(0)?.toString().orEmpty(),
                        args.getOrNull(1)?.toString().orEmpty(),
                        args.getOrNull(2)?.toString().orEmpty(),
                        validator,
                    ) { input ->
                        if (input == null) resolve(promiseId, "null")
                        else validateThenResolve(promiseId, validator, input)
                    }
                }
            }
            "showSingleSelection" -> {
                val promiseId = args.getOrNull(3)?.toString()
                val items = runCatching {
                    parseJsonArray(args.getOrNull(1)?.toString().orEmpty())
                        .map { it.toString().trim('"') }
                }.getOrDefault(emptyList())
                // JS number 过桥为 NSNumber，不能直接 as? Number（见 IosWakeUpImport）
                val defaultIndex = args.getOrNull(2)?.toString()?.toIntOrNull() ?: -1
                val callback = onSingleSelection
                if (callback == null) {
                    resolve(promiseId, defaultIndex.toString())
                } else {
                    callback(
                        args.getOrNull(0)?.toString().orEmpty(),
                        items,
                        defaultIndex,
                    ) { index -> resolve(promiseId, index?.toString() ?: "null") }
                }
            }
            else -> dispatchToCore(name, args)
        }
    }

    /** 课程 / 配置 / 时间段 / 组合作息 / notifyTaskCompletion 全在共享内核里 */
    private fun dispatchToCore(name: String, args: List<Any?>) {
        val promiseId = args.getOrNull(1)?.toString()
        try {
            val result = core.handle(name, args)
            if (result == null) {
                NexioLog.w(TAG, "未知桥方法: $name")
                return
            }
            resolve(promiseId, result)
        } catch (e: EduBridgeReject) {
            NexioLog.w(TAG, "$name 被拒绝: ${e.message}")
            showToast(e.message ?: L("导入失败", "Import failed", "匯入失敗", "導入失敗", "読み込みに失敗しました")())
            reject(promiseId, e.message ?: L("导入失败", "Import failed", "匯入失敗", "導入失敗", "読み込みに失敗しました")())
        } catch (e: Exception) {
            NexioLog.e(TAG, "$name 处理异常", e)
            reject(promiseId, L("导入失败：%s", "Import failed: %s", "匯入失敗：%s", "導入失敗：%s", "インポートに失敗：%s")(e.message ?: ""))
        }
    }

    // ── 输入校验 / Promise 兑现 ────────────────────────────────────

    /**
     * 官方约定：验证函数返回 `false` 表示通过，返回错误文案表示失败；执行的是脚本在全局
     * 作用域定义的函数名（与 Android 一致）。
     */
    private fun validateThenResolve(promiseId: String?, validator: String, input: String) {
        if (validator.isBlank()) {
            resolve(promiseId, "'${escapeJs(input)}'")
            return
        }
        webView.evaluateJavaScript("$validator('${escapeJs(input)}')") { result, _ ->
            val text = (result as? String)?.trim('"')
            if (text.isNullOrEmpty() || text.equals("false", ignoreCase = true)) {
                resolve(promiseId, "'${escapeJs(input)}'")
            } else {
                showToast(text)
                reject(promiseId, text)
            }
        }
    }

    private fun resolve(promiseId: String?, result: String) {
        val id = promiseId ?: return
        webView.evaluateJavaScript(
            "window._resolveAndroidPromise && window._resolveAndroidPromise('${escapeJs(id)}', $result);",
            null,
        )
    }

    private fun reject(promiseId: String?, error: String) {
        val id = promiseId ?: return
        webView.evaluateJavaScript(
            "window._rejectAndroidPromise && window._rejectAndroidPromise('${escapeJs(id)}', '${escapeJs(error)}');",
            null,
        )
    }

    private fun userScript(source: String, allFrames: Boolean = false): WKUserScript = WKUserScript(
        source = source,
        injectionTime = WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart,
        forMainFrameOnly = !allFrames,
    )
}

private fun escapeJs(value: String): String = value
    .replace("\\", "\\\\")
    .replace("'", "\\'")
    .replace("\n", "\\n")
    .replace("\r", "")

/** scriptMessageHandler：把 `(方法名, 参数)` 转出来。对象由 [IosWebHostController] 强引用持有。 */
private class BridgeHandler(
    private val onMessage: (String, List<Any?>) -> Unit,
) : NSObject(), WKScriptMessageHandlerProtocol {

    override fun userContentController(
        userContentController: WKUserContentController,
        didReceiveScriptMessage: WKScriptMessage,
    ) {
        val body = didReceiveScriptMessage.body as? Map<*, *> ?: return
        val name = body["m"] as? String ?: return
        val args = (body["a"] as? List<*>)?.map { it } ?: emptyList<Any?>()
        onMessage(name, args)
    }
}

private fun isWebInternalScheme(scheme: String): Boolean =
    scheme == "http" || scheme == "https" || scheme == "about" ||
        scheme == "data" || scheme == "blob" || scheme == "javascript"

/** 从原始 URL 提取保留尾部斜杠的路径（`NSURL.path` 会剥离尾斜杠，导致 `/jwglxt/` 匹配失真）。 */
private fun extractUrlPath(rawUrl: String): String {
    val withoutQuery = rawUrl.substringBefore('#').substringBefore('?')
    val afterScheme = if (withoutQuery.contains("://")) {
        withoutQuery.substringAfter("://")
    } else {
        withoutQuery
    }
    val pathStart = afterScheme.indexOf('/')
    return if (pathStart < 0) "/" else afterScheme.substring(pathStart).ifEmpty { "/" }
}

/** RFC 6265 / NSHTTPCookie 域名匹配：前导点为域 Cookie（匹配自身及子域），无前导点为严格主机 Cookie。 */
private fun cookieDomainMatches(cookieDomain: String, targetHost: String): Boolean {
    val raw = cookieDomain.lowercase()
    if (raw.isEmpty()) return false
    return if (raw.startsWith(".")) {
        val clean = raw.removePrefix(".")
        clean.isNotEmpty() && (targetHost == clean || targetHost.endsWith(".$clean"))
    } else {
        targetHost == raw
    }
}

/** RFC 6265 路径前缀匹配：避免 `/jwglxt` 误匹配 `/jwglxt2`。 */
private fun cookiePathMatches(cookiePath: String, requestPath: String): Boolean {
    val cPath = cookiePath.ifEmpty { "/" }
    val rPath = requestPath.ifEmpty { "/" }
    if (rPath == cPath) return true
    if (!rPath.startsWith(cPath)) return false
    return cPath.endsWith('/') || rPath[cPath.length] == '/'
}

/** 强引用持有临时弹窗 WebView 及其 delegate / 超时定时器，路由完成或宿主销毁时统一释放。 */
private class PendingPopup(
    val popup: WKWebView,
    @Suppress("unused") val delegate: PopupDelegate,
    val timeoutTimer: NSTimer,
) {
    fun dispose() {
        timeoutTimer.invalidate()
        popup.stopLoading()
        popup.navigationDelegate = null
        popup.UIDelegate = null
        popup.removeFromSuperview()
    }
}

/** target="_blank" / window.open：直连 http(s) 直接给主 WebView，异步空窗走临时弹窗路由。 */
private class SameWebViewUIDelegate(
    private val onDirectOpen: (NSURLRequest) -> Unit,
    private val onCreatePopup: (WKWebViewConfiguration) -> WKWebView?,
    private val onExternalUrl: (NSURL) -> Unit,
) : NSObject(), WKUIDelegateProtocol {

    override fun webView(
        webView: WKWebView,
        createWebViewWithConfiguration: WKWebViewConfiguration,
        forNavigationAction: WKNavigationAction,
        windowFeatures: WKWindowFeatures,
    ): WKWebView? {
        if (forNavigationAction.targetFrame?.isMainFrame() == true) return null
        val request = forNavigationAction.request
        val url = request.URL
        val scheme = url?.scheme?.lowercase()
        if (scheme == "http" || scheme == "https") {
            onDirectOpen(request)
            return null
        }
        if (url == null || scheme.isNullOrEmpty() || scheme == "about") {
            return onCreatePopup(createWebViewWithConfiguration)
        }
        if (!isWebInternalScheme(scheme) && scheme != "file") {
            onExternalUrl(url)
        }
        return null
    }
}

/** 临时弹窗 WebView 代理：截获首个 http/https 跳转交给主 WebView，或转发自定义 scheme，随后回收。 */
private class PopupDelegate(
    private val onRoute: (NSURLRequest) -> Unit,
    private val onExternalUrl: (NSURL) -> Unit,
    private val onClose: () -> Unit,
) : NSObject(), WKNavigationDelegateProtocol, WKUIDelegateProtocol {

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val request = decidePolicyForNavigationAction.request
        val url = request.URL
        val scheme = url?.scheme?.lowercase()
        if (url == null || scheme.isNullOrEmpty() || scheme == "about" ||
            scheme == "data" || scheme == "blob" || scheme == "javascript"
        ) {
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
            return
        }
        if (scheme == "http" || scheme == "https") {
            if (decidePolicyForNavigationAction.targetFrame?.isMainFrame() == false) {
                decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
                return
            }
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
            onRoute(request)
            return
        }
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
        if (scheme != "file") {
            onExternalUrl(url)
        } else {
            onClose()
        }
    }

    override fun webView(
        webView: WKWebView,
        didFailProvisionalNavigation: WKNavigation?,
        withError: NSError,
    ) {
        onClose()
    }

    override fun webViewDidClose(webView: WKWebView) {
        onClose()
    }
}

/**
 * 主 WebView 导航代理：
 * - `decidePolicyForNavigationAction`：拦截自定义 scheme（wxwork:// 等）并在主框架起跳前更新异步弹窗权限；
 * - `didFinishNavigation`：落地页复核异步弹窗权限、刷新标题与进度。
 * 仅保留一个 `webView(_:didXxx:)`：didFinishNavigation 与 didStartProvisionalNavigation 的 Kotlin 签名相同
 * （`(WKWebView, WKNavigation?)`），同时定义报 "Conflicting overloads"（本仓库 Kotlin 版本无 `@ObjCSignatureOverride`）。
 */
private class NavDelegate(
    private val onMainFrameStart: (String?) -> Unit,
    private val onFinish: (String?, String?) -> Unit,
    private val onFail: (String) -> Unit,
    private val onExternalUrl: (NSURL) -> Unit,
) : NSObject(), WKNavigationDelegateProtocol {

    override fun webView(
        webView: WKWebView,
        decidePolicyForNavigationAction: WKNavigationAction,
        decisionHandler: (WKNavigationActionPolicy) -> Unit,
    ) {
        val url = decidePolicyForNavigationAction.request.URL
        val scheme = url?.scheme?.lowercase()
        if (url != null && !scheme.isNullOrEmpty() && !isWebInternalScheme(scheme)) {
            if (scheme != "file") {
                onExternalUrl(url)
            }
            decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
            return
        }
        if (decidePolicyForNavigationAction.targetFrame?.isMainFrame() == true) {
            onMainFrameStart(url?.absoluteString)
        }
        decisionHandler(WKNavigationActionPolicy.WKNavigationActionPolicyAllow)
    }

    override fun webView(webView: WKWebView, didFinishNavigation: WKNavigation?) {
        onFinish(webView.URL?.absoluteString, webView.title)
    }

    // 只留 provisional 失败回调：它与 didFailNavigation 签名相同，同时定义报 Conflicting overloads（同 IosWakeUpImport）。
    override fun webView(
        webView: WKWebView,
        didFailProvisionalNavigation: WKNavigation?,
        withError: NSError,
    ) {
        onFail(withError.localizedDescription)
    }
}
