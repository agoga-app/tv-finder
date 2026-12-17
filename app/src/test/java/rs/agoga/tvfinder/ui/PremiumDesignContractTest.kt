package rs.agoga.tvfinder.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.tmdb.TmdbClient
import rs.agoga.tvfinder.data.tmdb.dto.DetailsDto
import rs.agoga.tvfinder.data.tmdb.dto.ResultDto
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.Suggestion
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.ui.components.cardKey
import rs.agoga.tvfinder.ui.search.PanelEntry
import rs.agoga.tvfinder.ui.search.SearchFocus
import rs.agoga.tvfinder.ui.search.SearchPhase
import rs.agoga.tvfinder.ui.search.SearchUiState
import rs.agoga.tvfinder.ui.search.panelEntry
import rs.agoga.tvfinder.ui.search.searchRows
import rs.agoga.tvfinder.ui.title.serviceLogoPath

/**
 * Premium v2 (Aleksandar #239, DESIGN.md Sally #240), Amelia 0.9-pilot: ugovor nad čistom logikom i kodom ui/ za ono što se
 * bez compose ui-test ne vidi u JVM-u: redovi kao vodoravne trake, panel fokusiranog naslova, backdrop iz TMDB
 * odgovora (najviše w1280, bez novog hosta), fokus u fazi crtanja, slika tek kad fokus stane, bez Modifier.blur.
 */
class PremiumDesignContractTest {

    private fun card(id: Int, title: String = "T$id", backdrop: String? = null) =
        TitleCard(TitleRef(MediaType.MOVIE, id), title, title, 2000, "o$id", "/p$id.jpg", backdropPath = backdrop)

    private val uiDir = File("src/main/java/rs/agoga/tvfinder/ui")

    private fun code(file: File): String =
        file.readText().replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "").lines().joinToString("\n") { it.substringBefore("//") }

    private val ui: Map<String, String> by lazy {
        uiDir.walkTopDown().filter { it.extension == "kt" }.associate { it.relativeTo(uiDir).invariantSeparatorsPath to code(it) }
    }

    @Test
    fun rails_titlesAndSuggestionsAreOneRowEach() {
        val titles = (1..14).map { card(it) }
        val s = Suggestion(card(99), "short and dark")
        val rows = searchRows(SearchUiState(phase = SearchPhase.Results("q", titles, listOf(s), false, null)))
        assertEquals(listOf(SearchFocus.QUERY, SearchFocus.PHONE, SearchFocus.SEARCH, SearchFocus.SETTINGS), rows[0])
        assertEquals(listOf(cardKey(SearchFocus.SUGGESTION, s.card)), rows[1])
        assertEquals("svih 14 naslova u jednom redu", titles.map { cardKey(SearchFocus.TITLE, it) }, rows[2])
        assertEquals(3, rows.size)
    }

    @Test
    fun panel_followsFocusedCardWithReasonForSuggestions() {
        val titles = listOf(card(1, backdrop = "/b1.jpg"), card(2))
        val s = Suggestion(card(3), "like Dark, but shorter")
        val results = SearchPhase.Results("q", titles, listOf(s), false, null)
        assertEquals(PanelEntry(s.card, "like Dark, but shorter"), panelEntry(results, cardKey(SearchFocus.SUGGESTION, s.card)))
        assertEquals(PanelEntry(titles[0], null), panelEntry(results, cardKey(SearchFocus.TITLE, titles[0])))
        assertEquals("/b1.jpg", panelEntry(results, cardKey(SearchFocus.TITLE, titles[0]))?.card?.backdropPath)
        assertNull("zaglavlje nema panel", panelEntry(results, SearchFocus.QUERY))
        assertNull(panelEntry(results, null))
    }

    @Test
    fun backdrop_comesFromExistingTmdbResponses() {
        val dto = ResultDto(id = 5, mediaType = "movie", title = "Dune", backdropPath = "/bd.jpg", posterPath = "/p.jpg")
        assertEquals("/bd.jpg", TmdbClient.toCard(dto, MediaType.MOVIE)?.backdropPath)
        assertNull("prazan backdrop = bez slike", TmdbClient.toCard(dto.copy(backdropPath = " "), MediaType.MOVIE)?.backdropPath)
        val details = TmdbClient.toDetails(DetailsDto(id = 5, title = "Dune", backdropPath = "/bd2.jpg"), TitleRef(MediaType.MOVIE, 5), "RS")
        assertEquals("/bd2.jpg", details.card.backdropPath)
        // Bez novog hosta: sve slike idu kroz TmdbImages (image.tmdb.org).
        for ((name, text) in ui) {
            assertFalse("$name: adresa slike mimo TmdbImages", text.contains("image.tmdb.org") || text.contains("\"https://"))
            assertFalse("$name: original veličina slike", text.contains("\"original\""))
        }
    }

    @Test
    fun watchButton_logoFromAvailabilityWeAlreadyHave() {
        val netflix = Provider(8, "Netflix", "/nf.jpg")
        val other = Provider(2, "Apple TV", "/apple.jpg")
        val details = TitleDetails(card(1), null, null, Availability(listOf(other, netflix), emptyList(), emptyList()), null)
        assertEquals("/nf.jpg", serviceLogoPath(details, ServiceId.NETFLIX))
        assertNull(serviceLogoPath(details, ServiceId.MAX))
        assertNull(serviceLogoPath(null, ServiceId.NETFLIX))
    }

    @Test
    fun motion_focusDrawnInDrawPhaseAndBackdropDebounced() {
        val surface = ui.getValue("components/FocusSurface.kt")
        assertTrue("fokus: uvećanje i podizanje u graphicsLayer", surface.contains(".graphicsLayer {") && surface.contains("translationY"))
        assertTrue("okvir, sjaj i zatamnjenje u fazi crtanja", surface.contains(".drawWithContent {"))
        assertTrue("FastOutSlowIn 200 ms iz teme", surface.contains("AppMotion.focus()"))
        val images = ui.getValue("components/PosterImage.kt")
        assertTrue("slika naslova tek kad fokus stane", images.contains("delay(AppMotion.SETTLE_MS)"))
        assertTrue("prikaz tek posle učitavanja u Coil keš", images.contains("if (result is SuccessResult) shown = url"))
        assertTrue("crossfade slike naslova", images.contains("Crossfade(targetState = shown, animationSpec = AppMotion.backdrop()"))
        assertTrue("plakat fade 250 ms", images.contains("crossfade(AppMotion.POSTER_FADE_MS)"))
        val search = ui.getValue("search/SearchScreen.kt")
        assertTrue("fokus podignut u stanje koje čitaju samo panel i pozadina", search.contains("val panelKey = remember { mutableStateOf("))
        assertTrue("panel prati fokus kroz settle", search.contains("delay(AppMotion.SETTLE_MS)"))
        val root = ui.getValue("AppRoot.kt")
        assertTrue("pamćenje fokusa ne rekomponuje ekran", root.contains("val screenFocus = remember { entry.focusKey }"))
        assertFalse("ekran ne dobija živ focusKey sa steka", root.contains("rememberedFocus = entry.focusKey"))
    }

    @Test
    fun noBlurAndNoNewDependency() {
        for ((name, text) in ui) assertFalse("$name: Modifier.blur ne radi ispod Androida 12 (minSdk 28)", text.contains(".blur("))
        val catalog = File("../gradle/libs.versions.toml").readText()
        for (lib in listOf("palette", "blurhash", "glide", "picasso", "lottie")) assertFalse("bez nove biblioteke $lib", catalog.contains(lib))
    }

    @Test
    fun versionIsAtLeast09Pilot() {
        // Premium izgled je ušao u 0.9-pilot (versionCode 9); kasnije verzije ga nose dalje (0.10-pilot, Epik 5).
        val script = File("build.gradle.kts").readText()
        val code = Regex("""versionCode = (\d+)""").find(script)!!.groupValues[1].toInt()
        assertTrue(code >= 9)
        assertTrue(Regex("""versionName = "0\.\d+-pilot"""").containsMatchIn(script))
    }
}
