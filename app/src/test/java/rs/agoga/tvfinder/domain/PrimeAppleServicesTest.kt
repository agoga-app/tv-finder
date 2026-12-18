package rs.agoga.tvfinder.domain

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.data.net.Http
import rs.agoga.tvfinder.data.wikidata.WikidataClient
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.MediaType
import rs.agoga.tvfinder.domain.model.Provider
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.model.TitleCard
import rs.agoga.tvfinder.domain.model.TitleDetails
import rs.agoga.tvfinder.domain.model.TitleLinkStrategy
import rs.agoga.tvfinder.domain.model.TitleRef
import rs.agoga.tvfinder.domain.port.AppleIdPort
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.LauncherPort
import rs.agoga.tvfinder.domain.port.NetflixIdPort
import rs.agoga.tvfinder.domain.port.TmdbPort
import rs.agoga.tvfinder.domain.usecase.AvailabilityResolver
import rs.agoga.tvfinder.domain.usecase.CardWhereFormatter
import rs.agoga.tvfinder.domain.usecase.CardWhereLine
import rs.agoga.tvfinder.domain.usecase.LaunchPlanner
import rs.agoga.tvfinder.ui.title.OtherOffer
import rs.agoga.tvfinder.ui.title.TitleNav
import rs.agoga.tvfinder.ui.title.TitleViewModel
import rs.agoga.tvfinder.ui.title.WhereToWatch

/**
 * Prime Video i Apple TV (prosirenje-usluga.md §3, Boby #268): katalog i filter regiona, plan pokretanja
 * (instalirano / nije, ID ima / nema, 403, istek roka), Wikidata P9751/P9586. Bez prave mreže (MockWebServer i lažni portovi).
 */
class PrimeAppleServicesTest {
    private val wiki = MockWebServer().apply { start() }
    private val wikidata = WikidataClient(Http.client(), wiki.url("/w/api.php").toString())

    @After fun tearDown() = wiki.close()

    // ID-jevi sa Wikidata (Winston, §2.2, provereno 18.12.).
    private val severanceId = "umc.cmc.1srk2goyh2q2zdxcx605w8vtx"
    private val killersId = "umc.cmc.5x1fg9vferlfeutzpq6rra1zf"

    private val prime = Provider(9, "Amazon Prime Video", "/prime.jpg")
    private val apple = Provider(350, "Apple TV", "/apple.jpg")

    private fun card(type: MediaType, title: String) = TitleCard(TitleRef(type, 1), title, title, 2022, "", null)

    private fun details(type: MediaType, vararg streaming: Provider, rent: List<Provider> = emptyList(), buy: List<Provider> = emptyList(), qid: String? = "Q101096725") =
        TitleDetails(card(type, "Severance"), null, null, Availability(streaming.toList(), rent, buy), qid)

    private fun claims(property: String, vararg values: String) =
        """{"claims":{"$property":[""" + values.joinToString(",") { """{"mainsnak":{"datavalue":{"value":"$it","type":"string"}}}""" } + "]}}"

    private val noNetflix = object : NetflixIdPort { override suspend fun netflixId(wikidataId: String): String? = null }

    private fun applePort(id: String?, delayMs: Long = 0) = object : AppleIdPort {
        val asked = mutableListOf<Pair<String, Boolean>>()
        override suspend fun appleId(wikidataId: String, series: Boolean): String? {
            asked += wikidataId to series
            if (delayMs > 0) delay(delayMs)
            return id
        }
    }

    // ---- katalog i region ----

    @Test fun catalogRows_followWinstonSection3() {
        val p = ServiceCatalog[ServiceId.PRIME_VIDEO]
        assertEquals("Prime Video", p.displayName)
        assertEquals("com.amazon.amazonvideo.livingroom", p.androidPackage)
        assertEquals(setOf(9, 119, 2100), p.tmdbProviderIds)
        assertEquals(TitleLinkStrategy.HOME_ONLY, p.titleLinkStrategy)
        assertNull("Prime: bez linka na pretragu dok ga TV ne potvrdi", p.searchUrlPrefix)

        val a = ServiceCatalog[ServiceId.APPLE_TV]
        assertEquals("Apple TV", a.displayName)
        assertEquals("com.apple.atve.androidtv.appletv", a.androidPackage)
        assertEquals(setOf(350), a.tmdbProviderIds)
        assertEquals(TitleLinkStrategy.APPLE_WIKIDATA_P9751_P9586, a.titleLinkStrategy)
        assertNull(a.searchUrlPrefix)

        // Prodavnice (kupovina) nisu pretplata: Amazon Video 10, Apple TV Store 2.
        assertNull(ServiceCatalog.byProviderId(10))
        assertNull(ServiceCatalog.byProviderId(2))
        // Postojeće usluge i njihov redosled se ne menjaju; nove idu na kraj.
        assertEquals(
            listOf(ServiceId.NETFLIX, ServiceId.MAX, ServiceId.DISNEY_PLUS, ServiceId.PRIME_VIDEO, ServiceId.APPLE_TV),
            ServiceCatalog.all.map { it.id },
        )
        val ids = ServiceCatalog.all.flatMap { it.tmdbProviderIds }
        assertEquals("provider_id pripada samo jednoj usluzi", ids.size, ids.toSet().size)
    }

    @Test fun regionFilter_includesPrimeVariantsAndApple_storesStayOutside() {
        for (id in listOf(9, 119, 2100)) {
            val r = AvailabilityResolver.resolve(Availability(listOf(Provider(id, "Amazon Prime Video", null)), emptyList(), emptyList()))
            assertEquals("provider $id", listOf(ServiceId.PRIME_VIDEO), r.subscription)
        }
        val both = AvailabilityResolver.resolve(Availability(listOf(apple, prime, Provider(8, "Netflix", null)), emptyList(), emptyList()))
        assertEquals(listOf(ServiceId.NETFLIX, ServiceId.PRIME_VIDEO, ServiceId.APPLE_TV), both.subscription)
        assertTrue(both.otherSubscription.isEmpty())

        // Apple TV Store (2) i Amazon Video (10) samo u kupovini/iznajmljivanju: nema dugmeta.
        val stores = AvailabilityResolver.resolve(
            Availability(emptyList(), rent = listOf(Provider(10, "Amazon Video", null)), buy = listOf(Provider(2, "Apple TV Store", null))),
        )
        assertTrue(stores.subscription.isEmpty())
        // Region bez ovih usluga (npr. RS bez 350, §2.2): Apple TV se ne pojavljuje.
        val rs = AvailabilityResolver.resolve(Availability(listOf(prime), emptyList(), emptyList()))
        assertEquals(listOf(ServiceId.PRIME_VIDEO), rs.subscription)
    }

    @Test fun cardWhere_namesAndBadgesForNewServices_installedFirst() {
        val av = Availability(listOf(prime, Provider(119, "Amazon Prime Video", "/prime2.jpg"), apple, Provider(999, "SkyShowtime", "/sky.jpg")), emptyList(), emptyList())
        val w = CardWhereFormatter.summarize(av, setOf(ServiceId.APPLE_TV))
        assertEquals(listOf("Apple TV", "Prime Video", "SkyShowtime"), w.logos.map { it.name })
        assertEquals(listOf(true, false, false), w.logos.map { it.installed })
        assertEquals("Prime 9 i 119 su jedna značka", "/prime.jpg", w.logos[1].logoPath)
        assertEquals("Apple TV · Prime Video · SkyShowtime", CardWhereFormatter.streamingText((w.line as CardWhereLine.Streaming).names))
    }

    // ---- Prime Video: samo početni ekran ----

    @Test fun prime_installed_isHomeWithoutSearchUri_andNeverAsksWikidata() = runBlocking {
        val asked = applePort(severanceId)
        val planner = LaunchPlanner(noNetflix, appleIds = asked)
        val d = details(MediaType.TV, prime)
        assertEquals(listOf(LaunchPlan.Home(ServiceId.PRIME_VIDEO, "Severance", null)), planner.plans(d, setOf(ServiceId.PRIME_VIDEO)))
        assertFalse(planner.canLinkTitle(ServiceId.PRIME_VIDEO, d))
        assertTrue(asked.asked.isEmpty())
    }

    @Test fun prime_notInstalled_noPlan() = runBlocking {
        val planner = LaunchPlanner(noNetflix, appleIds = applePort(severanceId))
        assertTrue(planner.plans(details(MediaType.TV, prime), setOf(ServiceId.NETFLIX)).isEmpty())
    }

    // ---- Apple TV: link na naslov ----

    @Test fun apple_series_idFound_isShowTitleLink() = runBlocking {
        val port = applePort(severanceId)
        val planner = LaunchPlanner(noNetflix, appleIds = port)
        val d = details(MediaType.TV, apple)
        val plans = planner.plans(d, setOf(ServiceId.APPLE_TV))
        assertEquals(listOf(LaunchPlan.TitleLink(ServiceId.APPLE_TV, "https://tv.apple.com/show/$severanceId", emptyMap())), plans)
        assertEquals(listOf("Q101096725" to true), port.asked)
        assertTrue(planner.canLinkTitle(ServiceId.APPLE_TV, d))
    }

    @Test fun apple_movie_idFound_isMovieTitleLink() = runBlocking {
        val port = applePort(killersId)
        val planner = LaunchPlanner(noNetflix, appleIds = port)
        val plan = planner.plan(ServiceId.APPLE_TV, details(MediaType.MOVIE, apple, qid = "Q66316924"))
        assertEquals(LaunchPlan.TitleLink(ServiceId.APPLE_TV, "https://tv.apple.com/movie/$killersId", emptyMap()), plan)
        assertEquals(listOf("Q66316924" to false), port.asked)
    }

    @Test fun apple_noIdOrNoQ_isHome() = runBlocking {
        val home = LaunchPlan.Home(ServiceId.APPLE_TV, "Severance", null)
        assertEquals(home, LaunchPlanner(noNetflix, appleIds = applePort(null)).plan(ServiceId.APPLE_TV, details(MediaType.TV, apple)))
        val noQ = details(MediaType.TV, apple, qid = null)
        val planner = LaunchPlanner(noNetflix, appleIds = applePort(severanceId))
        assertEquals(home, planner.plan(ServiceId.APPLE_TV, noQ))
        assertFalse(planner.canLinkTitle(ServiceId.APPLE_TV, noQ))
        // Bez porta (npr. stari test-planer): uvek početni ekran, i pritisak ne čeka Wikidata.
        val bare = LaunchPlanner(noNetflix)
        assertEquals(home, bare.plan(ServiceId.APPLE_TV, details(MediaType.TV, apple)))
        assertFalse(bare.canLinkTitle(ServiceId.APPLE_TV, details(MediaType.TV, apple)))
    }

    @Test fun apple_notInstalled_noPlan() = runBlocking {
        val port = applePort(severanceId)
        val planner = LaunchPlanner(noNetflix, appleIds = port)
        assertTrue(planner.plans(details(MediaType.TV, apple, prime), setOf(ServiceId.NETFLIX)).isEmpty())
        assertTrue("neinstalirana usluga ne pita Wikidata", port.asked.isEmpty())
    }

    @Test fun apple_timeout_screen5s_isHome_pressRetry8s_isLink() = runTest {
        val slow = applePort(severanceId, delayMs = 6_000)
        val planner = LaunchPlanner(noNetflix, appleIds = slow)
        val d = details(MediaType.TV, apple)
        assertEquals(LaunchPlanner.SCREEN_DEADLINE_MS, 5_000L)
        assertEquals(LaunchPlan.Home(ServiceId.APPLE_TV, "Severance", null), planner.plan(ServiceId.APPLE_TV, d))
        assertEquals(
            LaunchPlanner.appleTitleLink(severanceId, series = true),
            planner.plan(ServiceId.APPLE_TV, d, LaunchPlanner.PRESS_DEADLINE_MS),
        )
        val tooSlow = LaunchPlanner(noNetflix, appleIds = applePort(severanceId, delayMs = 9_000))
        assertEquals(LaunchPlan.Home(ServiceId.APPLE_TV, "Severance", null), tooSlow.plan(ServiceId.APPLE_TV, d, LaunchPlanner.PRESS_DEADLINE_MS))
    }

    // ---- Wikidata P9751 / P9586 (pravi WikidataClient, MockWebServer) ----

    @Test fun wikidata_seriesAsksP9751_movieAsksP9586_sameUserAgent_andCaches() = runBlocking {
        wiki.enqueue(MockResponse.Builder().code(200).body(claims("P9751", severanceId)).build())
        wiki.enqueue(MockResponse.Builder().code(200).body(claims("P9586", killersId)).build())
        assertEquals(severanceId, wikidata.appleId("Q101096725", series = true))
        assertEquals(killersId, wikidata.appleId("Q66316924", series = false))
        assertEquals(severanceId, wikidata.appleId("Q101096725", series = true))
        assertEquals("keš po (Q, svojstvo)", 2, wiki.requestCount)
        val r1 = wiki.takeRequest()
        assertEquals("wbgetclaims", r1.url.queryParameter("action"))
        assertEquals("P9751", r1.url.queryParameter("property"))
        assertEquals("Q101096725", r1.url.queryParameter("entity"))
        assertEquals(Http.USER_AGENT, r1.headers["User-Agent"])
        assertEquals(Http.USER_AGENT, r1.headers["Api-User-Agent"])
        assertEquals("P9586", wiki.takeRequest().url.queryParameter("property"))
    }

    @Test fun wikidata_403_isHome_neverCachedAsNoId_nextPressLinks() = runBlocking {
        wiki.enqueue(MockResponse.Builder().code(403).body("Please set a user-agent and respect our robot policy").build())
        wiki.enqueue(MockResponse.Builder().code(200).body(claims("P9751", severanceId)).build())
        val planner = LaunchPlanner(noNetflix, appleIds = wikidata)
        val d = details(MediaType.TV, apple)
        assertEquals(LaunchPlan.Home(ServiceId.APPLE_TV, "Severance", null), planner.plan(ServiceId.APPLE_TV, d))
        assertTrue(planner.canLinkTitle(ServiceId.APPLE_TV, d))
        assertEquals(LaunchPlanner.appleTitleLink(severanceId, true), planner.plan(ServiceId.APPLE_TV, d, LaunchPlanner.PRESS_DEADLINE_MS))
        assertEquals(2, wiki.requestCount)
    }

    @Test fun wikidata_missingClaimIsCachedAsNoId() = runBlocking {
        wiki.enqueue(MockResponse.Builder().code(200).body("""{"claims":{}}""").build())
        assertNull(wikidata.appleId("Q1", series = false))
        assertNull(wikidata.appleId("Q1", series = false))
        assertNull(wikidata.appleId("not-a-q", series = true))
        assertEquals(1, wiki.requestCount)
    }

    @Test fun wikidata_appleIdAcceptsOnlyUmcCmcShape() {
        assertEquals(severanceId, WikidataClient.parseAppleShow(claims("P9751", severanceId)))
        assertEquals("umc.cmc.vtoh0mn0xn7t3c643xqonfzy", WikidataClient.parseAppleShow(claims("P9751", "umc.cmc.vtoh0mn0xn7t3c643xqonfzy")))
        assertEquals(killersId, WikidataClient.parseAppleMovie(claims("P9586", killersId)))
        assertEquals("prvi ispravan", severanceId, WikidataClient.parseAppleShow(claims("P9751", "severance", severanceId)))
        assertNull("pogrešno svojstvo", WikidataClient.parseAppleMovie(claims("P9751", killersId)))
        val bad = listOf(
            "umc.cmc.1srk2goyh2q2zdxcx605w8vtx/x",
            "umc.cmc.1srk2goyh2q2zdxcx605w8vtx?x=1",
            "umc.cmc.1SRK2GOYH2Q2ZDXCX605W8VTX",
            "umc.cmc.short",
            "umc.cmc." + "a".repeat(26),
            "umcXcmc.1srk2goyh2q2zdxcx605w8vtx",
            "severance/umc.cmc.1srk2goyh2q2zdxcx605w8vtx",
            "../umc.cmc.1srk2goyh2q2zdxcx605w8vtx",
            " umc.cmc.1srk2goyh2q2zdxcx605w8vtx",
            "https://evil.example/umc.cmc.1srk2goyh2q2zdxcx605w8vtx",
            "",
        )
        for (v in bad) assertNull(v, WikidataClient.parseAppleShow(claims("P9751", v)))
    }

    // ---- E2: „nije instalirano na ovom TV-u“ i pritisak na dugme ----

    private class Installed(set: Set<ServiceId>) : InstalledAppsPort {
        override val installed: StateFlow<Set<ServiceId>> = MutableStateFlow(set)
        var refreshes = 0
        override fun refresh() { refreshes++ }
    }

    private class Tmdb(private val d: TitleDetails) : TmdbPort {
        override suspend fun searchMulti(query: String) = AppResult.Ok(emptyList<TitleCard>())
        override suspend fun search(query: String, mediaType: MediaType?, year: Int?) = AppResult.Ok(emptyList<TitleCard>())
        override suspend fun details(ref: TitleRef) = AppResult.Ok(d)
        override suspend fun watchProviders(ref: TitleRef) = AppResult.Ok(d.availability)
    }

    private class Launcher(private val outcome: LaunchOutcome) : LauncherPort {
        val launched = mutableListOf<LaunchPlan>()
        override fun launch(plan: LaunchPlan): LaunchOutcome {
            launched += plan
            return outcome
        }
    }

    /** backgroundScope se ne čeka u advanceUntilIdle; kao ScreenViewModelsTest: pomeri vreme pa pokreni. */
    private fun TestScope.idle() {
        advanceTimeBy(60_000)
        runCurrent()
    }

    private fun vm(d: TitleDetails, installed: Installed, launcher: LauncherPort, apple: AppleIdPort?, scope: TestScope) =
        TitleViewModel(d.card, Tmdb(d), installed, LaunchPlanner(noNetflix, appleIds = apple), launcher, scope.backgroundScope)

    @Test fun titleScreen_notInstalled_showsBothInAlsoOnWithoutButtons() = runTest {
        val d = details(MediaType.TV, apple, prime)
        val none = vm(d, Installed(setOf(ServiceId.NETFLIX)), Launcher(LaunchOutcome.OpenedTitle), applePort(severanceId), this)
        idle()
        assertEquals(WhereToWatch.NoneInstalled(listOf("Prime Video", "Apple TV"), emptyList(), emptyList()), none.state.value.where)

        val onlyPrime = vm(d, Installed(setOf(ServiceId.PRIME_VIDEO)), Launcher(LaunchOutcome.OpenedHome), applePort(severanceId), this)
        idle()
        val w = onlyPrime.state.value.where as WhereToWatch.Buttons
        assertEquals(listOf(ServiceId.PRIME_VIDEO), w.buttons.map { it.service })
        assertEquals(listOf(OtherOffer("Apple TV", notInstalled = true)), w.alsoOn)
    }

    @Test fun titleScreen_primePress_goesToSearchInApp_appleLinkOpensTitle() = runTest {
        val d = details(MediaType.TV, prime, apple)
        val launcher = Launcher(LaunchOutcome.OpenedTitle)
        val v = vm(d, Installed(setOf(ServiceId.PRIME_VIDEO, ServiceId.APPLE_TV)), launcher, applePort(severanceId), this)
        idle()
        val buttons = (v.state.value.where as WhereToWatch.Buttons).buttons
        assertEquals(listOf(ServiceId.PRIME_VIDEO, ServiceId.APPLE_TV), buttons.map { it.service })

        v.watch(buttons[0])
        idle()
        assertEquals("Prime: E3 pa početni ekran, kao Disney+", TitleNav.SearchInApp(ServiceId.PRIME_VIDEO), v.state.value.nav)
        v.navConsumed()

        v.watch(buttons[1])
        idle()
        assertEquals(listOf<LaunchPlan>(LaunchPlanner.appleTitleLink(severanceId, true)), launcher.launched)
        assertNull(v.state.value.nav)
    }

    @Test fun titleScreen_appleLinkRejected_goesToSearchInApp_appGone_showsMissing() = runTest {
        val d = details(MediaType.TV, apple)
        val rejected = vm(d, Installed(setOf(ServiceId.APPLE_TV)), Launcher(LaunchOutcome.NeedsHome), applePort(severanceId), this)
        idle()
        rejected.watch((rejected.state.value.where as WhereToWatch.Buttons).buttons.single())
        assertEquals(TitleNav.SearchInApp(ServiceId.APPLE_TV), rejected.state.value.nav)

        val installed = Installed(setOf(ServiceId.APPLE_TV))
        val gone = vm(d, installed, Launcher(LaunchOutcome.ServiceUnavailable), applePort(severanceId), this)
        idle()
        gone.watch((gone.state.value.where as WhereToWatch.Buttons).buttons.single())
        assertEquals(ServiceId.APPLE_TV, gone.state.value.missingService)
        assertEquals(1, installed.refreshes)
    }
}
