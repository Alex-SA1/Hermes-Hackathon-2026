package com.example.android_client.reflection

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.android_client.R

internal enum class Mood(
    val code: String, val label: String, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int,
) {
    AWFUL("AWFUL", "Awful", R.drawable.ic_mood_awful, R.drawable.ic_mood_awful_filled),
    MEH("MEH", "Meh", R.drawable.ic_mood_meh, R.drawable.ic_mood_meh_filled),
    OKAY("OKAY", "Okay", R.drawable.ic_mood_okay, R.drawable.ic_mood_okay_filled),
    GOOD("GOOD", "Good", R.drawable.ic_mood_good, R.drawable.ic_mood_good_filled),
    GREAT("GREAT", "Great", R.drawable.ic_mood_great, R.drawable.ic_mood_great_filled),
}

/** Five faces. The chosen one turns into a filled orange rounded square. Tapping it again clears it. */
@Composable
internal fun MoodPicker(selected: Mood?, onSelect: (Mood?) -> Unit) {
    Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.SpaceBetween) {
        Mood.entries.forEach { mood ->
            val chosen = mood == selected
            Column(
                Modifier.selectable(chosen, role = Role.RadioButton) { onSelect(mood.takeUnless { chosen }) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Surface(
                    shape = if (chosen) RoundedCornerShape(16.dp) else CircleShape,
                    color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                    contentColor = if (chosen) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(52.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(painterResource(if (chosen) mood.selectedIcon else mood.icon),
                            contentDescription = null, modifier = Modifier.size(28.dp))
                    }
                }
                Text(mood.label, style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
