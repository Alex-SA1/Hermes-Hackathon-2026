package com.example.android_client.sync

import android.util.Log
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.network.ApiClient
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONObject

class SyncMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] == "relay") SyncScheduler.signal(applicationContext)
    }
    override fun onNewToken(token: String) {
        registerToken(token)
    }
    private fun registerToken(pushToken: String) {
        val session = SecureSessionStore(applicationContext).read() ?: return
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ApiClient().request("PUT", "/api/v1/devices/current/push-token",
                    JSONObject().put("token", pushToken), bearer = session)
            } catch (ex: Exception) {
                Log.w("ClemSync", "push token registration failed type=${ex.javaClass.simpleName}")
            }
        }
    }
}
