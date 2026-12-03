package com.workouttv.tv

import android.content.Context
import android.util.Log
import com.workouttv.shared.AppState
import com.workouttv.shared.Program
import com.workouttv.shared.ProgramLoader
import com.workouttv.shared.Sync
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface
import kotlin.random.Random

/** The TV is the hub: it keeps the schedule and the full history, and the phone syncs into it. */
object TvRepo {
    lateinit var program: Program
        private set
    lateinit var pairCode: String
        private set

    private lateinit var file: File
    private val _state = MutableStateFlow(AppState(startDate = "2026-11-29"))
    val state: StateFlow<AppState> = _state

    /** Whether this TV lets apps shrink to a picture-in-picture corner window. */
    var pipSupported = false

    /** Last time the phone synced (epoch ms), for the "Live from phone" chip. */
    val lastPhoneSync = MutableStateFlow<Long?>(null)

    private var ready = false

    @Synchronized
    fun init(context: Context) {
        if (ready) return
        program = ProgramLoader.load(context)
        file = File(context.filesDir, "state.json")
        val prefs = context.getSharedPreferences("tv", Context.MODE_PRIVATE)
        pairCode = prefs.getString("pairCode", null) ?: Random.nextInt(100000, 999999).toString().also {
            prefs.edit().putString("pairCode", it).apply()
        }
        _state.value = try {
            if (file.exists()) Sync.decode(file.readText()) else AppState(startDate = program.startDate)
        } catch (e: Exception) {
            Log.e("TvRepo", "Could not read state, starting fresh", e)
            AppState(startDate = program.startDate)
        }
        ready = true
    }

    /** Merge what the phone sent and return the combined state. */
    @Synchronized
    fun mergeFromPhone(incoming: AppState): AppState {
        val merged = Sync.merge(_state.value, incoming)
        if (merged != _state.value) {
            _state.value = merged
            save()
        }
        lastPhoneSync.value = System.currentTimeMillis()
        return merged
    }

    private fun save() {
        val tmp = File(file.parentFile, "state.json.tmp")
        tmp.writeText(Sync.encode(_state.value))
        tmp.renameTo(file)
    }

    fun ipAddress(): String = try {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .firstOrNull { it is Inet4Address && it.isSiteLocalAddress }
            ?.hostAddress ?: "unknown"
    } catch (e: Exception) {
        "unknown"
    }
}
