package id.streakwick.app.engine

import id.streakwick.app.data.backup.SimpleJson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SelectorsAssetTest {

    @Test
    fun selectorsAssetParsesAndContainsAllRequiredGroups() {
        val file = File("src/main/assets/automation/tiktok_selectors.json")
        assertTrue("Expected selectors asset at ${file.absolutePath}", file.exists())
        val parsed = SimpleJson.parseObject(file.readText())
        assertEquals(1, (parsed["version"] as? Number)?.toInt())

        val requiredKeys = listOf(
            "chatItems",
            "chatHeader",
            "messageInput",
            "sendButton",
            "messageBubbles",
            "sendFailedIndicator",
            "captchaIndicators",
        )
        for (key in requiredKeys) {
            val list = parsed[key] as? List<*>
            assertTrue("Expected non-empty selector list for $key", !list.isNullOrEmpty())
        }

        val chatHeader = (parsed["chatHeader"] as List<*>).map { it.toString() }
        assertTrue(
            "Expected live dm-new-chatbox header fallback in chatHeader",
            chatHeader.contains("[data-e2e='dm-new-chatbox'] > div:first-child"),
        )
        val sendButton = (parsed["sendButton"] as List<*>).map { it.toString() }
        assertTrue(
            "Global button[type='submit'] matches TikTok search box and must not be used for sendButton",
            !sendButton.contains("button[type='submit']"),
        )
    }

    @Test
    fun automationScriptAssetExistsAndDefinesEntrypoint() {
        val file = File("src/main/assets/automation/tiktok_automation.js")
        assertTrue("Expected automation JS asset at ${file.absolutePath}", file.exists())
        val script = file.readText()
        assertTrue(script.contains("window.__streakWickRun"))
        assertTrue(script.contains("window.__streakWickCancel"))
        assertTrue(script.contains("chat-uniqueid"))
        assertTrue(script.contains("data-conv-id"))
        assertTrue(script.contains("StreakBridge.onTargetResult"))
        assertTrue(script.contains("CAPTCHA_DETECTED"))
    }
}
