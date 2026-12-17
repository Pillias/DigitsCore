package com.digitscore.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 다른 앱이 보낸 알림 한 건의 최소 기록 (30일 보관, 기기 안에만).
 * 알림 제목·내용은 읽지도 저장하지도 않습니다.
 *
 * - [SOURCE_USAGE_EVENTS]: Android 사용 기록의 소리·진동·팝업 알림. 앱과 시각만 있습니다.
 * - [SOURCE_LISTENER]: 사용자가 '알림 접근'을 켠 경우. 조용한 알림까지 들어오고,
 *   알림 종류(채널 ID)와 사라진 시각·이유가 함께 남습니다. [keyHash]는 Android 알림 키의 해시입니다.
 */
@Entity(
    tableName = "notification_events",
    indices = [Index("postedAt"), Index("packageName"), Index("keyHash")]
)
data class NotificationEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val postedAt: Long,
    val source: Int,
    val keyHash: String? = null,
    val channelId: String? = null,
    val removedAt: Long? = null,
    val removalReason: Int? = null
) {
    companion object {
        const val SOURCE_USAGE_EVENTS = 0
        const val SOURCE_LISTENER = 1

        /** 알림 접근이 다시 연결됐을 때 알림창에 없던 알림. 언제 어떻게 사라졌는지 모릅니다. */
        const val REASON_UNKNOWN = 0
    }
}
