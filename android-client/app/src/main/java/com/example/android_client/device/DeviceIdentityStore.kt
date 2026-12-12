package com.example.android_client.device

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

data class DeviceDescriptor(
    val installationId: String,
    val platform: String,
    val deviceType: String,
    val displayName: String,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("installationId", installationId)
        .put("platform", platform)
        .put("deviceType", deviceType)
        .put("displayName", displayName)
}

class DeviceIdentityStore(context: Context) {
    private val preferences = context.getSharedPreferences("device_identity", Context.MODE_PRIVATE)
    private val resources = context.resources

    suspend fun descriptor(): DeviceDescriptor = withContext(Dispatchers.IO) {
        val installationId = synchronized(this@DeviceIdentityStore) {
            preferences.getString("installation_id", null) ?: UUID.randomUUID().toString().also {
                check(preferences.edit().putString("installation_id", it).commit()) {
                    "Could not save this installation's device ID"
                }
            }
        }
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val name = when {
            model.isBlank() -> "Android device"
            manufacturer.isBlank() || model.startsWith(manufacturer, ignoreCase = true) -> model
            else -> "$manufacturer $model"
        }.take(100)
        DeviceDescriptor(installationId, "ANDROID",
            if (resources.configuration.smallestScreenWidthDp >= 600) "TABLET" else "PHONE", name)
    }
}
