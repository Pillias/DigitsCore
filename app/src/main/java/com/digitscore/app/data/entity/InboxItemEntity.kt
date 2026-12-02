package com.digitscore.app.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 앱 안 알림함 한 줄. 기기 안에만 두고 30일 뒤 지웁니다.
 * 같은 [groupKey]는 한 줄로 합치고 [count]를 늘립니다(예: 하루 동안의 화면 신호등).
 */
@Entity(
    tableName = "inbox_items",
    indices = [Index(value = ["groupKey"], unique = true), Index(value = ["createdAt"])]
)
data class InboxItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** InboxKind 이름 */
    val kind: String,
    val groupKey: String,
    val title: String,
    val body: String,
    val count: Int = 1,
    /** 처음 생긴 시각 */
    val firstAt: Long,
    /** 마지막으로 합쳐진 시각. 목록 정렬과 '새 소식' 점에 씁니다. */
    val createdAt: Long
)
