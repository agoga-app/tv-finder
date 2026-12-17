package rs.agoga.tvfinder

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 0.1b: ugovor nad izvornim fajlovima. Sistemski splash (sloj 1 iz 0.1a) ostaje bajt po bajt isti,
 * Compose splash (sloj 2) koristi splash_icon u kutiji 288 dp na crnoj, trajanja su samo na jednom mestu,
 * a Back se ne presreće. Fajlovi su deklarisani kao ulazi Test zadatka u app/build.gradle.kts.
 */
class Story01bSplashContractTest {

    private val sourceDir = File("src/main/java/rs/agoga/tvfinder")

    /** SHA-256 sa LF krajevima redova za tekst (core.autocrlf), bajt po bajt za PNG. */
    private fun sha256(path: String): String {
        val file = File(path)
        val bytes = if (path.endsWith(".png")) file.readBytes() else file.readText().replace("\r\n", "\n").toByteArray()
        return MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
    }

    /** Kod bez linijskih i blok komentara. */
    private fun code(file: File): String =
        file.readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .lines()
            .joinToString("\n") { it.substringBefore("//") }

    private val allCode by lazy { sourceDir.listFiles()!!.filter { it.extension == "kt" }.associate { it.name to code(it) } }

    @Test
    fun story01b_systemSplashLayerUnchanged() {
        // Stanje posle 0.1a (commit abc75b3). Izmena bilo kog od ovih fajlova nije deo priče 0.1b (BRAND.md, sloj 1).
        val expected = mapOf(
            "src/main/res/values-v31/themes.xml" to "a006da7c440bfa8bef949cebd87fe8d76adfa70a74fa0e5aed281ceaf33ab919",
            "src/main/res/values/themes.xml" to "e24a475b39ae4fbdf4f5383d64fd0db5bdcec41d4c24b0b7c03dc6dddcaf6c07",
            "src/main/res/drawable/splash_background.xml" to "e70be39b95959a966302da2757b59a7bffaaeeb98fa6b44bf0f10dac8a87c66f",
            "src/main/res/drawable-mdpi/splash_icon.png" to "40e5501058c6a5c675bdc5d0f35f3ff9cce5174c048fe5cae0078ce2aa48a88d",
            "src/main/res/drawable-hdpi/splash_icon.png" to "afc1016c938b6a20a4fc3e0dffd2b2b1940e5bb11fd7e513360406b6ebfa0c04",
            "src/main/res/drawable-xhdpi/splash_icon.png" to "2800ee9fef8a9875ed53bb0af9b1d2df0577314a528d090f975eecd2af6b2a90",
        )
        for ((path, hash) in expected) {
            assertEquals(path, hash, sha256(path))
        }
        for (density in listOf("xxhdpi", "xxxhdpi")) {
            assertFalse("splash_icon se ne pravi u $density", File("src/main/res/drawable-$density/splash_icon.png").exists())
        }
    }

    @Test
    fun story01b_durationsAreNamedConstantsInOnePlace() {
        val defining = allCode.filterValues { Regex("""const val SPLASH_(VISIBLE|FADE)_MS""").containsMatchIn(it) }
        assertEquals("konstante samo u SplashTiming.kt", setOf("SplashTiming.kt"), defining.keys)
        val timing = allCode.getValue("SplashTiming.kt")
        assertTrue(timing.contains("const val SPLASH_VISIBLE_MS = 500L"))
        assertTrue(timing.contains("const val SPLASH_FADE_MS = 200L"))
        for ((name, text) in allCode - "SplashTiming.kt") {
            assertFalse("$name: trajanje kao rasut broj", Regex("""\b(500|200|700)L?\b""").containsMatchIn(text))
        }
    }

    @Test
    fun story01b_composeSplashLooksLikeSystemSplash() {
        val splash = allCode.getValue("Splash.kt")
        assertTrue("isti znak kao sistemski", splash.contains("painterResource(R.drawable.splash_icon)"))
        assertFalse("ne logo_agoga (20 dp, bio bi mutan)", splash.contains("logo_agoga"))
        assertTrue("kutija 288 dp", splash.contains("Modifier.size(288.dp)"))
        assertTrue("čisto crna", splash.contains("Color(0xFF000000)"))
        assertTrue("ukras bez opisa", splash.contains("contentDescription = null"))
        assertFalse("bez teksta", splash.contains("Text("))
        assertFalse("nije fokusabilan", splash.contains("focusable") || splash.contains("FocusRequester"))
        assertTrue("prelaz preko providnosti", splash.contains("alpha = SplashTiming.alpha(elapsedMs)"))
        assertTrue("petlja je runSplash (pod JVM testom, SplashLoopTest)", splash.contains("runSplash("))
        assertTrue("sat kadrova u aplikaciji je withFrameMillis", splash.contains("nextFrameMs = { withFrameMillis { it } }"))
        assertTrue("kraj splasha javlja Activity-ju", splash.contains("onSplashActive(active)"))
        assertEquals("withFrameMillis samo kao sat za runSplash", 1, Regex("""withFrameMillis\s*\{""").findAll(splash).count())
        assertFalse("SplashHost ne javlja Activity-ju mimo runSplash", splash.contains("onSplashActive(true)") || splash.contains("onSplashActive(false)"))
        assertFalse("bez mrtvog stanja „započet“ (pregled N3)", splash.contains("rememberSaveable"))
    }

    @Test
    fun story01b_fadeLayerBeforeBackground() {
        // Pregled F2: graphicsLayer { alpha } mora biti PRE background, da bledi ceo sloj (crna i znak).
        // Obrnuto bledi samo znak, a crna nestaje tvrdim rezom na kraju.
        val splash = allCode.getValue("Splash.kt")
        assertTrue(
            "graphicsLayer { alpha } pa .background",
            Regex("""graphicsLayer\s*\{[^}]*alpha[^}]*}\s*\.background\(SplashBlack\)""").containsMatchIn(splash),
        )
        assertFalse(
            "background ne sme pre graphicsLayer",
            Regex("""\.background\([^)]*\)\s*\.graphicsLayer""").containsMatchIn(splash),
        )
    }

    @Test
    fun story01b_activityShowsSplashOnlyWithoutSavedStateAndKeepsBack() {
        val activity = allCode.getValue("MainActivity.kt")
        assertTrue(activity.contains("val restored = savedInstanceState != null"))
        assertTrue(activity.contains("SplashHost(restored = restored"))
        // Murat #178 Q1, Boby #181: dispatchKeyEvent samo delegira odluku SplashTiming.dispatchKey (JVM test
        // SplashTimingTest), a super.dispatchKeyEvent postoji samo kao forward lambda, posle odluke.
        // Telo od potpisa do kraja klase (dispatchKeyEvent je poslednji član MainActivity), bez razmaka.
        val dispatch = activity.substringAfter("override fun dispatchKeyEvent(event: KeyEvent): Boolean", "")
            .trim().removeSuffix("}").replace(Regex("""\s+"""), "")
        assertEquals(
            "dispatchKeyEvent mora biti tačno SplashTiming.dispatchKey(...) { super.dispatchKeyEvent(event) }",
            "=SplashTiming.dispatchKey(event.keyCode,splashActive){super.dispatchKeyEvent(event)}",
            dispatch,
        )
        assertEquals("super.dispatchKeyEvent samo jednom, u forward lambdi", 1, Regex("""super\.dispatchKeyEvent""").findAll(activity).count())
        assertFalse("swallowsKey se ne zove mimo dispatchKey", activity.contains("swallowsKey"))
        for ((name, text) in allCode) {
            assertFalse("$name: splash ne registruje svoj Back", text.contains("BackHandler") || text.contains("onBackPressedDispatcher"))
            assertFalse("$name: bez core-splashscreen", text.contains("installSplashScreen") || text.contains("setKeepOnScreenCondition"))
        }
    }

    @Test
    fun story01b_noNewDependency() {
        val catalog = File("../gradle/libs.versions.toml").readText()
        for (forbidden in listOf("splashscreen", "ui-test", "robolectric")) {
            assertFalse("bez $forbidden", catalog.contains(forbidden))
        }
        val gradle = File("build.gradle.kts").readText()
        assertFalse("bez androidTestImplementation", gradle.contains("androidTestImplementation"))
    }
}
