package com.digitscore.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.digitscore.app.data.DigitsDatabase
import com.digitscore.app.data.UsageStatsHelper
import com.digitscore.app.data.entity.NotificationEventEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest

/**
 * 사용자가 '알림 접근'을 켠 경우에만 Android가 연결하는 서비스입니다.
 * 알림의 제목·내용(extras)은 읽지 않습니다. 앱 패키지, 시각, 알림 종류(채널 ID),
 * 사라진 시각·이유와 알림 키의 해시만 기기 안 DB에 남깁니다.
 */
class NotificationInsightsListener : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onListenerConnected() {
        instance = this
        isConnected = true
        val active = runCatching { activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
        scope.launch {
            lock.withLock {
                runCatching { reconcile(active) }
            }
        }
    }

    override fun onListenerDisconnected() {
        isConnected = false
        if (instance === this) instance = null
        com.digitscore.app.data.notifications.NotificationAccess.rebindIfNeeded(applicationContext)
    }

    override fun onDestroy() {
        isConnected = false
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn ?: return
        if (!countable(n)) return
        val hash = hash(n.key)
        val channel = n.notification?.channelId
        val onlyAlertOnce = (n.notification?.flags ?: 0) and Notification.FLAG_ONLY_ALERT_ONCE != 0
        val postedAt = n.postTime.takeIf { it > 0 } ?: System.currentTimeMillis()
        scope.launch {
            lock.withLock {
                runCatching {
                    val dao = DigitsDatabase.getInstance(applicationContext).notificationEventDao()
                    val last = dao.lastPostedAt(hash)
                    // 같은 알림의 갱신(진행률 등)은 새 알림으로 세지 않습니다.
                    if (last != null && (onlyAlertOnce || postedAt - last < UPDATE_DEBOUNCE_MILLIS)) return@runCatching
                    dao.insert(
                        NotificationEventEntity(
                            packageName = n.packageName,
                            postedAt = postedAt,
                            source = NotificationEventEntity.SOURCE_LISTENER,
                            keyHash = hash,
                            channelId = channel?.take(MAX_CHANNEL_LENGTH)
                        )
                    )
                }
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        val n = sbn ?: return
        if (!countable(n)) return
        val hash = hash(n.key)
        val now = System.currentTimeMillis()
        scope.launch {
            lock.withLock {
                runCatching {
                    DigitsDatabase.getInstance(applicationContext).notificationEventDao().markRemoved(hash, now, reason)
                }
            }
        }
    }

    /** 연결이 끊긴 동안 사라진 알림을 닫고, 기록이 없던 알림창 알림을 더합니다. */
    private suspend fun reconcile(active: List<StatusBarNotification>) {
        val dao = DigitsDatabase.getInstance(applicationContext).notificationEventDao()
        val now = System.currentTimeMillis()
        val countableActive = active.filter(::countable)
        val activeHashes = countableActive.map { hash(it.key) }.toSet()
        val open = dao.getOpenListenerEvents()
        val gone = open.filter { it.keyHash !in activeHashes }.map { it.id }
        if (gone.isNotEmpty()) dao.markRemovedByIds(gone, now, NotificationEventEntity.REASON_UNKNOWN)
        val known = open.mapNotNull { it.keyHash }.toSet()
        val missing = countableActive.filter { hash(it.key) !in known }.map {
            NotificationEventEntity(
                packageName = it.packageName,
                postedAt = it.postTime.takeIf { t -> t > 0 } ?: now,
                source = NotificationEventEntity.SOURCE_LISTENER,
                keyHash = hash(it.key),
                channelId = it.notification?.channelId?.take(MAX_CHANNEL_LENGTH)
            )
        }
        if (missing.isNotEmpty()) dao.insertAll(missing)
    }

    private fun countable(sbn: StatusBarNotification): Boolean {
        val pkg = sbn.packageName ?: return false
        if (pkg in UsageStatsHelper.SELF_PACKAGES || pkg in UsageStatsHelper.IGNORED_SYSTEM_PACKAGES) return false
        val flags = sbn.notification?.flags ?: 0
        // 계속 떠 있는 알림(음악·내비·백그라운드 작업)과 묶음 요약은 세지 않습니다.
        if (flags and (Notification.FLAG_ONGOING_EVENT or Notification.FLAG_FOREGROUND_SERVICE or Notification.FLAG_GROUP_SUMMARY) != 0) return false
        return true
    }

    companion object {
        private const val UPDATE_DEBOUNCE_MILLIS = 10_000L
        private const val MAX_CHANNEL_LENGTH = 120
        private val lock = Mutex()

        @Volatile var isConnected: Boolean = false
            private set
        @Volatile private var instance: NotificationInsightsListener? = null

        internal fun hash(key: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(key.toByteArray())
            return bytes.take(12).joinToString("") { "%02x".format(it) }
        }

        fun clearPackage(packageName: String): Int {
            val service = instance ?: return 0
            val targets = runCatching { service.activeNotifications?.toList().orEmpty() }.getOrDefault(emptyList())
                .filter { it.packageName == packageName && it.isClearable && service.countable(it) }
            targets.forEach { runCatching { service.cancelNotification(it.key) } }
            return targets.size
        }
    }
}
