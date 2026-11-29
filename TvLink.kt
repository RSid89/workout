package com.workouttv.phone

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import com.workouttv.shared.Sync
import java.net.HttpURLConnection
import java.net.URL

class WrongCodeException : Exception("Wrong pairing code")

/** Finds the TV on the home Wi-Fi (mDNS) and talks to it over plain HTTP. */
class TvLink(private val context: Context, private val onFound: (host: String, port: Int) -> Unit) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager
    private var listener: NsdManager.DiscoveryListener? = null
    private var lock: WifiManager.MulticastLock? = null
    private var resolving = false

    fun startDiscovery() {
        if (listener != null) return
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        lock = wifi.createMulticastLock("workouttv").apply { setReferenceCounted(false); acquire() }
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) { Log.w(TAG, "Discovery failed $errorCode") }
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onServiceFound(info: NsdServiceInfo) {
                if (!info.serviceName.startsWith(Sync.SERVICE_NAME) || resolving) return
                resolving = true
                @Suppress("DEPRECATION")
                nsd.resolveService(info, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) { resolving = false }
                    override fun onServiceResolved(info: NsdServiceInfo) {
                        resolving = false
                        @Suppress("DEPRECATION")
                        val host = info.host?.hostAddress ?: return
                        onFound(host, info.port)
                    }
                })
            }
        }
        try {
            nsd.discoverServices(Sync.SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, l)
            listener = l
        } catch (e: Exception) {
            Log.w(TAG, "Could not start discovery", e)
        }
    }

    fun stopDiscovery() {
        listener?.let { runCatching { nsd.stopServiceDiscovery(it) } }
        listener = null
        lock?.let { runCatching { it.release() } }
        lock = null
    }

    companion object {
        private const val TAG = "TvLink"

        /** POST our state, get the merged state back. Blocking: call off the main thread. */
        fun sync(host: String, port: Int, code: String, body: String): String {
            val bytes = body.toByteArray(Charsets.UTF_8)
            val c = URL("http://$host:$port/sync").openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"
                c.connectTimeout = 3000
                c.readTimeout = 6000
                c.doOutput = true
                c.setFixedLengthStreamingMode(bytes.size)
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.setRequestProperty(Sync.HEADER, code)
                c.outputStream.use { it.write(bytes) }
                if (c.responseCode == 401) throw WrongCodeException()
                if (c.responseCode != 200) throw Exception("TV replied ${c.responseCode}")
                return c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                c.disconnect()
            }
        }
    }
}
