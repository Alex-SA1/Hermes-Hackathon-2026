package com.example.android_client.sync

import android.content.Context
import android.util.Log
import com.example.android_client.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.net.URI

/** Foreground cursor hint channel. WorkManager REST catch-up remains authoritative. */
class SyncSocket(private val context: Context) {
    private val client = OkHttpClient()
    private var socket: WebSocket? = null

    fun start(token: String) {
        stop()
        val api = URI(BuildConfig.API_BASE_URL)
        val scheme = if (api.scheme == "https") "wss" else "ws"
        val url = "$scheme://${api.authority}/ws"
        socket = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send("CONNECT\naccept-version:1.2\nhost:${api.host}\nAuthorization:Bearer $token\n\n\u0000")
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val frame = text.trimStart('\n', '\r')
                when {
                    frame.startsWith("CONNECTED") -> {
                        webSocket.send("SUBSCRIBE\nid:relay\ndestination:/user/queue/relay\n\n\u0000")
                    }
                    frame.startsWith("MESSAGE") -> SyncScheduler.signal(context)
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w("ClemSync", "WebSocket disconnected type=${t.javaClass.simpleName}")
            }
        })
    }
    fun stop() { socket?.close(1000, null); socket = null }
}
