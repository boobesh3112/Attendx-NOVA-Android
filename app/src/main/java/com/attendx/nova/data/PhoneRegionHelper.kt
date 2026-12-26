package com.attendx.nova.data

import android.content.Context
import android.telephony.TelephonyManager
import com.google.i18n.phonenumbers.NumberParseException
import com.google.i18n.phonenumbers.PhoneNumberUtil
import java.util.Locale

/**
 * Represents a supported country or territory backed by Google's libphonenumber metadata.
 */
data class CountryPhoneInfo(
    val isoCode: String,
    val name: String,
    val callingCode: String,
    val exampleNationalNumber: String,
    val flagEmoji: String
) {
    val numericCallingCode: Int
        get() = callingCode.removePrefix("+").toIntOrNull() ?: 0
}

enum class PhoneInvalidReason {
    NO_COUNTRY,
    EMPTY,
    TOO_SHORT,
    TOO_LONG,
    INVALID_FORMAT
}

sealed interface PhoneValidationResult {
    data class Valid(
        val e164: String,
        val formattedNational: String,
        val resolvedCountry: CountryPhoneInfo
    ) : PhoneValidationResult

    data class Invalid(
        val message: String,
        val reason: PhoneInvalidReason
    ) : PhoneValidationResult
}

data class PastedPhoneParse(
    val country: CountryPhoneInfo?,
    val nationalInput: String,
    val countryChangedFromPaste: Boolean = false,
    val ambiguousSharedCode: Boolean = false
)

/**
 * Pure, permission-free helper for international country catalogs, SIM/network/locale fallback,
 * shared calling-code disambiguation, pasted-number parsing, region validation, and E.164 output.
 */
object PhoneRegionHelper {

    private val phoneUtil: PhoneNumberUtil by lazy { PhoneNumberUtil.getInstance() }

    val allCountries: List<CountryPhoneInfo> by lazy { buildCountriesCatalog() }

    private val countriesByIso: Map<String, CountryPhoneInfo> by lazy {
        allCountries.associateBy { it.isoCode }
    }

    private fun buildCountriesCatalog(): List<CountryPhoneInfo> {
        val displayLocale = Locale.ENGLISH
        return phoneUtil.supportedRegions
            .asSequence()
            .filter { iso -> iso.length == 2 && iso.all { it in 'A'..'Z' } }
            .mapNotNull { iso ->
                val dialInt = phoneUtil.getCountryCodeForRegion(iso)
                if (dialInt <= 0) return@mapNotNull null
                val rawName = Locale("", iso).getDisplayCountry(displayLocale).trim()
                val name = rawName.ifBlank { iso }
                val example = resolveExampleNationalNumber(iso)
                CountryPhoneInfo(
                    isoCode = iso,
                    name = name,
                    callingCode = "+$dialInt",
                    exampleNationalNumber = example,
                    flagEmoji = isoToFlagEmoji(iso)
                )
            }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
            .toList()
    }

    private fun resolveExampleNationalNumber(iso: String): String {
        val exampleProto = runCatching {
            phoneUtil.getExampleNumberForType(iso, PhoneNumberUtil.PhoneNumberType.MOBILE)
                ?: phoneUtil.getExampleNumberForType(iso, PhoneNumberUtil.PhoneNumberType.FIXED_LINE_OR_MOBILE)
                ?: phoneUtil.getExampleNumber(iso)
        }.getOrNull() ?: return "Phone number"
        return runCatching {
            phoneUtil.format(exampleProto, PhoneNumberUtil.PhoneNumberFormat.NATIONAL)
        }.getOrElse { exampleProto.nationalNumber.toString() }
    }

    /** Converts a 2-letter ISO 3166-1 alpha-2 code into Unicode regional indicator symbols. */
    fun isoToFlagEmoji(isoCode: String): String {
        val upper = isoCode.uppercase(Locale.ROOT)
        if (upper.length != 2 || upper.any { it !in 'A'..'Z' }) return ""
        val first = 0x1F1E6 + (upper[0] - 'A')
        val second = 0x1F1E6 + (upper[1] - 'A')
        return String(Character.toChars(first)) + String(Character.toChars(second))
    }

    fun findByIso(iso: String?): CountryPhoneInfo? {
        val key = iso?.trim()?.uppercase(Locale.ROOT)?.takeIf { it.length == 2 } ?: return null
        return countriesByIso[key]
    }

    fun countriesSharingCallingCode(callingCode: String): List<CountryPhoneInfo> {
        val codeInt = callingCode.removePrefix("+").trim().toIntOrNull() ?: return emptyList()
        return phoneUtil.getRegionCodesForCountryCode(codeInt)
            .mapNotNull { findByIso(it) }
    }

    /**
     * Searches countries by name, ISO code, or calling code (with or without leading '+').
     * Prioritizes exact ISO matches, exact calling-code matches, and name prefix matches.
     */
    fun search(
        query: String,
        countries: List<CountryPhoneInfo> = allCountries
    ): List<CountryPhoneInfo> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return countries
        val qLower = trimmed.lowercase(Locale.ROOT)
        val qDigits = trimmed.filter { it.isDigit() }
        val codeQuery = if (trimmed.startsWith("+")) "+$qDigits" else qDigits

        return countries
            .mapNotNull { c ->
                val nameLower = c.name.lowercase(Locale.ROOT)
                val isoLower = c.isoCode.lowercase(Locale.ROOT)
                val dialDigits = c.callingCode.removePrefix("+")

                val score = when {
                    isoLower == qLower -> 0
                    qDigits.isNotEmpty() && dialDigits == qDigits && !trimmed.any { it.isLetter() } -> 1
                    nameLower.startsWith(qLower) -> 2
                    qDigits.isNotEmpty() && (c.callingCode.startsWith(codeQuery) || dialDigits.startsWith(qDigits)) && !trimmed.any { it.isLetter() } -> 3
                    isoLower.startsWith(qLower) -> 4
                    nameLower.contains(qLower) -> 5
                    else -> return@mapNotNull null
                }
                score to c
            }
            .sortedWith(compareBy({ it.first }, { it.second.name.lowercase(Locale.ROOT) }))
            .map { it.second }
    }

    /**
     * Pure detection priority chain: SIM country -> Network country -> Device locale -> null.
     * Never throws and never guesses a default country when none of the sources are reliable.
     */
    fun detectInitialCountryIso(
        simIso: String?,
        networkIso: String?,
        localeIso: String?
    ): String? {
        return sequenceOf(simIso, networkIso, localeIso)
            .mapNotNull { raw ->
                val clean = raw?.trim()?.uppercase(Locale.ROOT)
                if (clean != null && clean.length == 2 && countriesByIso.containsKey(clean)) clean else null
            }
            .firstOrNull()
    }

    /**
     * Zero-permission initial country suggestion using TelephonyManager SIM/network ISO and
     * device locale fallback. Returns null on emulators/tablets with no reliable region signal.
     */
    fun detectInitialCountry(context: Context): CountryPhoneInfo? {
        val tm = runCatching { context.getSystemService(TelephonyManager::class.java) }.getOrNull()
        val simIso = runCatching { tm?.simCountryIso }.getOrNull()
        val networkIso = runCatching { tm?.networkCountryIso }.getOrNull()
        val localeIso = runCatching {
            val configLocales = context.resources.configuration.locales
            if (!configLocales.isEmpty) configLocales.get(0)?.country else null
        }.getOrNull() ?: runCatching { Locale.getDefault().country }.getOrNull()

        return findByIso(detectInitialCountryIso(simIso, networkIso, localeIso))
    }

    /**
     * Parses raw typed or pasted phone input. If the input clearly contains an international
     * calling code (leading '+' or '00'), resolves the country carefully while honoring shared
     * calling codes (e.g., keeping Canada when '+1' is pasted without a US-specific area code).
     */
    fun parsePastedOrTypedInput(
        rawInput: String,
        currentCountry: CountryPhoneInfo?
    ): PastedPhoneParse {
        val trimmed = rawInput.trim()
        val hasIntlPrefix = trimmed.startsWith("+") || trimmed.startsWith("00")
        if (!hasIntlPrefix) {
            val sanitized = rawInput.filter { it.isDigit() || it == ' ' || it == '-' || it == '(' || it == ')' }.take(20)
            return PastedPhoneParse(
                country = currentCountry,
                nationalInput = sanitized,
                countryChangedFromPaste = false,
                ambiguousSharedCode = false
            )
        }

        val normalizedIntl = if (trimmed.startsWith("00")) {
            "+" + trimmed.removePrefix("00").filter { it.isDigit() }
        } else {
            "+" + trimmed.removePrefix("+").filter { it.isDigit() }
        }

        val parsed = runCatching {
            phoneUtil.parseAndKeepRawInput(normalizedIntl, currentCountry?.isoCode)
        }.getOrNull()

        if (parsed == null) {
            // User may still be typing an international prefix; strip non-digits safely
            return PastedPhoneParse(
                country = currentCountry,
                nationalInput = normalizedIntl.removePrefix("+").take(15),
                countryChangedFromPaste = false,
                ambiguousSharedCode = false
            )
        }

        val cc = parsed.countryCode
        val sharedRegions = phoneUtil.getRegionCodesForCountryCode(cc)
            .mapNotNull { findByIso(it) }
        val specificRegionIso = runCatching { phoneUtil.getRegionCodeForNumber(parsed) }.getOrNull()
        val specificRegion = findByIso(specificRegionIso)

        val resolvedCountry = when {
            // Specific region unambiguously resolved (e.g., +1416... -> CA, +1212... -> US)
            specificRegion != null && phoneUtil.isValidNumberForRegion(parsed, specificRegion.isoCode) -> {
                if (sharedRegions.size > 1 &&
                    currentCountry != null &&
                    sharedRegions.any { it.isoCode == currentCountry.isoCode } &&
                    phoneUtil.isValidNumberForRegion(parsed, currentCountry.isoCode)
                ) {
                    currentCountry
                } else {
                    specificRegion
                }
            }
            // If current selection shares this calling code, keep the user's choice
            currentCountry != null && sharedRegions.any { it.isoCode == currentCountry.isoCode } ->
                currentCountry
            specificRegion != null -> specificRegion
            else -> findByIso(phoneUtil.getRegionCodeForCountryCode(cc))
        }

        val national = buildString {
            if (parsed.isItalianLeadingZero) {
                repeat(parsed.numberOfLeadingZeros.coerceAtLeast(1)) { append('0') }
            }
            append(parsed.nationalNumber)
        }.take(15)

        val ambiguous = sharedRegions.size > 1 &&
            resolvedCountry != null &&
            !(phoneUtil.isValidNumberForRegion(parsed, resolvedCountry.isoCode) && specificRegion?.isoCode == resolvedCountry.isoCode)

        val changed = resolvedCountry != null && resolvedCountry.isoCode != currentCountry?.isoCode
        return PastedPhoneParse(
            country = resolvedCountry ?: currentCountry,
            nationalInput = national,
            countryChangedFromPaste = changed,
            ambiguousSharedCode = ambiguous
        )
    }

    /**
     * Strictly validates a national phone number against the selected country region and converts
     * valid input to E.164 format internally before passing to Firebase Authentication.
     */
    fun validateAndFormat(
        nationalInput: String,
        selectedCountry: CountryPhoneInfo?
    ): PhoneValidationResult {
        if (selectedCountry == null) {
            return PhoneValidationResult.Invalid(
                message = "Select your country first.",
                reason = PhoneInvalidReason.NO_COUNTRY
            )
        }
        val cleanedDigits = nationalInput.filter { it.isDigit() }
        if (cleanedDigits.isEmpty()) {
            return PhoneValidationResult.Invalid(
                message = "Enter your phone number.",
                reason = PhoneInvalidReason.EMPTY
            )
        }
        val proto = try {
            phoneUtil.parse(cleanedDigits, selectedCountry.isoCode)
        } catch (e: NumberParseException) {
            return when (e.errorType) {
                NumberParseException.ErrorType.TOO_SHORT_AFTER_IDD,
                NumberParseException.ErrorType.TOO_SHORT_NSN -> PhoneValidationResult.Invalid(
                    message = "That phone number is too short for ${selectedCountry.name}.",
                    reason = PhoneInvalidReason.TOO_SHORT
                )
                NumberParseException.ErrorType.TOO_LONG -> PhoneValidationResult.Invalid(
                    message = "That phone number is too long for ${selectedCountry.name}.",
                    reason = PhoneInvalidReason.TOO_LONG
                )
                else -> PhoneValidationResult.Invalid(
                    message = "Enter a valid ${selectedCountry.name} number (e.g., ${selectedCountry.exampleNationalNumber}).",
                    reason = PhoneInvalidReason.INVALID_FORMAT
                )
            }
        }

        val lengthReason = phoneUtil.isPossibleNumberWithReason(proto)
        if (lengthReason == PhoneNumberUtil.ValidationResult.TOO_SHORT) {
            return PhoneValidationResult.Invalid(
                message = "That phone number is too short for ${selectedCountry.name}.",
                reason = PhoneInvalidReason.TOO_SHORT
            )
        }
        if (lengthReason == PhoneNumberUtil.ValidationResult.TOO_LONG) {
            return PhoneValidationResult.Invalid(
                message = "That phone number is too long for ${selectedCountry.name}.",
                reason = PhoneInvalidReason.TOO_LONG
            )
        }

        if (!phoneUtil.isValidNumberForRegion(proto, selectedCountry.isoCode)) {
            return PhoneValidationResult.Invalid(
                message = "Enter a valid ${selectedCountry.name} number (e.g., ${selectedCountry.exampleNationalNumber}).",
                reason = PhoneInvalidReason.INVALID_FORMAT
            )
        }

        return PhoneValidationResult.Valid(
            e164 = phoneUtil.format(proto, PhoneNumberUtil.PhoneNumberFormat.E164),
            formattedNational = phoneUtil.format(proto, PhoneNumberUtil.PhoneNumberFormat.NATIONAL),
            resolvedCountry = selectedCountry
        )
    }

    /** Formats a live E.164 number safely for OTP confirmation copy without exposing full digits. */
    fun maskInternationalPhone(e164: String): String {
        val clean = e164.trim()
        if (clean.length < 6) return ProfileValidation.maskPhoneNumber(clean)
        val parsed = runCatching { phoneUtil.parse(clean, null) }.getOrNull()
        if (parsed != null) {
            val cc = "+${parsed.countryCode}"
            val digits = parsed.nationalNumber.toString()
            if (digits.length > 4) {
                return "$cc ${"•".repeat((digits.length - 4).coerceAtMost(6))}${digits.takeLast(4)}"
            }
        }
        return ProfileValidation.maskPhoneNumber(clean)
    }
}
