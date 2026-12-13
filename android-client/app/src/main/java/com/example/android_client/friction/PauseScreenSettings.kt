package com.example.android_client.friction

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.android_client.ui.components.ClemScreen
import com.example.android_client.ui.components.SectionCard
import com.example.android_client.ui.components.SectionTone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun PauseScreenSettings(userId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val preferences = remember(userId) { FrictionPreferences(context, userId) }
    val scope = rememberCoroutineScope()
    var customization by remember(userId) { mutableStateOf(preferences.personalization()) }
    var note by remember(userId) { mutableStateOf(customization.note) }
    var error by remember { mutableStateOf("") }
    val choosePhoto = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val saved = withContext(Dispatchers.IO) { preferences.savePhoto(uri) }
            error = if (saved) "" else "Could not use that photo. Choose an image under 5 MB."
            customization = preferences.personalization()
            if (saved) InterventionService.startIfReady(context)
        }
    }
    ClemScreen(title = "Pause screen", onBack = onBack) {
        SectionCard(
            SectionTone.PROGRESS, Icons.Rounded.Wallpaper, "Your pause screen",
            "Shown when a 15-minute pause starts",
        ) {
        Text("Your photo and message stay on this phone.")
        Spacer(Modifier.height(12.dp))
        val bitmap = remember(customization.photoPath, customization.revision) {
            customization.photoPath?.let { path ->
                BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = 4 })
                    ?.asImageBitmap()
            }
        }
        if (bitmap != null) {
            Image(bitmap, contentDescription = "Selected pause photo", contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(180.dp))
        }
        Button(onClick = { choosePhoto.launch("image/*") }, modifier = Modifier.fillMaxWidth()) {
            Text(if (bitmap == null) "Choose a photo" else "Change photo")
        }
        if (customization.photoPath != null) {
            OutlinedButton(onClick = {
                preferences.removePhoto()
                customization = preferences.personalization()
                InterventionService.startIfReady(context)
            }, modifier = Modifier.fillMaxWidth()) { Text("Remove photo") }
        }
        OutlinedTextField(value = note, onValueChange = { note = it.take(160) },
            label = { Text("Message to future you") }, modifier = Modifier.fillMaxWidth(),
            supportingText = { Text("${note.length}/160") })
        Button(onClick = {
            preferences.saveNote(note)
            customization = preferences.personalization()
            InterventionService.startIfReady(context)
            error = "Saved on this phone"
        }, modifier = Modifier.fillMaxWidth()) { Text("Save message") }
        if (error.isNotBlank()) Text(error)
        }
    }
}
