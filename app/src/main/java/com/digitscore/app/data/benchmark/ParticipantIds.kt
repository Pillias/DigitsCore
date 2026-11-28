package com.digitscore.app.data.benchmark

import java.util.UUID

/**
 * 참여 ID: 기기에서 만든 무작위 UUID, [ROTATION_DAYS]마다 새로 만듭니다.
 *
 * 지난 ID는 서버 보관 기간([SERVER_RETENTION_DAYS]) 동안 기기에만 남겨 둡니다. 참여를 끄면
 * 이 목록 전부의 서버 기록 삭제를 요청합니다. 보관 기간이 지난 ID는 서버에도 남아 있지 않으므로 버립니다.
 */
object ParticipantIds {
    const val ROTATION_DAYS = 30L
    const val SERVER_RETENTION_DAYS = 365L
    private const val DAY_MILLIS = 24L * 3_600_000L

    data class Entry(val id: String, val createdAtMillis: Long)

    data class State(val current: Entry?, val previous: List<Entry>) {
        /** 서버에 기록이 남아 있을 수 있는 모든 ID (삭제 요청용). */
        val allIds: List<String> get() = listOfNotNull(current?.id) + previous.map { it.id }
    }

    /** 지금 쓸 ID를 정합니다. 없거나 30일이 지났으면 새로 만들고 이전 것은 [State.previous]로 옮깁니다. */
    fun ensureCurrent(
        state: State,
        nowMillis: Long,
        newId: () -> String = { UUID.randomUUID().toString() }
    ): State {
        val current = state.current
        // 시계가 뒤로 간 경우(현재보다 미래에 만든 ID)도 새로 만듭니다.
        val expired = current == null ||
            nowMillis < current.createdAtMillis ||
            nowMillis - current.createdAtMillis >= ROTATION_DAYS * DAY_MILLIS
        val rotated = if (expired) {
            State(Entry(newId(), nowMillis), listOfNotNull(current) + state.previous)
        } else state
        return prune(rotated, nowMillis)
    }

    /**
     * 서버가 이미 지운 ID는 버립니다. ID의 마지막 기록은 다음 ID가 생기기 전까지이므로,
     * 만든 지 보관 기간 + 교체 주기가 지나면 서버에 남은 기록이 없습니다.
     */
    fun prune(state: State, nowMillis: Long): State {
        val horizon = (SERVER_RETENTION_DAYS + ROTATION_DAYS) * DAY_MILLIS
        return state.copy(previous = state.previous.filter { nowMillis - it.createdAtMillis < horizon })
    }
}
