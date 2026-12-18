package rs.agoga.tvfinder

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * #255 (Aleksandar #254, Boby): androidTest paket je tačno ui-test-junit4 + ui-test-manifest (verzije iz Compose BOM-a),
 * androidx.test:runner 1.7.0 i androidx.test.ext:junit 1.3.0. Ništa drugo novo; ništa od toga u release
 * (checkReleaseNoTestCode uz assembleRelease: graf zavisnosti, dex i spojeni manifest).
 */
class AndroidTestPackageContractTest {

    companion object {
        /** Biblioteke iz kataloga čiji modul počinje sa ui-test. */
        val APPROVED_UI_TEST_LIBS = setOf("androidx.compose.ui:ui-test-junit4", "androidx.compose.ui:ui-test-manifest")

        val APPROVED_ANDROID_TEST = setOf(
            "platform(libs.androidx.compose.bom)",
            "libs.androidx.compose.ui.test.junit4",
            "libs.androidx.test.runner",
            "libs.androidx.test.ext.junit",
        )

        private val LIBRARY = Regex("""^\s*[\w-]+\s*=\s*\{\s*group\s*=\s*"([^"]+)"\s*,\s*name\s*=\s*"([^"]+)"(.*)}\s*$""", RegexOption.MULTILINE)

        /** "group:name" svih biblioteka iz kataloga, sa ostatkom reda (version.ref ili ništa). */
        fun libraries(catalog: String): Map<String, String> =
            LIBRARY.findAll(catalog.lines().joinToString("\n") { it.substringBefore("#") })
                .associate { "${it.groupValues[1]}:${it.groupValues[2]}" to it.groupValues[3] }

        fun uiTestLibsInCatalog(catalog: String): Set<String> =
            libraries(catalog).keys.filter { it.substringAfter(":").startsWith("ui-test") }.toSet()

        /** Argumenti svih poziva [configuration](...) u bloku dependencies. */
        fun deps(gradle: String, configuration: String): Set<String> =
            Regex("""^\s*$configuration\((.+)\)\s*$""", RegexOption.MULTILINE).findAll(gradle).map { it.groupValues[1].trim() }.toSet()
    }

    private val catalog = File("../gradle/libs.versions.toml").readText()
    private val gradle = File("build.gradle.kts").readText()

    @Test
    fun p255_catalogHasExactlyTheApprovedTestLibraries() {
        val libs = libraries(catalog)
        val testLibs = libs.filterKeys { it.startsWith("androidx.test") || it.substringAfter(":").startsWith("ui-test") }
        assertEquals(
            setOf("androidx.compose.ui:ui-test-junit4", "androidx.compose.ui:ui-test-manifest", "androidx.test:runner", "androidx.test.ext:junit"),
            testLibs.keys,
        )
        // ui-test bez svoje verzije: dolazi iz Compose BOM 2026.12.00.
        assertFalse(testLibs.getValue("androidx.compose.ui:ui-test-junit4").contains("version"))
        assertFalse(testLibs.getValue("androidx.compose.ui:ui-test-manifest").contains("version"))
        assertTrue(Regex("""^androidxTestRunner\s*=\s*"1\.7\.0"""", RegexOption.MULTILINE).containsMatchIn(catalog))
        assertTrue(Regex("""^androidxTestExtJunit\s*=\s*"1\.3\.0"""", RegexOption.MULTILINE).containsMatchIn(catalog))
        assertTrue(Regex("""^composeBom\s*=\s*"2026\.12\.00"""", RegexOption.MULTILINE).containsMatchIn(catalog))
        for (forbidden in listOf("robolectric", "lottie", "espresso", "mockk", "mockito", "uiautomator", "orchestrator", "truth", "kaspresso")) {
            assertFalse("bez $forbidden", catalog.contains(forbidden, ignoreCase = true))
        }
    }

    @Test
    fun p255_onlyApprovedTestConfigurations() {
        assertEquals(APPROVED_ANDROID_TEST, deps(gradle, "androidTestImplementation"))
        assertEquals(setOf("libs.androidx.compose.ui.test.manifest"), deps(gradle, "debugImplementation"))
        for (other in listOf("androidTestRuntimeOnly", "androidTestCompileOnly", "releaseImplementation", "androidTestUtil", "kapt", "ksp")) {
            assertTrue("bez $other", deps(gradle, other).isEmpty())
        }
        // Test biblioteke se ne pojavljuju ni u implementation ni u testImplementation.
        for (conf in listOf("implementation", "testImplementation")) {
            assertTrue(deps(gradle, conf).none { it.contains("test.junit4") || it.contains("test.manifest") || it.contains("androidx.test") })
        }
        assertTrue(gradle.contains("testInstrumentationRunner = \"androidx.test.runner.AndroidJUnitRunner\""))
    }

    @Test
    fun p255_releaseIsCheckedForTestCode() {
        assertTrue(gradle.contains("abstract class CheckReleaseNoTestCodeTask"))
        assertTrue(gradle.contains("DexScan.testTypes(dex)"))
        assertTrue(gradle.contains("\"androidx.activity.ComponentActivity\""))
        assertTrue(
            Regex("""tasks\.matching\s*\{\s*it\.name\s+in\s+setOf\(\s*"assembleRelease"\s*,\s*"check"\s*\)\s*}\s*\.configureEach\s*\{\s*dependsOn\(\s*noTestCode\s*\)\s*}""")
                .containsMatchIn(gradle),
        )
    }

    @Test
    fun p255_androidTestUsesFakesOnly() {
        // Testovi ekrana ne prave AppContainer (pravi ključevi, mreža) i ne znaju adresu TV-a.
        val dir = File("src/androidTest")
        val code = dir.walkTopDown().filter { it.isFile && it.extension == "kt" }.associate { it.name to it.readText() }
        assertTrue("androidTest postoji", code.isNotEmpty())
        for ((name, text) in code) {
            assertFalse("$name: bez AppContainer", Regex("""\bAppContainer\s*\(""").containsMatchIn(text))
            assertFalse("$name: bez adrese TV-a", text.contains("192.168."))
            assertFalse("$name: bez stvarnih API adresa", text.contains("https://"))
        }
    }
}
