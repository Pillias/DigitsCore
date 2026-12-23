package com.digitscore.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.digitscore.app.data.entity.NotificationEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationEventDao {
    @Query("SELECT * FROM notification_events WHERE postedAt >= :start AND postedAt < :end ORDER BY postedAt")
    fun observeBetween(start: Long, end: Long): Flow<List<NotificationEventEntity>>

    @Query("SELECT * FROM notification_events WHERE postedAt >= :start AND postedAt < :end ORDER BY postedAt")
    suspend fun getBetween(start: Long, end: Long): List<NotificationEventEntity>

    @Query("SELECT * FROM notification_events ORDER BY postedAt")
    suspend fun getAll(): List<NotificationEventEntity>

    /** 알림창에 아직 남아 있는 알림(알림 접근으로 받은 것만) */
    @Query("SELECT * FROM notification_events WHERE source = 1 AND removedAt IS NULL")
    suspend fun getOpenListenerEvents(): List<NotificationEventEntity>

    /** 같은 알림 키의 마지막 기록. 사라졌는지(removedAt)까지 봐야 다시 온 알림을 셀 수 있습니다. */
    @Query("SELECT * FROM notification_events WHERE source = 1 AND keyHash = :keyHash ORDER BY postedAt DESC, id DESC LIMIT 1")
    suspend fun lastListenerEvent(keyHash: String): NotificationEventEntity?

    @Query("SELECT MIN(postedAt) FROM notification_events WHERE source = 1")
    suspend fun firstListenerAt(): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: NotificationEventEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<NotificationEventEntity>)

    @Query("UPDATE notification_events SET removedAt = :removedAt, removalReason = :reason WHERE source = 1 AND keyHash = :keyHash AND removedAt IS NULL")
    suspend fun markRemoved(keyHash: String, removedAt: Long, reason: Int)

    @Query("UPDATE notification_events SET removedAt = :removedAt, removalReason = :reason WHERE id IN (:ids)")
    suspend fun markRemovedByIds(ids: List<Long>, removedAt: Long, reason: Int)

    @Query("DELETE FROM notification_events WHERE postedAt < :cutoffMillis")
    suspend fun pruneBefore(cutoffMillis: Long)

    @Query("DELETE FROM notification_events")
    suspend fun deleteAll()
}
