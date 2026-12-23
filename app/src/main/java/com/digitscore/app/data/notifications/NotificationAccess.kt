package com.digitscore.app.data.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import com.digitscore.app.service.NotificationInsightsListener

/**
 * '알림 접근'(알림 정리를 자세히 보기) 켜짐 확인과 Android 설정 화면 열기.
 * DigitsCore는 다른 앱 알림을 직접 끄지 않고, 끄는 화면까지 데려갑니다.
 */
object NotificationAccess {
    private const val REBIND_INTERVAL_MILLIS = 15 * 60_000L
    @Volatile private var lastRebindAt = 0L

    fun component(context: Context) = ComponentName(context, NotificationInsightsListener::class.java)

    fun isEnabled(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    /** 켜져 있고 지금 연결돼 있는지. 끊긴 동안은 기본 방식(소리·진동 알림)으로 셉니다. */
    fun isConnected(context: Context): Boolean = isEnabled(context) && NotificationInsightsListener.isConnected

    fun rebindIfNeeded(context: Context, now: Long = System.currentTimeMillis()) {
        if (NotificationInsightsListener.isConnected || now - lastRebindAt < REBIND_INTERVAL_MILLIS) return
        if (!isEnabled(context)) return
        lastRebindAt = now
        runCatching { NotificationListenerService.requestRebind(component(context)) }
    }

    /** 알림 접근 설정. Android 11부터는 DigitsCore 항목으로 바로 갑니다. */
    fun openAccessSettings(context: Context) {
        val detail = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
        } else null
        start(context, detail, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }

    /** 그 앱의 Android 알림 설정. 연 시각을 남겨 제안을 쉬고 효과를 비교합니다. */
    fun openAppSettings(context: Context, packageName: String) {
        NotificationCutStore.markOpened(context, packageName)
        start(
            context,
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName"))
        )
    }

    /** 그 앱의 알림 종류(채널) 설정. 실패하면 앱 알림 설정으로 갑니다. */
    fun openChannelSettings(context: Context, packageName: String, channelId: String) {
        NotificationCutStore.markOpened(context, packageName)
        start(
            context,
            Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                .putExtra(Settings.EXTRA_CHANNEL_ID, channelId),
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    /** 알림창에 남아 있는 그 앱 알림을 치웁니다(계속 떠 있는 알림은 그대로). 치운 개수를 돌려줍니다. */
    fun clearPackage(packageName: String): Int = NotificationInsightsListener.clearPackage(packageName)

    private fun start(context: Context, first: Intent?, fallback: Intent) {
        val ok = first?.let { runCatching { context.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess } ?: false
        if (!ok) runCatching { context.startActivity(fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
