package id.streakwick.app.data.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UsernameNormalizerTest {

    @Test
    fun stripsLeadingAtAndWhitespaceAndLowercases() {
        assertEquals("budi.santoso_99", UsernameNormalizer.normalizeUsername("  @Budi.Santoso_99  "))
        assertEquals("andi", UsernameNormalizer.normalizeUsername("@@@Andi"))
    }

    @Test
    fun acceptsValidTikTokCharactersOnly() {
        assertTrue(UsernameNormalizer.isValidUsername("budi.santoso_01"))
        assertFalse(UsernameNormalizer.isValidUsername(""))
        assertFalse(UsernameNormalizer.isValidUsername("budi santoso"))
        assertFalse(UsernameNormalizer.isValidUsername("budi-santoso"))
        assertFalse(UsernameNormalizer.isValidUsername("budi@123"))
    }

    @Test
    fun normalizesGroupNamesByCollapsingWhitespace() {
        assertEquals("Grup Kelas 12", UsernameNormalizer.normalizeGroupName("  Grup   Kelas\t12  "))
        assertEquals("grup kelas 12", UsernameNormalizer.groupComparisonKey("  Grup   KELAS 12 "))
    }
}
