package rs.agoga.tvfinder.ui

import androidx.compose.ui.text.TextStyle
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import rs.agoga.tvfinder.ui.theme.AppTypography

/**
 * Priča 0.3: ugovor nad kodom ui/ i strings.xml za kriterijume koji se bez compose ui-test ne vide u JVM-u:
 * tekstovi samo iz strings.xml na engleskom, nijedan tekst ispod 14 sp, svaki fokusabilni element ima
 * contentDescription, boje i veličine samo iz teme, Back samo kroz stek, fokus tek posle splasha.
 */
class Story03UiContractTest {

    private val uiDir = File("src/main/java/rs/agoga/tvfinder/ui")

    /** Kod bez komentara. */
    private fun code(file: File): String =
        file.readText()
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .lines()
            .joinToString("\n") { it.substringBefore("//") }

    private val uiCode: Map<String, String> by lazy {
        uiDir.walkTopDown().filter { it.extension == "kt" }.associate { it.relativeTo(uiDir).invariantSeparatorsPath to code(it) }
    }

    private val strings: Map<String, String> by lazy {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder()
            .parse(File("src/main/res/values/strings.xml")).documentElement
        val nodes = root.getElementsByTagName("string")
        (0 until nodes.length).map { nodes.item(it) as Element }.associate { it.getAttribute("name") to it.textContent }
    }

    @Test
    fun story03_everyTypographySlotIsAtLeast14sp() {
        // Svih 15 mesta tv-material Typography (i podrazumevani stil teksta) je iz DESIGN.md, ≥ 14 sp.
        val styles = AppTypography.javaClass.methods
            .filter { it.parameterCount == 0 && it.returnType == TextStyle::class.java && it.name.startsWith("get") }
            .associate { it.name to it.invoke(AppTypography) as TextStyle }
        assertEquals("svih 15 mesta", 15, styles.size)
        for ((slot, style) in styles) {
            assertTrue("$slot je ${style.fontSize}", style.fontSize.isSp && style.fontSize.value >= 14f)
        }
    }

    @Test
    fun story03_textsComeFromStringsXmlInEnglish() {
        for ((name, text) in uiCode) {
            assertFalse("$name: tekst kao literal u Text(...)", Regex("""Text\(\s*(text\s*=\s*)?"""").containsMatchIn(text))
            assertFalse("$name: contentDescription kao literal", Regex("""contentDescription\s*=\s*"""").containsMatchIn(text))
            for (ref in Regex("""R\.string\.(\w+)""").findAll(text).map { it.groupValues[1] }) {
                assertTrue("$name: R.string.$ref ne postoji u strings.xml", ref in strings)
            }
        }
        val serbian = Regex("""[čćžšđČĆŽŠĐ]""")
        for ((key, value) in strings) {
            assertFalse("strings.xml $key nije na engleskom: $value", serbian.containsMatchIn(value))
        }
    }

    @Test
    fun story03_colorsAndSizesOnlyFromTheme() {
        for ((name, text) in uiCode - setOf("theme/Theme.kt", "theme/DesignTokens.kt")) {
            assertFalse("$name: boja mimo teme", Regex("""Color\(0x""").containsMatchIn(text))
            assertFalse("$name: veličina teksta mimo teme", Regex("""\d\.sp\b|\bfontSize\s*=""").containsMatchIn(text))
            assertFalse("$name: dp broj mimo teme", Regex("""\d\.dp\b""").containsMatchIn(text))
        }
    }

    @Test
    fun story03_everyFocusableElementHasContentDescription() {
        // Jedini fokusabilni element je FocusSurface; contentDescription mu je obavezan String (ne null)
        // i ide u semantics. Ekrani ne prave svoje clickable/focusable.
        val focusApi = Regex("""\.(clickable|focusable|selectable|toggleable)\(|\bonClick\s*=\s*\{|Button\(\s*onClick""")
        // #255: okvir polja za tekst (TextInput) je drugi fokusabilni element: D-pad fokusira okvir, polje za unos tek
        // posle OK („Press OK to type“), da ekranska tastatura ne zarobi D-pad. I on ima obavezan contentDescription.
        val input = uiCode.getValue("components/TextInput.kt")
        assertEquals(listOf(".focusable("), focusApi.findAll(input).map { it.value }.filter { it.startsWith(".") }.toList())
        assertTrue(input.contains("    contentDescription: String,"))
        assertTrue(input.contains("semantics { this.contentDescription = contentDescription }"))
        assertTrue("okvir se ne fokusira tokom splasha", input.contains(".focusProperties { canFocus = focusEnabled }"))
        assertTrue("polje za unos samo posle OK", input.contains(".focusProperties { canFocus = editing && focusEnabled }"))
        for ((name, text) in uiCode - "components/FocusSurface.kt" - "components/TextInput.kt") {
            val hits = focusApi.findAll(text).map { it.value }.filter { it.startsWith(".") }.toList()
            assertTrue("$name: fokusabilno mimo FocusSurface: $hits", hits.isEmpty())
            assertFalse("$name: tv-material Button/Card/Surface(onClick) mimo FocusSurface",
                Regex("""\b(Button|Card|Surface|ClickableSurface)\(\s*onClick""").containsMatchIn(text))
        }
        val surface = uiCode.getValue("components/FocusSurface.kt")
        assertTrue(Regex("""fun FocusSurface\(\s*contentDescription: String,""").containsMatchIn(surface))
        assertTrue(surface.contains("semantics { this.contentDescription = contentDescription }"))
        for (component in listOf("components/Buttons.kt", "components/PosterCard.kt")) {
            val text = uiCode.getValue(component)
            assertFalse("$component: contentDescription ne sme biti nullable", text.contains("contentDescription: String?"))
            assertTrue(text.contains("contentDescription = contentDescription"))
        }
    }

    @Test
    fun story03_focusOnlyAfterSplashAndArrowsThroughFocusGrid() {
        val surface = uiCode.getValue("components/FocusSurface.kt")
        assertTrue("tokom splasha nema fokusa", surface.contains("focusProperties { canFocus = focusEnabled }"))
        assertTrue(surface.contains("val focusEnabled = LocalFocusEnabled.current"))
        val root = uiCode.getValue("AppRoot.kt")
        assertTrue(root.contains("LocalFocusEnabled provides !splashActive"))
        val host = uiCode.getValue("focus/FocusHost.kt")
        assertTrue("početni fokus iz InitialFocus, ključ je stanje splasha", Regex("""LaunchedEffect\(splashActive\)\s*\{\s*InitialFocus\.target\(""").containsMatchIn(host))
        assertTrue("strelice idu kroz FocusGrid.move", host.contains("grid.move(from, direction)"))
        val activity = File("src/main/java/rs/agoga/tvfinder/MainActivity.kt").readText()
        assertTrue("splash stanje je Compose stanje", activity.contains("private var splashActive by mutableStateOf(false)"))
        assertTrue(activity.contains("AppRoot(viewModel = appViewModel, splashActive = splashActive)"))
    }

    @Test
    fun story03_backOnlyThroughStackAndOnlyWhenItCanPop() {
        // UX-DR4: Back jedan korak; na korenu Back pripada sistemu (izlaz bez dijaloga).
        // #200: na korenu E1 sme da zatraži Back preko povratnog poziva (fokus nazad u polje upita); BackHandler je i dalje samo u AppRoot.
        val withBack = uiCode.filterValues { it.contains("BackHandler") || it.contains("onBackPressedDispatcher") }.keys
        assertEquals(setOf("AppRoot.kt"), withBack)
        val root = uiCode.getValue("AppRoot.kt")
        assertTrue(root.contains("BackHandler(enabled = stack.size > 1 || rootBack != null) { if (stack.size > 1) viewModel.back() else rootBack?.invoke() }"))
        assertTrue("E1 prijavljuje Back kroz povratni poziv", root.contains("onRootBack = { rootBack = it }"))
        assertTrue("sealed interface Screen", uiCode.getValue("AppViewModel.kt").contains("sealed interface Screen"))
    }

    @Test
    fun story03_noNavigationOrDiLibrary() {
        val catalog = File("../gradle/libs.versions.toml").readText()
        for (forbidden in listOf("navigation", "hilt", "dagger", "koin", "robolectric")) {
            assertFalse("bez $forbidden u katalogu", catalog.contains(forbidden))
        }
        // #255: ui-test samo tačno odobren par (ui-test-junit4 za androidTest, ui-test-manifest za debug).
        assertEquals(
            rs.agoga.tvfinder.AndroidTestPackageContractTest.APPROVED_UI_TEST_LIBS,
            rs.agoga.tvfinder.AndroidTestPackageContractTest.uiTestLibsInCatalog(catalog),
        )
    }
}
