package com.unboundapex.octalink.data.sparring.record

import android.content.Context

/** 가상 스파링 기록·설정 — 휴대폰 안(SharedPreferences "sparring")에만. 서버로 보내지 않는다. */
class SparringStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("sparring", Context.MODE_PRIVATE)

    fun records(): List<SparringRecord> = RecordCodec.decode(prefs.getString(KEY_RECORDS, null))

    fun add(r: SparringRecord) {
        prefs.edit().putString(KEY_RECORDS, RecordCodec.encode(RecordCodec.append(records(), r))).apply()
    }

    /** 가장 최근 기록의 두려움 점수(후)만 고쳐 저장한다. */
    fun setLatestFearAfter(v: Int?) {
        prefs.edit().putString(KEY_RECORDS, RecordCodec.encode(RecordCodec.withLatestFearAfter(records(), v))).apply()
    }

    var soundOn: Boolean
        get() = prefs.getBoolean("sound", true)
        set(v) { prefs.edit().putBoolean("sound", v).apply() }

    var vibrationOn: Boolean
        get() = prefs.getBoolean("vibration", true)
        set(v) { prefs.edit().putBoolean("vibration", v).apply() }

    /** 첫 실행 안내("실제 스파링은 체육관 규칙과 코치님 지시가 먼저")를 봤는지. */
    var noticeSeen: Boolean
        get() = prefs.getBoolean("notice_seen", false)
        set(v) { prefs.edit().putBoolean("notice_seen", v).apply() }

    private companion object {
        const val KEY_RECORDS = "records"
    }
}
