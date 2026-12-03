package com.workouttv.tv

import androidx.test.core.app.ApplicationProvider
import com.workouttv.shared.AppState
import com.workouttv.shared.ExerciseLog
import com.workouttv.shared.SessionLog
import com.workouttv.shared.SetLog
import com.workouttv.shared.Sync
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.HttpURLConnection
import java.net.URL

/** Phone -> TV over real HTTP on localhost: auth, body reading, merge, and the reply. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class SyncServerTest {
    private fun post(code: String, body: String): Pair<Int, String> {
        val bytes = body.toByteArray(Charsets.UTF_8)
        val c = URL("http://127.0.0.1:${Sync.PORT}/sync").openConnection() as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true
        c.setFixedLengthStreamingMode(bytes.size)
        c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        c.setRequestProperty(Sync.HEADER, code)
        c.outputStream.use { it.write(bytes) }
        val status = c.responseCode
        val text = (if (status == 200) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        return status to text
    }

    @Test fun phoneLogsReachTheTv() {
        TvRepo.init(ApplicationProvider.getApplicationContext())
        val server = TvServer(ApplicationProvider.getApplicationContext())
        server.start()
        try {
            val phone = AppState("2026-11-29", 0, mapOf("2026-11-29" to SessionLog("2026-11-29", "C",
                exercises = mapOf("C_bss" to ExerciseLog(listOf(SetLog(10, 10)), note = "felt good — knees ok")), updatedAt = 99)))
            assertEquals(401, post("000000", Sync.encode(phone)).first)

            val (status, reply) = post(TvRepo.pairCode, Sync.encode(phone))
            assertEquals(200, status)
            val merged = Sync.decode(reply)
            assertEquals("felt good — knees ok", merged.sessions["2026-11-29"]!!.exercises["C_bss"]!!.note)
            assertEquals(10, TvRepo.state.value.sessions["2026-11-29"]!!.exercises["C_bss"]!!.sets[0].reps)
        } finally {
            server.stop()
        }
    }
}
