package com.attendx.nova

import com.attendx.nova.data.PhoneInvalidReason
import com.attendx.nova.data.PhoneRegionHelper
import com.attendx.nova.data.PhoneValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneRegionHelperTest {

    @Test
    fun catalogContainsWorldwideSupportedRegionsWithValidMetadata() {
        val countries = PhoneRegionHelper.allCountries
        assertTrue("Expected > 200 regions, got ${countries.size}", countries.size > 200)
        val india = PhoneRegionHelper.findByIso("IN")
        val us = PhoneRegionHelper.findByIso("US")
        val uk = PhoneRegionHelper.findByIso("GB")
        val canada = PhoneRegionHelper.findByIso("CA")

        assertNotNull(india)
        assertEquals("+91", india!!.callingCode)
        assertTrue(india.exampleNationalNumber.isNotBlank())
        assertTrue(india.flagEmoji.isNotBlank())

        assertNotNull(us)
        assertEquals("+1", us!!.callingCode)
        assertNotNull(canada)
        assertEquals("+1", canada!!.callingCode)
        assertNotNull(uk)
        assertEquals("+44", uk!!.callingCode)
    }

    @Test
    fun searchMatchesNameIsoAndCallingCodeWithOrWithoutPlus() {
        val byName = PhoneRegionHelper.search("india")
        assertEquals("IN", byName.first().isoCode)

        val byIso = PhoneRegionHelper.search("gb")
        assertEquals("GB", byIso.first().isoCode)

        val byPlusDial = PhoneRegionHelper.search("+91")
        assertEquals("IN", byPlusDial.first().isoCode)

        val byPlainDial = PhoneRegionHelper.search("44")
        assertTrue(byPlainDial.any { it.isoCode == "GB" })

        val sharedPlusOne = PhoneRegionHelper.search("+1")
        assertTrue(sharedPlusOne.any { it.isoCode == "US" })
        assertTrue(sharedPlusOne.any { it.isoCode == "CA" })

        val empty = PhoneRegionHelper.search("zzzzzz-nonexistent")
        assertTrue(empty.isEmpty())
    }

    @Test
    fun countryDetectionPriorityAndNullFallback() {
        // SIM wins over network and locale
        assertEquals("IN", PhoneRegionHelper.detectInitialCountryIso("in", "us", "gb"))
        // Network wins when SIM absent/blank
        assertEquals("US", PhoneRegionHelper.detectInitialCountryIso("", "US", "GB"))
        // Locale fallback when no SIM and no network (e.g., emulator / Wi-Fi tablet)
        assertEquals("GB", PhoneRegionHelper.detectInitialCountryIso(null, "  ", "gb"))
        // Invalid ISO codes are ignored safely
        assertEquals("JP", PhoneRegionHelper.detectInitialCountryIso("ZZ", "123", "jp"))
        // All unavailable returns null -> neutral "Select country" state
        assertNull(PhoneRegionHelper.detectInitialCountryIso(null, "", "XX"))
    }

    @Test
    fun validationConvertsValidNumbersToE164AndRejectsInvalidOnes() {
        val india = PhoneRegionHelper.findByIso("IN")!!
        val us = PhoneRegionHelper.findByIso("US")!!
        val uk = PhoneRegionHelper.findByIso("GB")!!

        val validIn = PhoneRegionHelper.validateAndFormat("98765 43210", india)
        assertTrue(validIn is PhoneValidationResult.Valid)
        assertEquals("+919876543210", (validIn as PhoneValidationResult.Valid).e164)

        val validUs = PhoneRegionHelper.validateAndFormat("(415) 555-2671", us)
        assertTrue(validUs is PhoneValidationResult.Valid)
        assertEquals("+14155552671", (validUs as PhoneValidationResult.Valid).e164)

        val validUk = PhoneRegionHelper.validateAndFormat("07400 123456", uk)
        assertTrue(validUk is PhoneValidationResult.Valid)
        assertEquals("+447400123456", (validUk as PhoneValidationResult.Valid).e164)

        val noCountry = PhoneRegionHelper.validateAndFormat("9876543210", null)
        assertTrue(noCountry is PhoneValidationResult.Invalid)
        assertEquals(PhoneInvalidReason.NO_COUNTRY, (noCountry as PhoneValidationResult.Invalid).reason)

        val empty = PhoneRegionHelper.validateAndFormat("   ", india)
        assertTrue(empty is PhoneValidationResult.Invalid)
        assertEquals(PhoneInvalidReason.EMPTY, (empty as PhoneValidationResult.Invalid).reason)

        val shortIn = PhoneRegionHelper.validateAndFormat("98765", india)
        assertTrue(shortIn is PhoneValidationResult.Invalid)
        assertEquals(PhoneInvalidReason.TOO_SHORT, (shortIn as PhoneValidationResult.Invalid).reason)

        val longIn = PhoneRegionHelper.validateAndFormat("98765432109999", india)
        assertTrue(longIn is PhoneValidationResult.Invalid)
        assertEquals(PhoneInvalidReason.TOO_LONG, (longIn as PhoneValidationResult.Invalid).reason)
    }

    @Test
    fun pastedInternationalNumbersDetectCountryAndRespectSharedCallingCodes() {
        val us = PhoneRegionHelper.findByIso("US")!!
        val ca = PhoneRegionHelper.findByIso("CA")!!
        val india = PhoneRegionHelper.findByIso("IN")!!

        // Unambiguous paste switches from US -> India
        val pastedIn = PhoneRegionHelper.parsePastedOrTypedInput("+91 98765-43210", us)
        assertEquals("IN", pastedIn.country?.isoCode)
        assertEquals("9876543210", pastedIn.nationalInput)
        assertTrue(pastedIn.countryChangedFromPaste)

        // 00 international prefix also works (0044 7400... -> GB; 0044 7911... -> Guernsey GG)
        val pasted00Gb = PhoneRegionHelper.parsePastedOrTypedInput("00447400123456", india)
        assertEquals("GB", pasted00Gb.country?.isoCode)
        assertEquals("7400123456", pasted00Gb.nationalInput)

        val pasted00Gg = PhoneRegionHelper.parsePastedOrTypedInput("00447911123456", india)
        assertEquals("GG", pasted00Gg.country?.isoCode)
        assertEquals("7911123456", pasted00Gg.nationalInput)

        // Shared calling code +1 with Toronto area code resolves cleanly to Canada
        val pastedToronto = PhoneRegionHelper.parsePastedOrTypedInput("+1 416 555 0199", india)
        assertEquals("CA", pastedToronto.country?.isoCode)
        assertEquals("4165550199", pastedToronto.nationalInput)

        // Shared calling code +1 with ambiguous/incomplete digits keeps user's current CA selection
        val ambiguousPlusOne = PhoneRegionHelper.parsePastedOrTypedInput("+1 555", ca)
        assertEquals("CA", ambiguousPlusOne.country?.isoCode)
        assertFalse(ambiguousPlusOne.countryChangedFromPaste)

        // Plain national input keeps selected country untouched
        val nationalOnly = PhoneRegionHelper.parsePastedOrTypedInput("98765 43210", india)
        assertEquals("IN", nationalOnly.country?.isoCode)
        assertFalse(nationalOnly.countryChangedFromPaste)
    }

    @Test
    fun maskInternationalPhoneKeepsCallingCodeAndLastFourDigits() {
        val masked = PhoneRegionHelper.maskInternationalPhone("+919876543210")
        assertTrue(masked.startsWith("+91"))
        assertTrue(masked.endsWith("3210"))
        assertFalse(masked.contains("987654"))
    }
}
