package rs.agoga.tvfinder.platform

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.platform.phoneinput.Exchange
import rs.agoga.tvfinder.platform.phoneinput.LanAddress
import rs.agoga.tvfinder.platform.phoneinput.PhoneInputProtocol
import rs.agoga.tvfinder.platform.phoneinput.PhoneInputServer
import rs.agoga.tvfinder.platform.phoneinput.PhoneInputToken
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.Socket
import java.net.URLEncoder
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/** „Type on phone“ (Boby #229): token, granica tela, 404 za sve ostalo, životni ciklus servera sa lažnim satom. */
class PhoneInputServerTest {

    private val token = "0123456789abcdef0123456789abcdef"
    private val protocol = PhoneInputProtocol(token)

    private fun exchange(request: String, valid: Boolean = true): Pair<Exchange, String> {
        val out = ByteArrayOutputStream()
        val result = protocol.serve(ByteArrayInputStream(request.toByteArray(Charsets.UTF_8)), out) { valid }
        return result to out.toString("UTF-8")
    }

    private fun post(body: String, type: String = "application/x-www-form-urlencoded", path: String = "/t/$token"): String {
        val bytes = body.toByteArray(Charsets.UTF_8)
        return "POST $path HTTP/1.1\r\nHost: x\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\n\r\n$body"
    }

    private fun form(q: String) = "q=" + URLEncoder.encode(q, "UTF-8")

    // ---- protokol ----

    @Test fun getWithTokenServesSelfContainedPage() {
        val (ex, resp) = exchange("GET /t/$token HTTP/1.1\r\nHost: x\r\n\r\n")
        assertEquals(Exchange.Answered(200), ex)
        assertTrue(resp.startsWith("HTTP/1.1 200 OK\r\n"))
        assertTrue(resp.contains("Content-Security-Policy: default-src 'none'"))
        assertTrue(resp.contains("Cache-Control: no-store"))
        val page = PhoneInputProtocol.FORM_PAGE
        for (needle in listOf("lang=\"sr\"", "autofocus", "inputmode=\"text\"", "autocapitalize=\"off\"", "Search on TV", "Tap the mic on your keyboard to dictate", "maxlength=\"300\"")) {
            assertTrue(needle, page.contains(needle))
        }
        for (page2 in listOf(page, PhoneInputProtocol.SENT_PAGE, PhoneInputProtocol.TOO_LONG_PAGE, PhoneInputProtocol.NOT_FOUND_PAGE, PhoneInputProtocol.EMPTY_PAGE)) {
            for (bad in listOf("http:", "https:", "//", "<script", "<link", "src=", "@import", "url(")) {
                assertFalse("spoljni resurs ili skripta: $bad", page2.contains(bad))
            }
        }
    }

    @Test fun everythingElseIs404() {
        val cases = listOf(
            "GET / HTTP/1.1\r\n\r\n",
            "GET /t/ HTTP/1.1\r\n\r\n",
            "GET /t/${token}x HTTP/1.1\r\n\r\n",
            "GET /t/${token.uppercase()} HTTP/1.1\r\n\r\n",
            "GET /t/$token?x=1 HTTP/1.1\r\n\r\n",
            "GET /favicon.ico HTTP/1.1\r\n\r\n",
            "HEAD /t/$token HTTP/1.1\r\n\r\n",
            "PUT /t/$token HTTP/1.1\r\nContent-Length: 3\r\n\r\nq=a",
            "GET /t/$token\r\n\r\n",
            "garbage",
            "",
            post(form("dark"), path = "/t/abc"),
            "POST /t/$token HTTP/1.1\r\nTransfer-Encoding: chunked\r\n\r\n3\r\nq=a\r\n0\r\n\r\n",
            "POST /t/$token HTTP/1.1\r\n\r\n",
        )
        for (c in cases) assertEquals(c, Exchange.Answered(404), exchange(c).first)
    }

    @Test fun expiredTokenIs404EvenOnTheRightPath() {
        assertEquals(Exchange.Answered(404), exchange("GET /t/$token HTTP/1.1\r\n\r\n", valid = false).first)
        assertEquals(Exchange.Answered(404), exchange(post(form("dark")), valid = false).first)
    }

    @Test fun postDeliversQueryFromFormOrPlainText() {
        assertEquals(Exchange.Submitted("Dark"), exchange(post(form("Dark"))).first)
        assertEquals(Exchange.Submitted("nešto kao Dark, ali kraće"), exchange(post(form("  nešto kao Dark,\n ali kraće "))).first)
        assertEquals(Exchange.Submitted("Шогун"), exchange(post("Шогун", type = "text/plain; charset=utf-8")).first)
        assertEquals(Exchange.Submitted("Shogun"), exchange(post("q=Shogun\r\n", type = "text/plain")).first)
        val (_, resp) = exchange(post(form("Dark")))
        assertTrue(resp.startsWith("HTTP/1.1 200 OK"))
        assertTrue(resp.contains("Sent to TV"))
    }

    @Test fun bodyLimitIs300Characters() {
        val ok = "ж".repeat(PhoneInputProtocol.MAX_QUERY_CHARS)
        assertEquals("300 ćiriličnih znakova u form kodiranju prolazi", Exchange.Submitted(ok), exchange(post(form(ok))).first)
        assertEquals(Exchange.Submitted("a".repeat(300)), exchange(post("a".repeat(300), type = "text/plain")).first)
        assertEquals(Exchange.Answered(413), exchange(post(form("a".repeat(301)))).first)
        assertEquals(Exchange.Answered(413), exchange(post("a".repeat(301), type = "text/plain")).first)
        // Preveliko telo se ni ne čita: odgovor je 413 na osnovu Content-Length.
        val huge = "POST /t/$token HTTP/1.1\r\nContent-Length: ${PhoneInputProtocol.MAX_BODY_BYTES + 1}\r\n\r\n"
        assertEquals(Exchange.Answered(413), exchange(huge).first)
        assertEquals("prazan upit se ne šalje", Exchange.Answered(400), exchange(post("q=")).first)
        assertEquals(Exchange.Answered(400), exchange(post(form("   "))).first)
        assertEquals("pokvaren % kod", Exchange.Answered(404), exchange(post("q=%E")).first)
    }

    @Test fun headerSizeIsLimited() {
        val big = "GET /t/$token HTTP/1.1\r\nX: ${"a".repeat(PhoneInputProtocol.MAX_HEAD_BYTES)}\r\n\r\n"
        assertEquals(Exchange.Answered(404), exchange(big).first)
    }

    // ---- token i adresa ----

    @Test fun tokenIs128RandomBitsAsHex() {
        val tokens = List(50) { PhoneInputToken.new() }
        tokens.forEach { assertTrue(it, Regex("[0-9a-f]{32}").matches(it)) }
        assertEquals(50, tokens.toSet().size)
    }

    @Test fun lanAddressIsSiteLocalIpv4PreferringWlanAndEth() {
        fun c(name: String, ip: String) = LanAddress.Candidate(name, InetAddress.getByName(ip) as Inet4Address)
        assertEquals("192.168.1.23", LanAddress.choose(listOf(c("tun0", "10.8.0.2"), c("wlan0", "192.168.1.23")))?.hostAddress)
        assertEquals("10.0.0.7", LanAddress.choose(listOf(c("rmnet0", "172.16.0.9"), c("eth0", "10.0.0.7")))?.hostAddress)
        assertEquals("172.16.0.9", LanAddress.choose(listOf(c("rmnet0", "172.16.0.9")))?.hostAddress)
        assertNull("javna adresa nikad", LanAddress.choose(listOf(c("wlan0", "8.8.8.8"))))
        assertNull("loopback nikad", LanAddress.choose(listOf(c("lo", "127.0.0.1"))))
        assertNull(LanAddress.choose(emptyList()))
    }

    // ---- server (pravi soket na 127.0.0.1, lažni sat) ----

    private val loopback = InetAddress.getByName("127.0.0.1") as Inet4Address
    private val clock = AtomicLong(1_000_000L)
    private val queries = Collections.synchronizedList(mutableListOf<String>())
    private val ends = Collections.synchronizedList(mutableListOf<PhoneInputEnd>())
    private val logs = Collections.synchronizedList(mutableListOf<String>())
    private val closed = CountDownLatch(1)
    private var server: PhoneInputServer? = null

    private fun start(clockFn: () -> Long = clock::get, onQueryFn: (String) -> Unit = { queries += it }): PhoneInputServer = PhoneInputServer(
        loopback, token,
        onQuery = onQueryFn,
        onClosed = { ends += it; closed.countDown() },
        clock = clockFn,
        pollMs = 20,
        log = { logs += it },
        readSliceMs = 20,
    ).start().also { server = it }

    /** Čeka (najviše 5 s stvarnog vremena) da server prihvati vezu; bez slepog spavanja. */
    private fun awaitServing(s: PhoneInputServer) {
        val until = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (!s.servingConnection) {
            assertTrue("server nije prihvatio vezu", System.nanoTime() < until)
            Thread.onSpinWait()
        }
    }

    /** Spora veza: pošalje početak zahteva i ćuti (napadač ili prazna „preconnect“ veza). */
    private fun slowClient(port: Int, prefix: String = "P"): Socket = Socket(loopback, port).also {
        it.getOutputStream().write(prefix.toByteArray())
        it.getOutputStream().flush()
    }

    @After fun tearDown() {
        server?.close()
    }

    private fun http(port: Int, request: String): String = Socket(loopback, port).use { s ->
        s.soTimeout = 5_000
        s.getOutputStream().write(request.toByteArray(Charsets.UTF_8))
        s.getOutputStream().flush()
        s.getInputStream().readBytes().toString(Charsets.UTF_8)
    }

    @Test fun serverServesPageThenOneSubmitThenStops() {
        val s = start()
        assertEquals("http://127.0.0.1:${s.port}/t/$token", s.url)
        assertEquals(PhoneInputServer.LIFETIME_MS, s.remainingMs())
        assertTrue(http(s.port, "GET /t/$token HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 200"))
        assertTrue(http(s.port, "GET /t/nope HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 404"))
        assertTrue(http(s.port, post(form("x".repeat(301)))).startsWith("HTTP/1.1 413"))
        assertTrue("413 ne gasi server", s.isRunning)

        assertTrue(http(s.port, post(form("Friends"))).startsWith("HTTP/1.1 200"))
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf("Friends"), queries)
        assertEquals(listOf(PhoneInputEnd.SUBMITTED), ends)
        assertFalse(s.isRunning)
        assertEquals(0, s.remainingMs())
        s.join(2_000)
        try {
            http(s.port, "GET /t/$token HTTP/1.1\r\n\r\n").let { assertFalse("token je istekao", it.startsWith("HTTP/1.1 200")) }
        } catch (_: IOException) {
            // očekivano: niko više ne sluša
        }
        // Log: samo port i razlog; nikad token ni upit.
        assertTrue(logs.isNotEmpty())
        logs.forEach { assertFalse(it, it.contains(token) || it.contains("Friends")) }
    }

    @Test fun serverStopsAfter120sOnTheFakeClock() {
        val s = start()
        clock.addAndGet(PhoneInputServer.LIFETIME_MS - 1)
        assertEquals(1, s.remainingMs())
        // 5.2 §4: bez Thread.sleep; da server još radi i token važi dokazuje pravi odgovor 200.
        assertTrue("još nije isteklo", http(s.port, "GET /t/$token HTTP/1.1\r\n\r\n").startsWith("HTTP/1.1 200"))
        assertTrue(s.isRunning)
        clock.addAndGet(1)
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(PhoneInputEnd.TIMEOUT), ends)
        assertTrue(queries.isEmpty())
        assertEquals(0, s.remainingMs())
    }

    @Test fun closeStopsOnceAndFreesThePort() {
        val s = start()
        val port = s.port
        s.close()
        s.close()
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        s.join(2_000)
        assertEquals(listOf(PhoneInputEnd.CLOSED), ends)
        try {
            Socket(loopback, port).close()
            fail("port mora biti zatvoren")
        } catch (_: IOException) {
        }
    }

    @Test fun submitAfterCloseIsNotDelivered() {
        val s = start()
        s.close()
        try {
            http(s.port, post(form("Dark")))
        } catch (_: IOException) {
        }
        assertTrue(queries.isEmpty())
    }

    // ---- M3 (pregled 5.1, #250): rok za ceo zahtev, zatvaranje prihvaćene veze ----

    @Test fun m3_slowConnectionDoesNotStopAnotherFromSubmitting() {
        val s = start()
        slowClient(s.port).use {
            awaitServing(s)
            Socket(loopback, s.port).use { phone ->
                phone.soTimeout = 5_000
                phone.getOutputStream().write(post(form("Dark")).toByteArray(Charsets.UTF_8))
                phone.getOutputStream().flush()
                // Sat servera ide po 500 ms; spora veza mora da ispadne posle roka od 3 s, pre 120 s.
                var ticks = 0
                while (!closed.await(20, TimeUnit.MILLISECONDS) && ticks < 200) {
                    clock.addAndGet(500)
                    ticks++
                }
                assertEquals(listOf("Dark"), queries)
                assertEquals(listOf(PhoneInputEnd.SUBMITTED), ends)
                assertTrue(phone.getInputStream().readBytes().toString(Charsets.UTF_8).startsWith("HTTP/1.1 200"))
            }
        }
    }

    @Test fun m3_serverStopsAt120sEvenWhileAConnectionHangs() {
        val s = start()
        slowClient(s.port, "GET /t/$token HTTP/1.1\r\n").use { slow ->
            awaitServing(s)
            clock.addAndGet(PhoneInputServer.LIFETIME_MS)
            assertTrue("server mora da stane i dok veza visi", closed.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(PhoneInputEnd.TIMEOUT), ends)
            assertClosedByServer(slow)
        }
        s.join(2_000)
        assertFalse(s.isRunning)
    }

    @Test fun m3_closeAlsoClosesTheAcceptedConnection() {
        val s = start()
        slowClient(s.port).use { slow ->
            awaitServing(s)
            s.close()
            assertTrue(closed.await(5, TimeUnit.SECONDS))
            assertEquals(listOf(PhoneInputEnd.CLOSED), ends)
            assertClosedByServer(slow)
        }
    }

    /** Server je zatvorio vezu: čitanje daje kraj toka ili reset, ne istek od 5 s. */
    private fun assertClosedByServer(client: Socket) {
        client.soTimeout = 5_000
        try {
            assertEquals("server ne odgovara na nedovršen zahtev, samo zatvara", -1, client.getInputStream().read())
        } catch (e: java.net.SocketTimeoutException) {
            fail("server nije zatvorio prihvaćenu vezu")
        } catch (_: IOException) {
            // reset: zatvorena
        }
    }

    // ---- N4 ----

    @Test fun n4_invisibleFormatCharsAreStripped() {
        assertEquals("Dark", PhoneInputProtocol.clean("Da\u200Brk"))
        assertEquals("evil txt", PhoneInputProtocol.clean("\u202Eevil\u2066 txt\uFEFF"))
        assertEquals(Exchange.Submitted("Dark"), exchange(post(form("\u202ADa\u200Drk"))).first)
    }

    @Test fun n4_unexpectedRuntimeExceptionEndsTheServerWithOnClosed() {
        val boom = java.util.concurrent.atomic.AtomicBoolean(false)
        start(clockFn = { if (boom.get()) throw IllegalStateException("sat") else clock.get() })
        boom.set(true)
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(PhoneInputEnd.FAILED), ends)
    }

    @Test fun n4_onQueryThatThrowsStillReportsOnClosed() {
        val s = start(onQueryFn = { throw IllegalStateException("UI") })
        http(s.port, post(form("Dark")))
        assertTrue(closed.await(5, TimeUnit.SECONDS))
        assertEquals(listOf(PhoneInputEnd.SUBMITTED), ends)
    }
}
