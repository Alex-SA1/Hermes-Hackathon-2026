package com.example.android_client.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.android_client.ui.theme.ClemTheme

/** What a section is about. The colour follows the meaning, not the screen. */
enum class SectionTone { PROGRESS, GOOD, WARNING, RISK }

@Composable
private fun SectionTone.color() = when (this) {
    SectionTone.PROGRESS -> MaterialTheme.colorScheme.primaryContainer
    SectionTone.GOOD -> MaterialTheme.colorScheme.tertiaryContainer
    SectionTone.WARNING -> ClemTheme.colors.warningContainer
    SectionTone.RISK -> MaterialTheme.colorScheme.errorContainer
}

/** How much of the tone shows through the card. Low, so sections stay calm and text stays readable. */
private const val TINT = 0.4f

@Composable
fun SectionCard(
    tone: SectionTone,
    icon: ImageVector,
    title: String,
    hint: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val color = lerp(MaterialTheme.colorScheme.surface, tone.color(), TINT)
    val body: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(color = tone.color(), shape = CircleShape, modifier = Modifier.size(40.dp)) {
                    Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null) }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
    if (onClick == null) {
        Surface(color = color, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth(), content = body)
    } else {
        Surface(onClick, color = color, shape = MaterialTheme.shapes.large, modifier = modifier.fillMaxWidth(), content = body)
    }
}
