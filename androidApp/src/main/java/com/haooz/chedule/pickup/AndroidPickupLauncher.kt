package com.haooz.chedule.pickup

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Icon
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import com.haooz.chedule.data.campus.PickupBridge
import com.haooz.chedule.data.campus.PickupDestination
import com.haooz.chedule.data.platform.showToast
import com.haooz.chedule.data.util.ignoreFailure
import com.haooz.chedule.ui.activities.MainActivity

/**
 * Android「快递取件」宿主实现：
 * - 复刻 `cn.pickup.launcher` 深链回退策略：包内 appUris → 可选拉起 App 首页 → 包内 webUri → 浏览器 webUri；
 * - 负责动态桌面快捷方式注册、桌面固定快捷方式与小组件跳转 Intent 构造。
 */
object AndroidPickupLauncher {

    const val ACTION_OPEN_PICKUP = "com.haooz.chedule.ACTION_OPEN_PICKUP"
    const val EXTRA_DESTINATION = "extra_pickup_destination"

    fun install(app: Context) {
        val appContext = app.applicationContext
        PickupBridge.open = { destination -> open(appContext, destination) }
        PickupBridge.pinShortcut = { destination -> pinShortcut(appContext, destination) }
        PickupBridge.copyShortcutUrl = { url ->
            ignoreFailure {
                val manager = appContext.getSystemService(ClipboardManager::class.java)
                manager?.setPrimaryClip(ClipData.newPlainText("pickup_shortcut", url))
                showToast("已复制快捷方式链接")
            }
        }
        PickupBridge.canPinShortcut = true
        publishDynamicShortcuts(appContext)
    }

    fun buildLaunchIntent(context: Context, destination: PickupDestination): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_PICKUP
            putExtra(EXTRA_DESTINATION, destination.key)
            data = PickupDestination.deepLinkUrl(destination).toUri()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

    fun open(context: Context, destination: PickupDestination): Boolean {
        // 1. 优先尝试对应 App 内的深链列表
        for (rawUri in destination.appUris) {
            val intent = Intent(Intent.ACTION_VIEW, rawUri.toUri()).apply {
                setPackage(destination.androidPackage)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (tryStartActivity(context, intent)) return true
        }

        // 2. 菜鸟身份码等入口不可用时，优先打开 App 首页并提示
        if (destination.openAppWhenDeepLinkUnavailable) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(destination.androidPackage)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (tryStartActivity(context, launchIntent)) {
                    showToast("菜鸟身份码入口不可用，已打开菜鸟 App，请在首页进入身份码", longDuration = true)
                    return true
                }
            }
        }

        // 3. 尝试用对应 App 打开网页兜底地址
        val inAppWebIntent = Intent(Intent.ACTION_VIEW, destination.webUri.toUri()).apply {
            setPackage(destination.androidPackage)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, inAppWebIntent)) return true

        // 4. 最后回退到系统浏览器打开网页兜底地址
        val browserIntent = Intent(Intent.ACTION_VIEW, destination.webUri.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (tryStartActivity(context, browserIntent)) return true

        showToast("暂时无法打开${destination.title}", longDuration = true)
        return false
    }

    fun pinShortcut(context: Context, destination: PickupDestination) {
        val manager = context.getSystemService(ShortcutManager::class.java)
        if (manager == null || !manager.isRequestPinShortcutSupported) {
            showToast("当前桌面不支持固定快捷方式")
            return
        }
        val shortcut = buildShortcutInfo(context, destination)
        val requested = runCatching { manager.requestPinShortcut(shortcut, null) }.getOrDefault(false)
        if (requested) {
            showToast("已请求添加「${destination.shortLabel}」到桌面")
        } else {
            showToast("暂时无法固定「${destination.shortLabel}」")
        }
    }

    /** 注册长按桌面图标快捷方式（按系统上限裁剪，并兼容 `.nuctest` debug applicationIdSuffix）。 */
    fun publishDynamicShortcuts(context: Context) {
        ignoreFailure {
            val manager = context.getSystemService(ShortcutManager::class.java) ?: return@ignoreFailure
            val limit = manager.maxShortcutCountPerActivity.coerceAtLeast(1)
            val shortcuts = PickupDestination.entries
                .take(limit)
                .mapIndexed { index, dest -> buildShortcutInfo(context, dest, rank = index) }
            manager.dynamicShortcuts = shortcuts
        }
    }

    private fun buildShortcutInfo(
        context: Context,
        destination: PickupDestination,
        rank: Int = 0,
    ): ShortcutInfo = ShortcutInfo.Builder(context, "pickup_${destination.key}")
        .setShortLabel(destination.shortLabel)
        .setLongLabel(destination.title)
        .setRank(rank)
        .setIcon(createBadgeIcon(destination))
        .setIntent(buildLaunchIntent(context, destination))
        .build()

    private fun createBadgeIcon(destination: PickupDestination): Icon {
        val size = 192
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)

        val bgColor = when (destination) {
            PickupDestination.CAINIAO -> 0xFF1677FF.toInt()
            PickupDestination.TAOBAO, PickupDestination.TAOBAO_PENDING -> 0xFFFF6A00.toInt()
            PickupDestination.PINDUODUO, PickupDestination.PINDUODUO_PENDING -> 0xFFE02E24.toInt()
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val inset = 12f
        val rect = RectF(inset, inset, size - inset, size - inset)
        canvas.drawRoundRect(rect, 44f, 44f, bgPaint)

        // 待取列表在右上角加一枚轻柔角标点，便于在桌面区分「身份码」与「待取」
        if (destination.isPendingList) {
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt() }
            canvas.drawCircle(size - 44f, 44f, 12f, dotPaint)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 86f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val fm = textPaint.fontMetrics
        val baseline = size / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(destination.mark, size / 2f, baseline, textPaint)
        return Icon.createWithBitmap(bitmap)
    }

    private fun tryStartActivity(context: Context, intent: Intent): Boolean =
        runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
}
