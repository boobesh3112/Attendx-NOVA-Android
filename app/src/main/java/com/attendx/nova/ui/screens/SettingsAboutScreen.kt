package com.attendx.nova.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.attendx.nova.R
import com.attendx.nova.data.AttendXMetadata
import com.attendx.nova.data.DeviceCapabilities
import com.attendx.nova.model.SecondaryRoute
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.SettingsIconTile
import com.attendx.nova.ui.components.SettingsInfoBanner
import com.attendx.nova.ui.components.SettingsSectionLabel
import com.attendx.nova.ui.components.SettingsSubpageScaffold
import com.attendx.nova.ui.components.StatusPill
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusLeave

/**
 * About AttendX subpage matching Reference Image 13.
 * Uses supplied AttendX logo, dynamic PackageManager version info, confirmed GitHub repo metadata,
 * real Android Share/Browser intents with graceful fallback, Help Center, and compact navigation specs.
 */
@Composable
fun SettingsAboutScreen(
    onBack: () -> Unit,
    onOpenSecondary: (SecondaryRoute) -> Unit,
    contentPadding: PaddingValues
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val context = LocalContext.current
    val versionInfo = remember(context) { DeviceCapabilities.readVersionInfo(context) }
    var helpExpanded by remember { mutableStateOf(false) }
    var intentError by remember { mutableStateOf<String?>(null) }

    fun openExternal(url: String) {
        intentError = null
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
        runCatching { context.startActivity(intent) }.onFailure {
            intentError = "No browser app found to open $url"
        }
    }

    SettingsSubpageScaffold(
        title = "About AttendX",
        subtitle = "Version, creator & open-source links",
        onBack = onBack,
        contentPadding = contentPadding,
        testTag = "settings_about_screen"
    ) {
        if (intentError != null) {
            item {
                SettingsInfoBanner(text = intentError.orEmpty(), tint = StatusLeave)
            }
        }

        // App Branding & Built with Passion Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                ext.accentContainer.copy(alpha = 0.28f),
                                AccentPink.copy(alpha = 0.14f),
                                ext.glassSurface
                            )
                        )
                    )
                    .border(1.dp, ext.accent.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.attendx_logo),
                        contentDescription = "AttendX Nova logo",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(20.dp))
                    )
                    Text(
                        text = "AttendX Nova",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = ext.textPrimary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        StatusPill(text = "Built with Passion", color = AccentPink, icon = Icons.Rounded.Favorite)
                        StatusPill(text = "v${versionInfo.versionName} (${versionInfo.versionCode})", color = ext.accent)
                    }
                    Text(
                        text = "Offline-first attendance, timetable & analytics manager for college class representatives.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.textSecondary,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
        }

        // Creator & GitHub Repository Card
        item {
            SettingsSectionLabel("Creator & Source")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Code, tint = ext.accent, size = 44.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(AttendXMetadata.OFFICIAL_CREATOR, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold), color = ext.textPrimary)
                        Text(AttendXMetadata.OFFICIAL_REPO_NAME, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { openExternal(AttendXMetadata.OFFICIAL_REPO_URL) },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.accentContainer, contentColor = Color.White),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("about_open_github_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open GitHub")
                    }
                    OutlinedButton(
                        onClick = { openExternal(AttendXMetadata.OFFICIAL_PROFILE_URL) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("about_open_profile_button")
                    ) {
                        Text("Profile")
                    }
                }
            }
        }

        // Share & Help Center
        item {
            SettingsSectionLabel("Community & Support")
            Spacer(Modifier.height(6.dp))
            GlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            intentError = null
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "${AttendXMetadata.SHARE_TEXT}\n${AttendXMetadata.OFFICIAL_REPO_URL}")
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "Share AttendX Nova")) }
                                .onFailure { intentError = "No app available to share." }
                        }
                        .padding(vertical = 8.dp)
                        .testTag("about_share_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.Share, tint = ext.accent, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Share AttendX Nova", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Tell fellow Class Reps", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { helpExpanded = !helpExpanded }
                        .padding(vertical = 8.dp)
                        .testTag("about_help_center_toggle"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsIconTile(Icons.Rounded.HelpOutline, tint = ext.accent, size = 40.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Help Center", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                        Text("Local backups, navigation & troubleshooting", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                    }
                    Icon(
                        if (helpExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = ext.textSecondary
                    )
                }

                AnimatedVisibility(
                    visible = helpExpanded,
                    enter = fadeIn(tween(if (animMode == AnimationMode.OFF) 0 else 160)),
                    exit = fadeOut(tween(if (animMode == AnimationMode.OFF) 0 else 120))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp, bottom = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(ext.backgroundBottom.copy(alpha = 0.5f))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text("• Where are Students, Faculty & Reports? Open the More tab in the bottom dock.", style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                        Text("• How do I move data to a new phone? Use Data & Backup → Backup Data (JSON) and restore it on the other device.", style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                        Text("• Why is Nova AI unavailable? No Gemini API key is shipped in this app until a secure backend proxy is connected.", style = MaterialTheme.typography.bodySmall, color = ext.textPrimary)
                    }
                }

                HorizontalDivider(color = ext.glassBorder.copy(alpha = 0.35f), modifier = Modifier.padding(vertical = 6.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { onOpenSecondary(SecondaryRoute.PRIVACY_POLICY) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Policy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Privacy")
                    }
                    OutlinedButton(
                        onClick = { onOpenSecondary(SecondaryRoute.TERMS_CONDITIONS) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Terms")
                    }
                }
            }
        }

        // Compact Navigation & Build Specs
        item {
            SettingsSectionLabel("Navigation & Build Specs")
            Spacer(Modifier.height(6.dp))
            GlassCard(contentPadding = PaddingValues(14.dp)) {
                SpecRow("Primary Dock", "5 tabs (Home, Mark, Schedule, More, Settings)")
                SpecRow("More Hub", "Students, Faculty, Reports, Calendar, Holidays, Export")
                SpecRow("Data Mode", "Local-first (SharedPreferences JSON)")
                SpecRow("Android API", "${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                SpecRow("Package", context.packageName)
            }
        }
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    val ext = LocalAttendXColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MonoNumericStyle.copy(color = ext.textPrimary), maxLines = 1)
    }
}
