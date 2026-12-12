package com.example.android_client.apps

import android.content.Context
import android.content.pm.PackageManager
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val ICON_SIZE_PX = 96

private object AppIconCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    fun put(packageName: String, bitmap: ImageBitmap) {
        cache.put(packageName, bitmap)
    }
}

/** Displays the installed Android app icon, or a warm letter badge when unavailable (e.g. Demo mode). */
@Composable
internal fun AppIcon(app: TrackedApp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val packageName = app.externalAppId.takeIf { app.platform == AppPlatform.ANDROID }
    val icon by produceState(initialValue = packageName?.let(AppIconCache::get), key1 = packageName) {
        if (packageName != null && value == null) {
            value = withContext(Dispatchers.IO) { loadAppIcon(context, packageName) }
        }
    }
    val shape = RoundedCornerShape(10.dp)
    if (icon != null) {
        Image(
            bitmap = icon!!,
            contentDescription = null,
            modifier = modifier.size(40.dp).clip(shape),
        )
    } else {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shape = shape,
            modifier = modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = app.displayName.trim().firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

private fun loadAppIcon(context: Context, packageName: String): ImageBitmap? {
    AppIconCache.get(packageName)?.let { return it }
    val drawable = try {
        context.packageManager.getApplicationIcon(packageName)
    } catch (_: PackageManager.NameNotFoundException) {
        return null
    }
    val bitmap = drawable.toBitmap(ICON_SIZE_PX, ICON_SIZE_PX).asImageBitmap()
    AppIconCache.put(packageName, bitmap)
    return bitmap
}
