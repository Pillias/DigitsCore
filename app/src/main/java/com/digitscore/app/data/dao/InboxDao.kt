package com.digitscore.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.digitscore.app.data.entity.InboxItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface InboxDao {
    @Query("SELECT * FROM inbox_items ORDER BY createdAt DESC LIMIT 300")
    fun observeAll(): Flow<List<InboxItemEntity>>

    @Query("SELECT MAX(createdAt) FROM inbox_items")
    fun observeLatestAt(): Flow<Long?>

    @Query("SELECT * FROM inbox_items WHERE groupKey = :groupKey LIMIT 1")
    suspend fun getByKey(groupKey: String): InboxItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: InboxItemEntity)

    /** 같은 묶음이 있으면 내용·시각을 새로 하고 횟수를 더합니다. */
    @Transaction
    suspend fun record(item: InboxItemEntity, merge: Boolean) {
        val old = getByKey(item.groupKey)
        upsert(
            if (old == null) item
            else item.copy(
                id = old.id,
                count = if (merge) old.count + 1 else old.count,
                firstAt = old.firstAt
            )
        )
    }

    @Query("DELETE FROM inbox_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM inbox_items WHERE createdAt < :cutoffMillis")
    suspend fun pruneBefore(cutoffMillis: Long)

    @Query("DELETE FROM inbox_items")
    suspend fun deleteAll()
}
