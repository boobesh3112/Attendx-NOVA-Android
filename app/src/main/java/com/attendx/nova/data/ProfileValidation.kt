package com.attendx.nova.data

/**
 * Pure-JVM validation and academic-year helpers for ClassProfile.
 * Keeps legitimate international phone/email formats accepted while catching clear typos.
 */
object ProfileValidation {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val ALLOWED_PHONE_CHARS = Regex("^[0-9+()\\-.\\s]+$")

    private val EMAIL_ALLOWED_CHAR = Regex("[A-Za-z0-9._%+\\-@]")

    /**
     * Strips whitespace and disallowed characters from email input and blocks a second '@',
     * so invalid characters cannot be entered while typing or pasting.
     */
    fun filterEmailInput(raw: String): String {
        var seenAt = false
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            if (!EMAIL_ALLOWED_CHAR.matches(ch.toString())) continue
            if (ch == '@') {
                if (seenAt) continue
                seenAt = true
            }
            out.append(ch)
        }
        return out.toString()
    }

    /**
     * Keeps only digits and valid phone formatting characters (+, (), -, ., space)
     * and caps digit count at 15 (ITU-T E.164 max). Leading '+' is allowed only at start.
     */
    fun filterPhoneInput(raw: String): String {
        val out = StringBuilder(raw.length)
        var digitCount = 0
        for (ch in raw) {
            when {
                ch.isDigit() -> if (digitCount < 15) {
                    out.append(ch)
                    digitCount++
                }
                ch == '+' -> if (out.isEmpty()) out.append(ch)
                ch == ' ' || ch == '-' || ch == '(' || ch == ')' || ch == '.' -> out.append(ch)
            }
        }
        return out.toString()
    }

    /** Returns null when valid (blank allowed when optional), or a user-facing error message. */
    fun validateEmail(raw: String, required: Boolean = false): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return if (required) "Email address is required." else null
        }
        return if (EMAIL_REGEX.matches(trimmed)) null else "Enter a valid email address."
    }

    /**
     * Validates local and international phone numbers (spaces, +, -, parentheses allowed).
     * Requires 7..15 digits when non-empty.
     */
    fun validatePhone(raw: String, label: String = "Phone number"): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        if (!ALLOWED_PHONE_CHARS.matches(trimmed)) {
            return "$label contains invalid characters."
        }
        val digits = trimmed.count { it.isDigit() }
        if (digits !in 7..15) {
            return "$label must contain 7 to 15 digits."
        }
        return null
    }

    fun validateFullName(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Full name is required."
        if (trimmed.length < 2) return "Enter at least 2 characters."
        return null
    }

    /**
     * Filters input strictly to E.164 format characters: optional single leading '+'
     * followed by up to 15 digits. Blocks letters, spaces, and punctuation while typing.
     */
    fun filterE164PhoneInput(raw: String): String {
        val out = StringBuilder(raw.length)
        var digitCount = 0
        for (ch in raw) {
            when {
                ch == '+' && out.isEmpty() -> out.append(ch)
                ch.isDigit() && digitCount < 15 -> {
                    out.append(ch)
                    digitCount++
                }
            }
        }
        return out.toString()
    }

    /** Validates E.164 format (e.g., +919876543210) required by Firebase Phone Auth & SMS MFA. */
    fun validateE164Phone(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Phone number is required."
        if (!trimmed.startsWith("+")) return "Include country code starting with + (e.g., +919876543210)."
        val digits = trimmed.drop(1)
        if (digits.any { !it.isDigit() }) return "Only digits are allowed after +."
        if (digits.length !in 8..15) return "Enter 8 to 15 digits including country code."
        if (digits.startsWith("91") && digits.length != 12) {
            return "India (+91) numbers require 10 digits after +91 (e.g., +919876543210)."
        }
        if (digits.startsWith("1") && digits.length != 11) {
            return "US/Canada (+1) numbers require 10 digits after +1 (e.g., +14155550100)."
        }
        return null
    }

    /** Keeps digits only, capped at 6 characters for Firebase SMS OTP codes. */
    fun filterOtpInput(raw: String): String =
        raw.filter { it.isDigit() }.take(6)

    /** Validates a 6-digit SMS verification code. */
    fun validateOtpCode(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Enter the 6-digit SMS code."
        if (trimmed.length != 6 || trimmed.any { !it.isDigit() }) {
            return "Verification code must be 6 digits."
        }
        return null
    }

    /** Masks a phone number for safe display and history logs (e.g., ••••••3210). */
    fun maskPhoneNumber(raw: String): String {
        val cleaned = raw.trim()
        if (cleaned.length <= 4) return cleaned
        val last4 = cleaned.takeLast(4)
        val prefix = if (cleaned.startsWith("+")) "+" else ""
        return "${prefix}••••••$last4"
    }

    fun validateAcademicYearRange(startYear: Int, endYear: Int): String? {
        if (startYear == 0 && endYear == 0) return null
        if (startYear !in 1990..2100) return "Start year must be between 1990 and 2100."
        if (endYear !in 1991..2110) return "End year must be between 1991 and 2110."
        if (endYear <= startYear) return "End year must be after start year."
        return null
    }

    fun suggestEndYear(startYear: Int, durationYears: Int): Int {
        val safeDuration = durationYears.coerceIn(1, 10)
        return startYear + safeDuration
    }

    fun formatAcademicYearRange(startYear: Int, endYear: Int): String {
        return if (startYear > 0 && endYear > startYear) "$startYear–$endYear" else ""
    }

    /**
     * Parses a legacy single-string academic year such as "2025-2029" or "2025–2029".
     * Returns (0, 0) when missing or malformed.
     */
    fun parseAcademicYearPair(raw: String?): Pair<Int, Int> {
        if (raw.isNullOrBlank()) return 0 to 0
        val parts = raw.trim().split(Regex("[\\-–—/]+")).map { it.trim().toIntOrNull() }
        if (parts.size == 2 && parts[0] != null && parts[1] != null) {
            val s = parts[0]!!
            val e = parts[1]!!
            if (validateAcademicYearRange(s, e) == null) return s to e
        }
        return 0 to 0
    }
}
