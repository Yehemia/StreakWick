package id.streakwick.app.data.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccountIdentityTest {

    @Test
    fun parsesQuotedJsonReturnedByEvaluateJavascript() {
        val raw = "\"{\\\"username\\\":\\\"@Budi.Santoso\\\",\\\"displayName\\\":\\\"  Budi   Santoso \\\"}\""
        val identity = AccountIdentityParser.parseFromEvaluateResult(raw)
        assertEquals("budi.santoso", identity?.username)
        assertEquals("Budi Santoso", identity?.displayName)
        assertEquals("Budi Santoso (@budi.santoso)", identity?.formatLabel())
    }

    @Test
    fun formatsUsernameOnlyWhenDisplayNameBlankOrIdentical() {
        assertEquals("@andi_99", AccountIdentity("andi_99", "").formatLabel())
        assertEquals("@andi_99", AccountIdentity("andi_99", "ANDI_99").formatLabel())
    }

    @Test
    fun returnsNullOnEmptyInvalidOrNullJsResult() {
        assertNull(AccountIdentityParser.parseFromEvaluateResult(null))
        assertNull(AccountIdentityParser.parseFromEvaluateResult("null"))
        assertNull(AccountIdentityParser.parseFromEvaluateResult("\"\""))
        assertNull(AccountIdentityParser.parseFromEvaluateResult("\"{\\\"username\\\":\\\"bad user!\\\"}\""))
    }
}
