package com.example.android_client.friction

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

/** Small, device-only intervention preferences. The selected image is copied into private storage. */
class FrictionPreferences(private val context: Context, userId: String) {
    private val preferences = context.getSharedPreferences("friction-options-$userId", Context.MODE_PRIVATE)
    private val photoFile = File(context.filesDir, "pause-photo-$userId")

    data class PausePersonalization(val note: String, val photoPath: String?, val revision: Int = 0)

    fun personalization() = PausePersonalization(
        preferences.getString("note", "").orEmpty(),
        photoFile.takeIf { it.isFile }?.absolutePath,
        preferences.getInt("photoRevision", 0),
    )

    fun saveNote(note: String) {
        preferences.edit().putString("note", note.trim().take(160)).apply()
    }

    fun savePhoto(uri: Uri): Boolean {
        val temporary = File(context.filesDir, "${photoFile.name}.tmp")
        return try {
            val source = context.contentResolver.openInputStream(uri) ?: return false
            source.use { input ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > 5_000_000L) throw IllegalArgumentException("Photo is larger than 5 MB")
                        output.write(buffer, 0, read)
                    }
                }
            }
            if (temporary.length() == 0L) throw IllegalArgumentException("Photo is empty")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(temporary.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("Not an image")
            temporary.copyTo(photoFile, overwrite = true)
            temporary.delete()
            bumpPhotoRevision()
            true
        } catch (_: Exception) {
            temporary.delete()
            false
        }
    }

    fun removePhoto() {
        photoFile.delete()
        bumpPhotoRevision()
    }

    private fun bumpPhotoRevision() {
        preferences.edit().putInt("photoRevision", preferences.getInt("photoRevision", 0) + 1).apply()
    }

    /** One opening takes 30 seconds; each additional opening on the same local day adds 30. */
    fun upcomingOpening(today: LocalDate = LocalDate.now()): Int {
        val date = today.toString()
        return if (preferences.getString("openingDate", null) == date)
            preferences.getInt("openingCount", 0) + 1 else 1
    }

    fun recordUnlock(today: LocalDate = LocalDate.now()) {
        val date = today.toString()
        val next = upcomingOpening(today)
        preferences.edit().putString("openingDate", date).putInt("openingCount", next).apply()
    }

    fun nextChallenge(): Int {
        val index = preferences.getInt("challengeCursor", 0) % ChallengeKind.entries.size
        preferences.edit().putInt("challengeCursor", index + 1).apply()
        return index
    }
}
