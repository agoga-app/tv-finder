package rs.agoga.tvfinder.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import rs.agoga.tvfinder.di.AppContainer
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.platform.phoneinput.LanAddress
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress

/** AD-6 i AD-14: manifest <queries> = paketi iz kataloga; samo četiri dozvoljene adrese. */
class ServiceCatalogTest {
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    @Test fun manifestQueriesMatchCatalogExactly() {
        val queried = Regex("""<package android:name="([^"]+)"""").findAll(manifest).map { it.groupValues[1] }.toSet()
        assertEquals(ServiceCatalog.all.map { it.androidPackage }.toSet(), queried)
    }

    @Test fun onlyApprovedHosts() {
        val hosts = AppContainer.ALL.map { java.net.URI(it).host }.toSet()
        assertEquals(setOf("api.themoviedb.org", "image.tmdb.org", "api.anthropic.com", "www.wikidata.org"), hosts)
        val src = File("src/main/java").walk().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        val found = Regex("""https?://([a-zA-Z0-9.-]+)""").findAll(src).map { it.groupValues[1] }.toSet()
        // www.netflix.com, play.max.com (#200 item 6) i tv.apple.com (prosirenje-usluga.md §2.2) su samo adrese u VIEW
        // nameri za aplikaciju usluge (uvek sa paketom usluge); aplikacija ih ne zove.
        // github.com (0.7-pilot) je samo kontakt u User-Agent-u po pravilu Wikimedie (Http.USER_AGENT); aplikacija ga ne zove.
        assertEquals(hosts + "www.netflix.com" + "play.max.com" + "tv.apple.com" + "github.com", found)
        val githubUses = Regex("""https?://github\.com""").findAll(src).count()
        assertEquals("github.com samo u Http.USER_AGENT", 1, githubUses)
        assertEquals(true, rs.agoga.tvfinder.data.net.Http.USER_AGENT.contains("https://github.com/agoga-app/tv-finder"))
    }

    /**
     * 0.8-pilot (Boby #229): „Type on phone“ nije nova udaljena adresa. Jedina adresa sastavljena u kodu je URL
     * lokalnog servera (`http://<LAN IPv4>:<port>/t/<token>`) u PhoneInputServer; LanAddress prima samo privatne
     * IPv4 adrese; ServerSocket postoji samo tamo; stranica nema spoljnih resursa.
     */
    @Test fun lanServerIsTheOnlyComposedAddressAndStaysLocal() {
        val serverPath = "src/main/java/rs/agoga/tvfinder/platform/phoneinput/PhoneInputServer.kt"
        val files = File("src/main/java").walk().filter { it.extension == "kt" }.associate { it.invariantSeparatorsPath to it.readText() }
        val composed = files.filterValues { Regex("""https?://\$""").containsMatchIn(it) }.keys
        assertEquals(setOf(serverPath), composed)
        val server = files.getValue(serverPath)
        val url = "http://\${bindAddress.hostAddress}:\${socket.localPort}/t/\$token"
        assertEquals(1, Regex(Regex.escape(url)).findAll(server).count())
        assertEquals(setOf(serverPath), files.filterValues { it.contains("ServerSocket(") }.keys)
        assertEquals("bind samo na izabranu LAN adresu", true, server.contains("socket.bind(InetSocketAddress(bindAddress, port)"))
        val lan = { ip: String -> LanAddress.Candidate("wlan0", InetAddress.getByName(ip) as Inet4Address) }
        assertEquals("javna adresa nikad", null, LanAddress.choose(listOf(lan("93.87.1.1"))))
        assertEquals("192.168.0.10", LanAddress.choose(listOf(lan("192.168.0.10")))?.hostAddress)
        val protocol = files.getValue("src/main/java/rs/agoga/tvfinder/platform/phoneinput/PhoneInputProtocol.kt")
        assertEquals("stranica bez spoljnih adresa", false, Regex("""https?:""").containsMatchIn(protocol))
    }
}
