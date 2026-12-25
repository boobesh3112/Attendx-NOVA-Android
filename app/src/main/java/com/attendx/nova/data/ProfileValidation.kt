package com.attendx.nova.data

/**
 * Pure-JVM validation and academic-year helpers for ClassProfile.
 * Keeps legitimate international phone/email formats accepted while catching clear typos.
 */
object ProfileValidation {

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")
    private val ALLOWED_PHONE_CHARS = Regex("^[0-9+()\\-.\\s]+$")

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
