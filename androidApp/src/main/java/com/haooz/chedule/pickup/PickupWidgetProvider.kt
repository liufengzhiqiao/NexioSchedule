package com.haooz.chedule.pickup

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.haooz.chedule.R
import com.haooz.chedule.data.campus.PickupDestination

/** 快递取件桌面小组件：一键直达菜鸟 / 淘宝 / 拼多多取件身份码，样式与今日课程小组件保持一致。 */
class PickupWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (appWidgetId in appWidgetIds) {
            val views = RemoteViews(context.packageName, R.layout.widget_pickup)
            views.setOnClickPendingIntent(
                R.id.widget_pickup_cainiao,
                pendingFor(context, PickupDestination.CAINIAO, REQUEST_CAINIAO),
            )
            views.setOnClickPendingIntent(
                R.id.widget_pickup_taobao,
                pendingFor(context, PickupDestination.TAOBAO, REQUEST_TAOBAO),
            )
            views.setOnClickPendingIntent(
                R.id.widget_pickup_pinduoduo,
                pendingFor(context, PickupDestination.PINDUODUO, REQUEST_PINDUODUO),
            )
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    private fun pendingFor(
        context: Context,
        destination: PickupDestination,
        requestCode: Int,
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        AndroidPickupLauncher.buildLaunchIntent(context, destination),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val REQUEST_CAINIAO = 41001
        const val REQUEST_TAOBAO = 41002
        const val REQUEST_PINDUODUO = 41003
    }
}
