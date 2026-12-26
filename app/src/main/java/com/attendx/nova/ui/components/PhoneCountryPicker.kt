package com.attendx.nova.ui.components

import android.graphics.Paint
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.PaintCompat
import com.attendx.nova.data.CountryPhoneInfo
import com.attendx.nova.data.PhoneRegionHelper
import com.attendx.nova.ui.theme.AccentPink
import com.attendx.nova.ui.theme.AnimationMode
import com.attendx.nova.ui.theme.LocalAnimationMode
import com.attendx.nova.ui.theme.MonoNumericStyle
import com.attendx.nova.ui.theme.StatusAbsent
import com.attendx.nova.ui.theme.StatusLeave
import com.attendx.nova.ui.theme.StatusPresent
import kotlinx.coroutines.launch

/**
 * Displays a crisp country flag emoji when the device font supports the glyph,
 * gracefully falling back to a readable ISO-2 text badge when unavailable.
 */
@Composable
fun CountryFlagBadge(
    isoCode: String,
    flagEmoji: String,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    val canRenderFlag = remember(flagEmoji) {
        if (flagEmoji.isBlank()) {
            false
        } else {
            runCatching { PaintCompat.hasGlyph(Paint(), flagEmoji) }.getOrDefault(false)
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(if (canRenderFlag) Color.White.copy(alpha = 0.08f) else Color(0xFF3A1E63))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (canRenderFlag) {
            Text(
                text = flagEmoji,
                fontSize = (size.value * 0.58f).sp,
                maxLines = 1
            )
        } else {
            Text(
                text = isoCode.uppercase().take(2),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (size.value * 0.36f).sp
                ),
                color = Color(0xFFE9DDFF),
                maxLines = 1
            )
        }
    }
}

/**
 * Unified AttendX Nova glass-style phone number field with an inline country selector
 * (flag + calling code + dropdown chevron) and national phone number entry.
 */
@Composable
fun CountryPhoneInputField(
    selectedCountry: CountryPhoneInfo?,
    nationalNumber: String,
    onNationalNumberChange: (String) -> Unit,
    onOpenCountryPicker: () -> Unit,
    enabled: Boolean,
    isValid: Boolean,
    errorText: String?,
    helperHint: String?,
    helperHintIsWarning: Boolean = false,
    focusRequester: FocusRequester,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    selectorTestTag: String = "country_selector_button",
    inputTestTag: String = "phone_number_input",
    errorTestTag: String = "phone_number_error"
) {
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()

    val borderColor = when {
        errorText != null -> StatusAbsent
        isFocused -> Color(0xFFA855F7)
        else -> Color.White.copy(alpha = 0.18f)
    }
    val containerColor = when {
        errorText != null -> Color(0xFF2B1033)
        isFocused -> Color(0xFF24113D)
        else -> Color(0xFF1A0C2E)
    }

    val hintEnter = if (animMode == AnimationMode.OFF) EnterTransition.None
    else fadeIn(tween(180)) + expandVertically(tween(200, easing = FastOutSlowInEasing))
    val hintExit = if (animMode == AnimationMode.OFF) ExitTransition.None
    else fadeOut(tween(140)) + shrinkVertically(tween(160, easing = FastOutSlowInEasing))

    Column(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = containerColor,
            border = BorderStroke(if (isFocused || errorText != null) 1.5.dp else 1.dp, borderColor),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp)
            ) {
                // Country selector button with >= 48dp touch target
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = enabled, onClick = onOpenCountryPicker)
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = if (selectedCountry != null) {
                                "Selected country: ${selectedCountry.name}, calling code ${selectedCountry.callingCode}. Double tap to change country."
                            } else {
                                "No country selected. Double tap to select country calling code."
                            }
                        }
                        .testTag(selectorTestTag)
                ) {
                    if (selectedCountry != null) {
                        CountryFlagBadge(
                            isoCode = selectedCountry.isoCode,
                            flagEmoji = selectedCountry.flagEmoji,
                            size = 24.dp
                        )
                        Text(
                            text = selectedCountry.callingCode,
                            style = MonoNumericStyle.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Public,
                            contentDescription = null,
                            tint = Color(0xFFD2BBFF),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Code",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                            color = Color(0xFFD2BBFF),
                            maxLines = 1
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = null,
                        tint = Color(0xFFB5A3D1),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(28.dp)
                        .background(Color.White.copy(alpha = 0.14f))
                )

                Spacer(Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (nationalNumber.isEmpty()) {
                        Text(
                            text = selectedCountry?.exampleNationalNumber ?: "Select country",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color(0xFF8C7AA8),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextField(
                        value = nationalNumber,
                        onValueChange = onNationalNumberChange,
                        enabled = enabled,
                        singleLine = true,
                        textStyle = MonoNumericStyle.copy(
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        cursorBrush = SolidColor(Color(0xFFD2BBFF)),
                        interactionSource = interactionSource,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onDone() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focusRequester)
                            .fieldValidationSemantics(errorText)
                            .semantics {
                                contentDescription = if (selectedCountry != null) {
                                    "Phone number for ${selectedCountry.name}"
                                } else {
                                    "Phone number"
                                }
                            }
                            .testTag(inputTestTag)
                    )
                }

                if (isValid && errorText == null) {
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Valid phone number",
                        tint = StatusPresent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        AnimatedVisibility(visible = !helperHint.isNullOrBlank() && errorText == null, enter = hintEnter, exit = hintExit) {
            if (!helperHint.isNullOrBlank()) {
                val hintTint = if (helperHintIsWarning) StatusLeave else Color(0xFFD2BBFF)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, start = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = hintTint,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = helperHint,
                        style = MaterialTheme.typography.labelSmall,
                        color = hintTint
                    )
                }
            }
        }

        AttendXInlineError(errorText = errorText, testTag = errorTestTag)
    }
}

/**
 * Searchable bottom-anchored country & territory picker dialog styled in AttendX Nova's
 * dark-purple glass system. Supports searching by country name, ISO code, or calling code.
 */
@Composable
fun CountryPickerDialog(
    selectedIso: String?,
    onSelect: (CountryPhoneInfo) -> Unit,
    onDismiss: () -> Unit,
    countries: List<CountryPhoneInfo> = PhoneRegionHelper.allCountries
) {
    val animMode = MotionPolicy.resolveEffectiveMode(LocalAnimationMode.current, rememberSystemAnimatorScale())
    var query by remember { mutableStateOf("") }
    val filtered = remember(query, countries) { PhoneRegionHelper.search(query, countries) }

    val enterAlpha = remember { Animatable(if (animMode == AnimationMode.OFF) 1f else 0f) }
    val enterOffsetY = remember { Animatable(if (animMode == AnimationMode.OFF) 0f else 48f) }

    LaunchedEffect(animMode) {
        if (animMode == AnimationMode.OFF) {
            enterAlpha.snapTo(1f)
            enterOffsetY.snapTo(0f)
        } else {
            val dur = if (animMode == AnimationMode.HIGH) 260 else 190
            launch { enterAlpha.animateTo(1f, tween(dur, easing = FastOutSlowInEasing)) }
            launch {
                if (animMode == AnimationMode.HIGH) {
                    enterOffsetY.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 420f))
                } else {
                    enterOffsetY.animateTo(0f, tween(dur, easing = FastOutSlowInEasing))
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f * enterAlpha.value))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .imePadding()
                .navigationBarsPadding(),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
                color = Color(0xFA1B0D31),
                border = BorderStroke(1.dp, Color(0xFFA855F7).copy(alpha = 0.30f)),
                shadowElevation = 18.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(min = 320.dp, max = 560.dp)
                    .graphicsLayer {
                        alpha = enterAlpha.value
                        translationY = enterOffsetY.value
                    }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .testTag("country_picker_dialog")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 8.dp)
                ) {
                    // Subtle handle indicator
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f))
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Select Country or Territory",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                                modifier = Modifier.semantics { heading() }
                            )
                            Text(
                                text = "${filtered.size} ${if (filtered.size == 1) "region" else "regions"} available",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB5A3D1)
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("country_picker_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close country picker",
                                tint = Color(0xFFD2BBFF)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Search name, ISO code, or +code") },
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color(0xFFD2BBFF)
                            )
                        },
                        trailingIcon = if (query.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { query = "" },
                                    modifier = Modifier.testTag("country_picker_clear_search")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = "Clear search",
                                        tint = Color(0xFFB5A3D1)
                                    )
                                }
                            }
                        } else null,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFF261243),
                            unfocusedContainerColor = Color(0xFF22103B),
                            focusedBorderColor = Color(0xFFA855F7),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedPlaceholderColor = Color(0xFF8C7AA8),
                            unfocusedPlaceholderColor = Color(0xFF8C7AA8)
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("country_picker_search")
                    )

                    HorizontalDivider(color = Color.White.copy(alpha = 0.08f))

                    if (filtered.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 40.dp, horizontal = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = Color(0xFF8C7AA8),
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = "No countries match \"$query\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFD2BBFF)
                            )
                            Text(
                                text = "Try searching by country name, code (e.g., IN), or calling code (e.g., +91).",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF8C7AA8)
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .testTag("country_picker_list")
                        ) {
                            items(filtered, key = { it.isoCode }) { country ->
                                val isSelected = country.isoCode.equals(selectedIso, ignoreCase = true)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .background(if (isSelected) Color(0xFF33185B).copy(alpha = 0.65f) else Color.Transparent)
                                        .clickable { onSelect(country) }
                                        .padding(horizontal = 20.dp, vertical = 10.dp)
                                        .semantics(mergeDescendants = true) {
                                            selected = isSelected
                                            contentDescription = "${country.name}, ${country.isoCode}, calling code ${country.callingCode}" +
                                                if (isSelected) ", selected" else ""
                                        }
                                        .testTag("country_row_${country.isoCode}")
                                ) {
                                    CountryFlagBadge(
                                        isoCode = country.isoCode,
                                        flagEmoji = country.flagEmoji,
                                        size = 30.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = country.name,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${country.isoCode} • ${country.exampleNationalNumber}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFFB5A3D1),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = country.callingCode,
                                        style = MonoNumericStyle.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = if (isSelected) AccentPink else Color(0xFFD2BBFF)
                                    )
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = StatusPresent,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Spacer(Modifier.size(20.dp))
                                    }
                                }
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 62.dp),
                                    color = Color.White.copy(alpha = 0.05f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
