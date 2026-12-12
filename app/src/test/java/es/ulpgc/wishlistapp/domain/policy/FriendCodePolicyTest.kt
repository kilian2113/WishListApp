package es.ulpgc.wishlistapp.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FriendCodePolicyTest {

    @Test
    fun normalizesByTrimmingWhitespaceAndConvertingToUppercase() {
        assertEquals("ABCDEFGH", FriendCodePolicy.normalize("  abcdefgh  "))
    }

    @Test
    fun normalizeKeepsInnerSpacesAndEmptyInput() {
        assertEquals("ABCD EFGH", FriendCodePolicy.normalize(" abcd efgh "))
        assertEquals("", FriendCodePolicy.normalize("   "))
    }

    @Test
    fun acceptsExactlyEightAllowedCharacters() {
        assertTrue(FriendCodePolicy.isValid("ABCDEFGH"))
    }

    @Test
    fun acceptsAllowedDigitsAndMixedCodes() {
        assertTrue(FriendCodePolicy.isValid("23456789"))
        assertTrue(FriendCodePolicy.isValid("AB2CD3EF"))
        assertTrue(FriendCodePolicy.isValid("ZZZZ9999"))
    }

    @Test
    fun rejectsIncorrectLengthsAndExcludedCharacters() {
        assertFalse(FriendCodePolicy.isValid("ABCDEFG"))
        assertFalse(FriendCodePolicy.isValid("ABCDEFGHI"))
        assertFalse(FriendCodePolicy.isValid("ABCDEFG0"))
        assertFalse(FriendCodePolicy.isValid("ABCDEFG1"))
        assertFalse(FriendCodePolicy.isValid("ABCDEFGI"))
        assertFalse(FriendCodePolicy.isValid("ABCDEFGO"))
    }

    @Test
    fun rejectsLowercaseCodesUntilTheyAreNormalized() {
        assertFalse(FriendCodePolicy.isValid("abcdefgh"))
        assertTrue(FriendCodePolicy.isValid(FriendCodePolicy.normalize("abcdefgh")))
    }

    @Test
    fun rejectsEmptySpacesAndSymbols() {
        assertFalse(FriendCodePolicy.isValid(""))
        assertFalse(FriendCodePolicy.isValid("ABCD EFG"))
        assertFalse(FriendCodePolicy.isValid("ABCD-EFG"))
        assertFalse(FriendCodePolicy.isValid(" ABCDEFGH"))
    }
}