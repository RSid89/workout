package com.workouttv.shared

import kotlinx.serialization.json.Json

/**
 * Phone <-> TV protocol (home Wi-Fi only, no cloud):
 *  - The TV advertises itself with Android NSD (mDNS) as SERVICE_TYPE on PORT.
 *  - GET  /ping  -> {"app":"workout-tv","name":"..."}            (no code needed)
 *  - POST /sync  -> body: phone's AppState, reply: merged AppState  (needs pair code header)
 * Each session is merged by its updatedAt timestamp, so both sides converge.
 */
object Sync {
    const val SERVICE_TYPE = "_workouttv._tcp."
    const val SERVICE_NAME = "WorkoutTV"
    const val PORT = 8765
    const val HEADER = "X-Pair-Code"

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun merge(a: AppState, b: AppState): AppState {
        val sessions = HashMap(a.sessions)
        for ((date, s) in b.sessions) {
            val mine = sessions[date]
            if (mine == null || s.updatedAt > mine.updatedAt) sessions[date] = s
        }
        val newer = if (b.startDateUpdatedAt > a.startDateUpdatedAt) b else a
        return AppState(newer.startDate, newer.startDateUpdatedAt, sessions)
    }

    fun encode(s: AppState): String = json.encodeToString(AppState.serializer(), s)
    fun decode(s: String): AppState = json.decodeFromString(AppState.serializer(), s)
}
