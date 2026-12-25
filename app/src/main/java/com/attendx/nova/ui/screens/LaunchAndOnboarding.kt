package com.attendx.nova.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.attendx.nova.R
import com.attendx.nova.model.ClassProfile
import com.attendx.nova.ui.components.AttendXBackground
import com.attendx.nova.ui.components.GlassCard
import com.attendx.nova.ui.components.PrimaryPillButton
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.LocalAttendXColors
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.delay

@Composable
fun LaunchIntroScreen(
    onFinished: () -> Unit
) {
    val ext = LocalAttendXColors.current
    val animMode = LocalAnimationMode.current
    val scale = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0.82f) }
    val alpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }

    LaunchedEffect(Unit) {
        if (animMode != AnimationMode.OFF) {
            alpha.animateTo(1f, tween(420))
            scale.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
            delay(650)
        } else {
            delay(250)
        }
        onFinished()
    }

    AttendXBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .scale(scale.value)
                    .alpha(alpha.value),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .border(1.5.dp, ext.accent.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
                ) {
                    Image(
                        painter = painterResource(R.drawable.attendx_logo),
                        contentDescription = stringResource(R.string.cd_attendx_logo),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    text = "ATTENDX NOVA",
                    style = MaterialTheme.typography.displayMedium.copy(
                        letterSpacing = 2.4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = ext.textPrimary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = ext.textSecondary
                )
            }
            TextButton(
                onClick = onFinished,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .testTag("skip_splash_button")
            ) {
                Text("Skip", color = ext.textSecondary)
            }
        }
    }
}

@Composable
fun OnboardingWizardScreen(
    initialProfile: ClassProfile,
    onComplete: (ClassProfile, Boolean) -> Unit,
    onSkip: () -> Unit
) {
    val ext = LocalAttendXColors.current
    var step by remember { mutableIntStateOf(0) }
    var repName by remember { mutableStateOf(initialProfile.repName.takeIf { it != "Class Representative" } ?: "") }
    var institution by remember { mutableStateOf(initialProfile.institution) }
    var department by remember { mutableStateOf(initialProfile.department) }
    var section by remember { mutableStateOf(initialProfile.section.ifBlank { "Section A" }) }
    var semester by remember { mutableStateOf(initialProfile.semester.ifBlank { "Semester 1" }) }
    var year by remember { mutableStateOf(initialProfile.year.ifBlank { "1st Year" }) }
    var tutorName by remember { mutableStateOf(initialProfile.tutorName) }

    AttendXBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 560.dp)
                .align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    IconButton(onClick = { step-- }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = ext.textPrimary
                        )
                    }
                } else {
                    Spacer(Modifier.size(48.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { idx ->
                        Box(
                            modifier = Modifier
                                .height(6.dp)
                                .width(if (idx == step) 26.dp else 8.dp)
                                .clip(CircleShape)
                                .background(if (idx <= step) ext.accent else ext.subtleFill)
                        )
                    }
                }
                TextButton(onClick = onSkip, modifier = Modifier.testTag("skip_onboarding_button")) {
                    Text("Skip", color = ext.textSecondary)
                }
            }

            Spacer(Modifier.height(12.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                modifier = Modifier.weight(1f),
                label = "onboarding_step"
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (currentStep) {
                        0 -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.attendx_logo),
                                    contentDescription = stringResource(R.string.cd_attendx_logo),
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(24.dp))
                                )
                                Spacer(Modifier.height(20.dp))
                                Text(
                                    text = "Welcome to AttendX Nova",
                                    style = MaterialTheme.typography.displayMedium,
                                    color = ext.textPrimary,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Fast, offline-first attendance, timetable, faculty directory, analytics, and report exports for college class representatives.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = ext.textSecondary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            GlassCard {
                                Text("What stays on your device", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                                Spacer(Modifier.height(8.dp))
                                Text("All roster, attendance, timetable, and holiday records are saved locally on this device. No mandatory sign-in or cloud account is required.", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                            }
                            GlassCard {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.accent)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Explore with Sample Class", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                        Text("Loads 12 sample students, 6 faculty, timetable & 18 days of logs so you can test every feature right away.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = { onComplete(initialProfile, true) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("load_sample_onboarding_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.accent)
                                ) {
                                    Text("Load Sample Class")
                                }
                            }
                        }

                        1 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.School, contentDescription = null, tint = ext.accent)
                                Text("Academic Details", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                            }
                            Text("These appear on your dashboard and exported PDF/CSV attendance reports.", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                            GlassCard(contentPadding = PaddingValues(16.dp)) {
                                OutlinedTextField(
                                    value = repName,
                                    onValueChange = { repName = it },
                                    label = { Text("Your Name (Class Rep)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = institution,
                                    onValueChange = { institution = it },
                                    label = { Text("College / Institution") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedTextField(
                                    value = department,
                                    onValueChange = { department = it },
                                    label = { Text("Department (e.g. AI & DS, CSE)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = year,
                                        onValueChange = { year = it },
                                        label = { Text("Year") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = semester,
                                        onValueChange = { semester = it },
                                        label = { Text("Semester") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = section,
                                        onValueChange = { section = it },
                                        label = { Text("Section") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = tutorName,
                                        onValueChange = { tutorName = it },
                                        label = { Text("Class Tutor") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }

                        2 -> {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = StatusPresent)
                                Text("Ready to Launch", style = MaterialTheme.typography.headlineLarge, color = ext.textPrimary)
                            }
                            Text("Review your class workspace summary. You can edit everything later in Settings.", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                            GlassCard {
                                Text("Representative: ${repName.ifBlank { "Class Representative" }}", style = MaterialTheme.typography.titleMedium, color = ext.textPrimary)
                                Spacer(Modifier.height(6.dp))
                                Text("Institution: ${institution.ifBlank { "Not specified" }}", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                                Text("Class: ${listOf(department, section).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "General Class" }}", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                                Text("Academic Term: $year • $semester", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                                if (tutorName.isNotBlank()) {
                                    Text("Tutor: $tutorName", style = MaterialTheme.typography.bodyMedium, color = ext.textSecondary)
                                }
                            }
                            GlassCard {
                                Text("Storage & Privacy", style = MaterialTheme.typography.titleSmall, color = ext.textPrimary)
                                Spacer(Modifier.height(4.dp))
                                Text("• Any records from an earlier AttendX Nova starter install are migrated automatically.\n• Export portable JSON backups anytime from Settings.\n• Zero trackers or embedded credentials.", style = MaterialTheme.typography.bodySmall, color = ext.textSecondary)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            PrimaryPillButton(
                text = if (step < 2) "Continue" else "Launch Dashboard",
                icon = if (step < 2) Icons.AutoMirrored.Rounded.ArrowForward else Icons.Rounded.CheckCircle,
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        onComplete(
                            initialProfile.copy(
                                repName = repName.trim().ifBlank { "Class Representative" },
                                institution = institution.trim(),
                                department = department.trim(),
                                year = year.trim().ifBlank { "1st Year" },
                                semester = semester.trim().ifBlank { "Semester 1" },
                                section = section.trim().ifBlank { "Section A" },
                                tutorName = tutorName.trim()
                            ),
                            false
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_next_button")
            )
        }
    }
}
