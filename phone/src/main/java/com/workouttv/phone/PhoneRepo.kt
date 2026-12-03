package com.workouttv.phone

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.workouttv.shared.AppState
import com.workouttv.shared.Program
import com.workouttv.shared.ProgramLoader
import com.workouttv.shared.SessionLog
import com.workouttv.shared.Sync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDate

enum class LinkPhase { NOT_PAIRED, SEARCHING, CONNECTED, WRONG_CODE, OFFLINE }

data class LinkStatus(
    val phase: LinkPhase = LinkPhase.NOT_PAIRED,
    val host: String? = null,
    val lastSync: Long? = null,
)

/** Keeps the phone's copy of everything and pushes changes to the TV whenever it can reach it. */
object PhoneRepo {
    lateinit var program: Program
        private set
    private lateinit var file: File
    private lateinit var prefs: SharedPreferences
    private lateinit var link: TvLink

    private val _state = MutableStateFlow(AppState(startDate = "2026-11-29"))
    val state: StateFlow<AppState> = _state
    val status = MutableStateFlow(LinkStatus())

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val kick = Channel<Unit>(Channel.CONFLATED)
    private var ready = false

    val pairCode: String? get() = prefs.getString("code", null)
    val host: String? get() = prefs.getString("host", null)
    private val port: Int get() = prefs.getInt("port", Sync.PORT)

    @Synchronized
    fun init(context: Context) {
        if (ready) return
        program = ProgramLoader.load(context)
        file = File(context.filesDir, "state.json")
        prefs = context.getSharedPreferences("phone", Context.MODE_PRIVATE)
        _state.value = try {
            if (file.exists()) Sync.decode(file.readText()) else AppState(startDate = program.startDate)
        } catch (e: Exception) {
            AppState(startDate = program.startDate)
        }
        link = TvLink(context.applicationContext) { h, p ->
            if (h != host || p != port) prefs.edit().putString("host", h).putInt("port", p).apply()
            requestSync()
        }
        updatePhase(null)
        ready = true
        scope.launch {
            while (true) {
                withTimeoutOrNull(15_000) { kick.receive() }
                syncOnce()
            }
        }
    }

    fun onForeground() { link.startDiscovery(); requestSync() }
    fun onBackground() { link.stopDiscovery() }
    fun searchAgain() { link.stopDiscovery(); link.startDiscovery(); requestSync() }
    fun requestSync() { kick.trySend(Unit) }

    fun setPairCode(code: String) {
        prefs.edit().putString("code", code.filter { it.isDigit() }).apply()
        updatePhase(null); requestSync()
    }

    fun setManualHost(h: String) {
        val clean = h.trim().substringBefore(":")
        val p = h.trim().substringAfter(":", "").toIntOrNull() ?: Sync.PORT
        prefs.edit().putString("host", clean.ifBlank { null }).putInt("port", p).apply()
        requestSync()
    }

    fun setStartDate(date: LocalDate) {
        mutate { it.copy(startDate = date.toString(), startDateUpdatedAt = System.currentTimeMillis()) }
    }

    /** Change one day's log. Stamps the time so the TV and phone agree on the newest copy. */
    fun updateSession(date: LocalDate, planId: String, f: (SessionLog) -> SessionLog) {
        mutate { st ->
            val key = date.toString()
            val old = st.sessions[key] ?: SessionLog(date = key, planId = planId)
            val now = System.currentTimeMillis()
            var s = f(old).copy(updatedAt = now)
            if (s.startedAt == null && date == LocalDate.now()) s = s.copy(startedAt = now)
            st.copy(sessions = st.sessions + (key to s))
        }
    }

    @Synchronized
    private fun mutate(f: (AppState) -> AppState) {
        _state.value = f(_state.value)
        save()
        requestSync()
    }

    @Synchronized
    private fun save() {
        val tmp = File(file.parentFile, "state.json.tmp")
        tmp.writeText(Sync.encode(_state.value))
        tmp.renameTo(file)
    }

    private fun updatePhase(phase: LinkPhase?, synced: Boolean = false) {
        val p = phase ?: when {
            pairCode.isNullOrBlank() -> LinkPhase.NOT_PAIRED
            host == null -> LinkPhase.SEARCHING
            else -> status.value.phase.takeIf { it == LinkPhase.CONNECTED || it == LinkPhase.OFFLINE } ?: LinkPhase.SEARCHING
        }
        status.value = status.value.copy(phase = p, host = host, lastSync = if (synced) System.currentTimeMillis() else status.value.lastSync)
    }

    private fun syncOnce() {
        val code = pairCode
        val h = host
        if (code.isNullOrBlank()) { updatePhase(LinkPhase.NOT_PAIRED); return }
        if (h == null) { updatePhase(LinkPhase.SEARCHING); return }
        try {
            val sent = _state.value
            val reply = Sync.decode(TvLink.sync(h, port, code, Sync.encode(sent)))
            synchronized(this) {
                val merged = Sync.merge(_state.value, reply)
                if (merged != _state.value) { _state.value = merged; save() }
            }
            updatePhase(LinkPhase.CONNECTED, synced = true)
        } catch (e: WrongCodeException) {
            updatePhase(LinkPhase.WRONG_CODE)
        } catch (e: Exception) {
            Log.d("PhoneRepo", "TV not reachable: ${e.message}")
            updatePhase(LinkPhase.OFFLINE)
        }
    }
}
