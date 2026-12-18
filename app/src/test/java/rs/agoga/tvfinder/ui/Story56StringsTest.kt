package rs.agoga.tvfinder.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/**
 * 5.6: tekstovi posle pilota. Mikrofon je uklonjen u 0.8, pa nijedna poruka ne traži govor od korisnika
 * (diktiranje na telefonu u „Type on phone“ je tastatura telefona, ne TV mikrofon, i sme da ostane).
 * Ključevi se ne unose preko Google TV aplikacije (#225, #226) ni preko „Type on phone“ (QR server je samo za upit).
 */
class Story56StringsTest {

    private val strings: Map<String, String> by lazy {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).documentElement
        val nodes = root.getElementsByTagName("string")
        (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute("name") to it.textContent }
    }

    @Test fun noMessageAsksTheUserToSpeak() {
        val voice = Regex("""\b(say|saying|speak|speaking|voice|mic|microphone)\b""", RegexOption.IGNORE_CASE)
        for ((key, value) in strings) assertFalse("$key traži govor: $value", voice.containsMatchIn(value))
    }

    @Test fun keysInstructionHasNoGoogleTvAppAndNoPhoneTyping() {
        val keyTexts = strings.filterKeys { it.startsWith("keys_") }
        assertTrue(keyTexts.isNotEmpty())
        for ((key, value) in keyTexts) {
            assertFalse("$key pominje Google TV aplikaciju: $value", value.contains("Google TV", ignoreCase = true))
            assertFalse("$key upućuje na telefon: $value", value.contains("phone", ignoreCase = true))
        }
        assertTrue("uputstvo pominje adb", strings.getValue("keys_hint").contains("adb"))
    }
}
