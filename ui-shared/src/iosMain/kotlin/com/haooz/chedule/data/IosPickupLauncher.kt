@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.haooz.chedule.data

import com.haooz.chedule.data.campus.PickupBridge
import com.haooz.chedule.data.campus.PickupDestination
import com.haooz.chedule.data.platform.showToast
import com.haooz.chedule.i18n.L
import platform.Foundation.NSThread
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import platform.UIKit.UIPasteboard
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * iOS「快递取件」宿主桥接：
 * - 启动时通过 [install] 注入 [PickupBridge]；
 * - 按深链顺序调用 `canOpenURL` + `openURL` 拉起菜鸟 / 淘宝 / 拼多多，不可用时回退到 App 首页或网页；
 * - 向 Swift `.onOpenURL` 暴露 [openByKey]，供桌面小组件与 Apple 快捷指令拉起。
 */
object IosPickupLauncher {

    fun install() {
        PickupBridge.open = ::open
        PickupBridge.pinShortcut = null
        PickupBridge.copyShortcutUrl = { url ->
            onMain {
                UIPasteboard.generalPasteboard.string = url
                showToast(
                    L(
                        "已复制快捷指令链接",
                        "Shortcut link copied",
                        "已複製捷徑連結",
                        "已複製快捷指令連結",
                        "ショートカットリンクをコピーしました",
                    )(),
                )
            }
        }
        PickupBridge.canPinShortcut = false
    }

    /** Swift `.onOpenURL` 入口：解析 `nexioschedule://pickup/<key>`。 */
    fun openByKey(key: String) {
        val destination = PickupDestination.fromKey(key) ?: return
        open(destination)
    }

    fun open(destination: PickupDestination) {
        onMain {
            tryAppUri(destination, UIApplication.sharedApplication, index = 0)
        }
    }

    private fun tryAppUri(destination: PickupDestination, app: UIApplication, index: Int) {
        if (index >= destination.appUris.size) {
            openFallback(destination, app)
            return
        }
        val nsUrl = NSURL.URLWithString(destination.appUris[index])
        if (nsUrl == null || !app.canOpenURL(nsUrl)) {
            tryAppUri(destination, app, index + 1)
            return
        }
        app.openURL(
            nsUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = { success ->
                if (!success) {
                    tryAppUri(destination, app, index + 1)
                }
            },
        )
    }

    private fun openFallback(destination: PickupDestination, app: UIApplication) {
        val fallbackScheme = destination.iosFallbackScheme
        if (destination.openAppWhenDeepLinkUnavailable && !fallbackScheme.isNullOrBlank()) {
            val appUrl = NSURL.URLWithString(fallbackScheme)
            if (appUrl != null && app.canOpenURL(appUrl)) {
                app.openURL(
                    appUrl,
                    options = emptyMap<Any?, Any>(),
                    completionHandler = { success ->
                        if (success) {
                            showToast(
                                "菜鸟身份码入口不可用，已打开菜鸟 App，请在首页进入身份码",
                                longDuration = true,
                            )
                        } else {
                            openWebFallback(destination, app)
                        }
                    },
                )
                return
            }
        }
        openWebFallback(destination, app)
    }

    private fun openWebFallback(destination: PickupDestination, app: UIApplication) {
        val webUrl = NSURL.URLWithString(destination.webUri)
        if (webUrl == null) {
            showToast("暂时无法打开${destination.title}", longDuration = true)
            return
        }
        app.openURL(
            webUrl,
            options = emptyMap<Any?, Any>(),
            completionHandler = { success ->
                if (!success) {
                    showToast("暂时无法打开${destination.title}", longDuration = true)
                }
            },
        )
    }

    private fun onMain(block: () -> Unit) {
        if (NSThread.currentThread.isMainThread) {
            block()
        } else {
            dispatch_async(dispatch_get_main_queue()) { block() }
        }
    }
}
