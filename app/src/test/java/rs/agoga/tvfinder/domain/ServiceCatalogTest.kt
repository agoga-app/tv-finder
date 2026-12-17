package rs.agoga.tvfinder.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import rs.agoga.tvfinder.di.AppContainer
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import java.io.File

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
        // www.netflix.com i play.max.com (#200 item 6) su samo adrese u VIEW nameri za aplikaciju usluge; aplikacija ih ne zove.
        assertEquals(hosts + "www.netflix.com" + "play.max.com", found)
    }
}
