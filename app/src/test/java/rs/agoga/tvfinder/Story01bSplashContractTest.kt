package rs.agoga.tvfinder

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 0.1b, izmenjena pričom 4.6: ugovor nad izvornim fajlovima. Sistemski splash (sloj 1 iz 0.1a) ostaje
 * bajt po bajt isti, Compose splash (sloj 2) je animiran (kaciga kroz Path/PathMeasure, splash_icon otkriven
 * maskom) na crnoj, trajanja su samo na jednom mestu, OK preskače, a Back se ne presreće. Fajlovi su deklarisani kao ulazi Test zadatka u app/build.gradle.kts.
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
    fun story46_durationsAreNamedConstantsInOnePlace() {
        val defining = allCode.filterValues { Regex("""const val SPLASH_\w+_MS""").containsMatchIn(it) }
        assertEquals("konstante samo u SplashTiming.kt", setOf("SplashTiming.kt"), defining.keys)
        val timing = allCode.getValue("SplashTiming.kt")
        assertTrue("ukupno 4000 ms (#206)", timing.contains("const val SPLASH_TOTAL_MS = 4000L"))
        assertFalse("0.1b konstante su zamenjene", timing.contains("SPLASH_VISIBLE_MS") || timing.contains("SPLASH_FADE_MS ="))
        val values = Regex("""const val SPLASH_\w+_MS = (\d+)L""").findAll(timing).map { it.groupValues[1] }.toSet()
        assertTrue(values.size >= 10)
        val bigValues = values.filter { it.length >= 4 }
        for ((name, text) in allCode - "SplashTiming.kt") {
            for (v in bigValues) assertFalse("$name: trajanje $v kao rasut broj", Regex("""\b${v}L?\b""").containsMatchIn(text))
            assertFalse("$name: bez tween/Animatable sa svojim trajanjem", text.contains("tween(") || text.contains("durationMillis"))
        }
    }

    @Test
    fun story46_animatedSplashDrawsHelmetAndRevealsLogo() {
        val splash = allCode.getValue("Splash.kt")
        assertTrue("isti znak kao sistemski", splash.contains("painterResource(R.drawable.splash_icon)"))
        assertTrue("platno 288 dp kao sistemski splash", splash.contains("Modifier.requiredSize(288.dp)"))
        assertTrue("čisto crna", splash.contains("Color(0xFF000000)"))
        assertTrue("ukras bez opisa", splash.contains("contentDescription = null"))
        assertFalse("slova se ne crtaju ponovo", splash.contains("Text(") || splash.contains("drawText"))
        assertFalse("nije fokusabilan", splash.contains("focusable") || splash.contains("FocusRequester"))
        assertTrue("kaciga crtana perom", splash.contains("getSegment(") && splash.contains("PathMeasure()"))
        assertTrue("geometrija iz SplashHelmet", splash.contains("SplashHelmet.strokes"))
        assertTrue("znak otkriven maskom", splash.contains("BlendMode.DstIn"))
        assertTrue("odsjaj samo preko slova", splash.contains("BlendMode.SrcAtop"))
        assertTrue("zlato iz DNA", splash.contains("0xFFBFA36D"))
        assertTrue("prelaz preko providnosti", splash.contains("alpha = SplashTiming.alpha(elapsedMs)"))
        assertTrue("petlja je runSplash (pod JVM testom, SplashLoopTest)", splash.contains("runSplash("))
        assertTrue("sat kadrova u aplikaciji je withFrameMillis", splash.contains("nextFrameMs = { withFrameMillis { it } }"))
        assertTrue("OK preskače kroz runSplash", splash.contains("skipRequested = skipRequested"))
        assertTrue("kraj splasha javlja Activity-ju", splash.contains("onSplashActive(active)"))
        assertEquals("withFrameMillis samo kao sat za runSplash", 1, Regex("""withFrameMillis\s*\{""").findAll(splash).count())
        assertFalse("SplashHost ne javlja Activity-ju mimo runSplash", splash.contains("onSplashActive(true)") || splash.contains("onSplashActive(false)"))
        assertFalse("bez mrtvog stanja „započet“ (pregled N3)", splash.contains("rememberSaveable"))
        for ((name, text) in allCode) assertFalse("$name: bez Lottie", text.contains("lottie", ignoreCase = true))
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
        assertTrue(activity.contains("SplashHost(restored = restored, skipRequested = { splashSkipped }"))
        assertTrue("OK preskače preko SplashKeyGate", activity.contains("SplashKeyGate(onSkip = { splashSkipped = true })"))
        // 4.6: dispatchKeyEvent samo delegira odluku SplashKeyGate.dispatch (JVM test SplashTimingTest),
        // a super.dispatchKeyEvent postoji samo kao forward lambda, posle odluke.
        val dispatch = activity.substringAfter("override fun dispatchKeyEvent(event: KeyEvent): Boolean", "")
            .trim().removeSuffix("}").replace(Regex("""\s+"""), "")
        assertEquals(
            "dispatchKeyEvent mora biti tačno splashKeys.dispatch(...) { super.dispatchKeyEvent(event) }",
            "=splashKeys.dispatch(event.keyCode,event.action==KeyEvent.ACTION_DOWN,event.repeatCount,splashActive){super.dispatchKeyEvent(event)}",
            dispatch,
        )
        assertEquals("super.dispatchKeyEvent samo jednom, u forward lambdi", 1, Regex("""super\.dispatchKeyEvent""").findAll(activity).count())
        assertFalse("swallowsKey se ne zove mimo SplashKeyGate", activity.contains("swallowsKey"))
        for ((name, text) in allCode) {
            assertFalse("$name: splash ne registruje svoj Back", text.contains("BackHandler") || text.contains("onBackPressedDispatcher"))
            assertFalse("$name: bez core-splashscreen", text.contains("installSplashScreen") || text.contains("setKeepOnScreenCondition"))
        }
    }

    @Test
    fun story01b_noNewDependency() {
        val catalog = File("../gradle/libs.versions.toml").readText()
        for (forbidden in listOf("splashscreen", "robolectric", "lottie", "espresso", "mockk", "mockito")) {
            assertFalse("bez $forbidden", catalog.contains(forbidden))
        }
        // #255: jedini dozvoljeni test paket za ekran je tačno onaj koji je Boby odobrio (AndroidTestPackageContractTest).
        assertEquals(AndroidTestPackageContractTest.APPROVED_UI_TEST_LIBS, AndroidTestPackageContractTest.uiTestLibsInCatalog(catalog))
        val gradle = File("build.gradle.kts").readText()
        assertEquals(AndroidTestPackageContractTest.APPROVED_ANDROID_TEST, AndroidTestPackageContractTest.deps(gradle, "androidTestImplementation"))
    }
}
