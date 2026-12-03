package com.workouttv.tv

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.util.Log
import com.workouttv.shared.Sync
import fi.iki.elonen.NanoHTTPD
import java.io.DataInputStream

/** Small HTTP server on the home network so the phone can push logs to the TV. */
class TvServer(private val context: Context) : NanoHTTPD(Sync.PORT) {

    private var nsd: NsdManager? = null
    private var registration: NsdManager.RegistrationListener? = null

    fun begin() {
        try {
            start(SOCKET_READ_TIMEOUT, false)
        } catch (e: Exception) {
            Log.e(TAG, "Server failed to start", e)
            return
        }
        advertise()
    }

    fun end() {
        try {
            registration?.let { nsd?.unregisterService(it) }
        } catch (_: Exception) {
        }
        registration = null
        stop()
    }

    private fun advertise() {
        val manager = context.getSystemService(Context.NSD_SERVICE) as NsdManager
        val info = NsdServiceInfo().apply {
            serviceName = Sync.SERVICE_NAME
            serviceType = Sync.SERVICE_TYPE
            port = Sync.PORT
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(info: NsdServiceInfo) { Log.i(TAG, "Advertised as ${info.serviceName}") }
            override fun onRegistrationFailed(info: NsdServiceInfo, code: Int) { Log.w(TAG, "NSD registration failed $code") }
            override fun onServiceUnregistered(info: NsdServiceInfo) {}
            override fun onUnregistrationFailed(info: NsdServiceInfo, code: Int) {}
        }
        manager.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        nsd = manager
        registration = listener
    }

    override fun serve(session: IHTTPSession): Response {
        return try {
            when {
                session.uri == "/ping" ->
                    json(Response.Status.OK, """{"app":"workout-tv","name":"${Build.MODEL.replace("\"", "")}"}""")

                session.uri == "/sync" && session.method == Method.POST -> {
                    // Always read the body first so the connection stays clean.
                    val len = session.headers["content-length"]?.toIntOrNull() ?: 0
                    val bytes = ByteArray(len)
                    DataInputStream(session.inputStream).readFully(bytes)
                    if (session.headers[Sync.HEADER.lowercase()] != TvRepo.pairCode) {
                        json(Response.Status.UNAUTHORIZED, """{"error":"wrong pairing code"}""")
                    } else {
                        val incoming = Sync.decode(String(bytes, Charsets.UTF_8))
                        val merged = TvRepo.mergeFromPhone(incoming)
                        json(Response.Status.OK, Sync.encode(merged))
                    }
                }

                else -> json(Response.Status.NOT_FOUND, """{"error":"not found"}""")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Request failed", e)
            json(Response.Status.INTERNAL_ERROR, """{"error":"server error"}""")
        }
    }

    private fun json(status: Response.Status, body: String): Response =
        newFixedLengthResponse(status, "application/json; charset=utf-8", body)

    companion object { private const val TAG = "TvServer" }
}
