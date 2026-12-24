package com.digitscore.app.data.benchmark

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * 참여 상태를 앱 전용 SharedPreferences에 둡니다.
 *
 * 백업(PrefsBackup)은 허용 목록 방식이라 이 파일은 백업·복원되지 않습니다. 다른 기기에서
 * 같은 참여 ID를 쓰지 않게 하기 위함입니다. OS 자동 백업도 앱 전체가 제외되어 있습니다.
 */
object BenchmarkStore {
    private const val PREFS = "benchmark_participation"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_APP_USE = "app_use_included"
    private const val KEY_JOINED = "joined_date"
    private const val KEY_AGE = "age_band"
    private const val KEY_GENDER = "gender"
    private const val KEY_LIFESTYLE = "lifestyle"
    private const val KEY_CURRENT_ID = "current_id"
    private const val KEY_CURRENT_CREATED = "current_id_created"
    private const val KEY_PREVIOUS_IDS = "previous_ids_json"
    private const val KEY_LAST_UPLOADED = "last_uploaded_date"
    private const val KEY_PENDING_DELETE = "pending_delete_ids_json"
    private const val KEY_TABLE = "table_json"
    private const val KEY_TABLE_ETAG = "table_etag"
    private const val KEY_TABLE_FETCHED = "table_fetched_at"

    private val lock = Any()
    private val tableFlow = MutableStateFlow<String?>(null)
    private var tableLoaded = false
    private var enabledFlow: MutableStateFlow<Boolean>? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, false)

    /** 앱·위젯 사용도 보낸다는 안내를 보고 참여했는지. 1.1.5 이하에서 참여한 사람은 false로 남습니다. */
    fun includesAppUse(context: Context): Boolean =
        prefs(context).run { getBoolean(KEY_ENABLED, false) && getBoolean(KEY_APP_USE, false) }

    /** 참여 여부를 화면이 바로 따라가게 합니다(참여하자마자 추정 평균을 보여 주기 위함). */
    fun enabledState(context: Context): StateFlow<Boolean> = synchronized(lock) {
        enabledFlow ?: MutableStateFlow(isEnabled(context)).also { enabledFlow = it }
    }.asStateFlow()

    fun joinedDate(context: Context): LocalDate? =
        prefs(context).getString(KEY_JOINED, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun profile(context: Context): BenchmarkProfile {
        val p = prefs(context)
        return BenchmarkProfile(
            AgeBand.fromWire(p.getString(KEY_AGE, null)),
            Gender.fromWire(p.getString(KEY_GENDER, null)),
            Lifestyle.fromWire(p.getString(KEY_LIFESTYLE, null))
        )
    }

    /** 참여 시작. 새 참여 ID를 만들고 오늘을 참여일로 둡니다. */
    fun join(context: Context, profile: BenchmarkProfile, today: LocalDate, nowMillis: Long) = synchronized(lock) {
        val ids = ParticipantIds.ensureCurrent(ParticipantIds.State(null, idState(context).allEntries()), nowMillis)
        prefs(context).edit()
            .putBoolean(KEY_ENABLED, true)
            .putBoolean(KEY_APP_USE, true)
            .putString(KEY_JOINED, today.toString())
            .putString(KEY_AGE, profile.ageBand.wire)
            .putString(KEY_GENDER, profile.gender.wire)
            .putString(KEY_LIFESTYLE, profile.lifestyle.wire)
            .remove(KEY_LAST_UPLOADED)
            .also { writeIds(it, ids) }
            .commit()
        enabledFlow?.value = true
    }

    fun updateProfile(context: Context, profile: BenchmarkProfile) {
        prefs(context).edit()
            .putString(KEY_AGE, profile.ageBand.wire)
            .putString(KEY_GENDER, profile.gender.wire)
            .putString(KEY_LIFESTYLE, profile.lifestyle.wire)
            .apply()
    }

    /**
     * 참여 종료. 서버 기록이 남아 있을 수 있는 모든 ID를 삭제 대기열에 넣고, 기기의 참여 정보와
     * 받아 둔 평균표를 지웁니다. 실제 삭제 요청은 [BenchmarkSync]가 네트워크가 있을 때 보냅니다.
     */
    fun leave(context: Context) = synchronized(lock) {
        val pending = (pendingDeleteIds(context) + idState(context).allIds).distinct()
        prefs(context).edit()
            .clear()
            .putString(KEY_PENDING_DELETE, JSONArray(pending).toString())
            .commit()
        com.digitscore.app.widget.WidgetUseStore.clear(context)
        tableFlow.value = null
        enabledFlow?.value = false
    }

    fun idState(context: Context): ParticipantIds.State {
        val p = prefs(context)
        val current = p.getString(KEY_CURRENT_ID, null)?.let { ParticipantIds.Entry(it, p.getLong(KEY_CURRENT_CREATED, 0L)) }
        val previous = runCatching {
            val array = JSONArray(p.getString(KEY_PREVIOUS_IDS, "[]"))
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                ParticipantIds.Entry(o.getString("id"), o.getLong("created"))
            }
        }.getOrDefault(emptyList())
        return ParticipantIds.State(current, previous)
    }

    /** 30일이 지났으면 ID를 바꾸고 지금 쓸 ID를 돌려줍니다. */
    fun currentIdRotating(context: Context, nowMillis: Long): String = synchronized(lock) {
        val next = ParticipantIds.ensureCurrent(idState(context), nowMillis)
        prefs(context).edit().also { writeIds(it, next) }.commit()
        next.current!!.id
    }

    private fun ParticipantIds.State.allEntries(): List<ParticipantIds.Entry> = listOfNotNull(current) + previous

    private fun writeIds(editor: SharedPreferences.Editor, state: ParticipantIds.State) {
        state.current?.let {
            editor.putString(KEY_CURRENT_ID, it.id).putLong(KEY_CURRENT_CREATED, it.createdAtMillis)
        }
        val array = JSONArray()
        state.previous.forEach { array.put(JSONObject().put("id", it.id).put("created", it.createdAtMillis)) }
        editor.putString(KEY_PREVIOUS_IDS, array.toString())
    }

    fun lastUploadedDate(context: Context): LocalDate? =
        prefs(context).getString(KEY_LAST_UPLOADED, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    fun markUploaded(context: Context, date: LocalDate) {
        prefs(context).edit().putString(KEY_LAST_UPLOADED, date.toString()).apply()
    }

    fun pendingDeleteIds(context: Context): List<String> = runCatching {
        val array = JSONArray(prefs(context).getString(KEY_PENDING_DELETE, "[]"))
        (0 until array.length()).map { array.getString(it) }
    }.getOrDefault(emptyList())

    fun clearPendingDelete(context: Context, sent: Collection<String>) = synchronized(lock) {
        val left = pendingDeleteIds(context).filterNot { it in sent }
        prefs(context).edit().putString(KEY_PENDING_DELETE, JSONArray(left).toString()).commit()
    }

    fun tableFetchedAt(context: Context): Long = prefs(context).getLong(KEY_TABLE_FETCHED, 0L)
    fun tableEtag(context: Context): String? = prefs(context).getString(KEY_TABLE_ETAG, null)

    fun saveTable(context: Context, json: String?, etag: String?, nowMillis: Long) {
        val editor = prefs(context).edit().putLong(KEY_TABLE_FETCHED, nowMillis)
        if (json != null) {
            editor.putString(KEY_TABLE, json)
            tableFlow.value = json
        }
        if (etag != null) editor.putString(KEY_TABLE_ETAG, etag)
        editor.apply()
    }

    /** 받아 둔 평균표 원문. 참여 중이 아니면 null. */
    fun tableJson(context: Context): StateFlow<String?> {
        synchronized(lock) {
            if (!tableLoaded) {
                tableLoaded = true
                tableFlow.value = prefs(context).takeIf { it.getBoolean(KEY_ENABLED, false) }?.getString(KEY_TABLE, null)
            }
        }
        return tableFlow.asStateFlow()
    }
}
