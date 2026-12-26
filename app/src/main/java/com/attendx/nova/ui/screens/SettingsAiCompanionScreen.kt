package com.attendx.nova.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendx.nova.data.CompanionStyle
import com.attendx.nova.ui.components.AttendXBanner
import com.attendx.nova.ui.components.CompanionBadgeAvatar
import com.attendx.nova.ui.components.FeedbackSeverity
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusLeave

/**
 * AI Companion style selector matching Reference Images 9–10.
 * 2-column grid for Alex, Aria, Cypher, Dot, and None; wired directly to NovaChatFab/Sheet.
 */
@Composable
fun SettingsAiCompanionScreen(
    selectedCompanionId: String,
    backendConfigured: Boolean,
    onBack: () -> Unit,
    onSelectCompanion: (CompanionStyle) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val active = CompanionStyle.fromId(selectedCompanionId)

    SettingsSubpageScaffold(
        title = "AI Companion",
        subtitle = "Assistant persona & floating button style",
        badge = active.displayName,
        badgeColor = Color(active.accentHex),
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_ai_companion_screen"
    ) {
        item {
            AttendXBanner(
                visible = !backendConfigured,
                title = "AI setup required",
                message = "Nova Assistant needs Firebase AI Logic and App Check configured for this project before cloud chat can respond. All attendance features work normally offline.",
                severity = FeedbackSeverity.WARNING,
                testTag = "ai_companion_config_banner"
            )
        }

        // Active companion preview card
        item {
            GlassCard(
                borderColor = Color(active.accentHex).copy(alpha = 0.55f),
                containerColor = ext.glassSurfaceElevated
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    CompanionBadgeAvatar(companion = active, size = 58.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (active.isEnabled) "${active.displayName} • Active" else "Assistant Disabled",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = ext.textPrimary
                        )
                        Text(active.tagline, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                        Spacer(Modifier.height(2.dp))
                        StatusPill(
                            text = if (backendConfigured) "Gemini AI Ready" else "AI Unavailable",
                            color = if (backendConfigured) Color(active.accentHex) else StatusLeave,
                            icon = if (backendConfigured) Icons.Rounded.AutoAwesome else Icons.Rounded.CloudOff
                        )
                    }
                }
            }
        }

        item {
            SettingsSectionLabel("Choose Style")
        }

        // 2-column grid of all 5 CompanionStyles
        val rows = CompanionStyle.entries.chunked(2)
        rows.forEach { pair ->
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    pair.forEach { style ->
                        val isSelected = style == active
                        CompanionSelectionCard(
                            style = style,
                            selected = isSelected,
                            onClick = { onSelectCompanion(style) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Firebase AI Logic & privacy notice
        item {
            SettingsInfoBanner(
                icon = Icons.Rounded.AutoAwesome,
                tint = if (backendConfigured) Color(active.accentHex) else StatusLeave,
                text = "Nova Assistant runs on Gemini via Firebase AI Logic with App Check protection—no Gemini API key is stored in the app. " +
                    "Student rosters and attendance logs are never sent automatically. Selecting \"None\" hides the floating assistant button without affecting attendance features."
            )
        }
    }
}

@Composable
private fun CompanionSelectionCard(
    style: CompanionStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalAttendXColors.current
    val primary = Color(style.accentHex)
    val secondary = Color(style.secondaryHex)
    val bgBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(primary.copy(alpha = 0.34f), secondary.copy(alpha = 0.22f))
        )
    } else {
        Brush.linearGradient(
            colors = listOf(ext.glassSurface, ext.glassSurface)
        )
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bgBrush)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) primary else ext.glassBorder,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(14.dp)
            .semantics {
                this.selected = selected
                contentDescription = "${style.displayName}, ${style.roleLabel}. ${if (selected) "Selected" else "Tap to select"}"
            }
            .testTag("companion_card_${style.id.lowercase()}")
    ) {
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            }
        }
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Spacer(Modifier.height(2.dp))
            CompanionBadgeAvatar(companion = style, size = 56.dp)
            Text(
                text = style.displayName,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = ext.textPrimary
            )
            StatusPill(text = style.roleLabel, color = if (selected) primary else ext.textSecondary)
            Text(
                text = style.tagline,
                style = MaterialTheme.typography.bodySmall,
                color = ext.textSecondary,
                maxLines = 2
            )
        }
    }
}
