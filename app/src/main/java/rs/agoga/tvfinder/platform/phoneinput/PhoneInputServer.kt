package rs.agoga.tvfinder.platform.phoneinput

import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.domain.port.PhoneInputSession
import java.io.IOException
import java.io.InputStream
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Jednokratni HTTP server za „Type on phone“ (Boby #229): java.net.ServerSocket, bez biblioteke.
 * Vezan samo na LAN adresu [bindAddress]; jedna pozadinska nit; veze jedna po jedna.
 * Staje (tačno jednom, [onClosed] sa razlogom): posle prvog ispravnog upita, kad istekne [lifetimeMs]
 * po satu [clock], na [close], ili kad soket pukne. Posle toga token ne važi, pa i zahtev u letu dobija 404.
 * [log] dobija samo događaje životnog ciklusa (port, razlog), nikad telo zahteva ni token.
 *
 * M3 (pregled 5.1, Boby #250): jedan zahtev (zaglavlje + telo) ima rok [requestDeadlineMs] po satu [clock], ne po
 * čitanju; svako čitanje čeka najviše [readSliceMs] pa se rok i kraj servera ponovo proveravaju. Prihvaćeni soket se
 * pamti i [end] ga zatvara, pa spora ili prazna veza ne drži server ni nit posle zatvaranja ni posle 120 s.
 */
class PhoneInputServer(
    private val bindAddress: Inet4Address,
    token: String,
    private val onQuery: (String) -> Unit,
    private val onClosed: (PhoneInputEnd) -> Unit,
    private val clock: () -> Long,
    lifetimeMs: Long = LIFETIME_MS,
    port: Int = 0,
    private val pollMs: Int = POLL_MS,
    private val log: (String) -> Unit = {},
    private val requestDeadlineMs: Long = REQUEST_DEADLINE_MS,
    private val readSliceMs: Int = READ_SLICE_MS,
) : PhoneInputSession {

    private val protocol = PhoneInputProtocol(token)
    private val socket = ServerSocket()
    private val expiresAt: Long
    private val ended = AtomicBoolean(false)
    private val thread = Thread(::run, "tvf-phone-input").apply { isDaemon = true }

    /** Veza koja se trenutno služi; [end] je zatvara (M3). */
    @Volatile private var current: Socket? = null

    init {
        try {
            socket.reuseAddress = false
            socket.bind(InetSocketAddress(bindAddress, port), BACKLOG)
            socket.soTimeout = pollMs
        } catch (e: IOException) {
            runCatching { socket.close() }
            throw e
        }
        expiresAt = clock() + lifetimeMs
    }

    val port: Int get() = socket.localPort

    override val url: String = "http://${bindAddress.hostAddress}:${socket.localPort}/t/$token"

    val isRunning: Boolean get() = !ended.get()

    fun start(): PhoneInputServer {
        thread.start()
        log("server pokrenut na portu ${socket.localPort}")
        return this
    }

    override fun remainingMs(): Long = if (ended.get()) 0 else (expiresAt - clock()).coerceAtLeast(0)

    override fun close() {
        end(PhoneInputEnd.CLOSED)
    }

    /** Za testove: da li server upravo služi prihvaćenu vezu. */
    internal val servingConnection: Boolean get() = current != null

    /** Za testove: čeka da pozadinska nit izađe. */
    fun join(timeoutMs: Long) = thread.join(timeoutMs)

    private fun tokenValid(): Boolean = !ended.get() && clock() < expiresAt

    private fun end(reason: PhoneInputEnd, beforeClosed: () -> Unit = {}): Boolean {
        if (!ended.compareAndSet(false, true)) return false
        runCatching { socket.close() }
        runCatching { current?.close() }
        log("server zaustavljen: $reason")
        try {
            beforeClosed()
        } finally {
            onClosed(reason)
        }
        return true
    }

    private fun run() {
        try {
            loop()
        } catch (_: Exception) {
            // N4 (b): ni neočekivan izuzetak ne gasi nit bez onClosed.
            end(PhoneInputEnd.FAILED)
        }
    }

    private fun loop() {
        while (!ended.get()) {
            if (clock() >= expiresAt) {
                end(PhoneInputEnd.TIMEOUT)
                break
            }
            val client = try {
                socket.accept()
            } catch (_: SocketTimeoutException) {
                continue
            } catch (_: IOException) {
                end(PhoneInputEnd.FAILED)
                break
            }
            current = client
            if (ended.get()) runCatching { client.close() }
            val exchange = try {
                client.use { c ->
                    val deadline = clock() + requestDeadlineMs
                    protocol.serve(DeadlineInput(c, deadline), c.getOutputStream(), ::tokenValid)
                }
            } catch (_: IOException) {
                null
            } finally {
                current = null
            }
            if (exchange is Exchange.Submitted) end(PhoneInputEnd.SUBMITTED) { onQuery(exchange.query) }
        }
    }

    /**
     * Ulaz jedne veze sa rokom za ceo zahtev po [clock] (M3). Svako čitanje čeka najviše [readSliceMs]; posle
     * svakog isteka se proverava rok zahteva i da li server još radi (token važi). Istek roka = SocketTimeoutException.
     */
    private inner class DeadlineInput(private val client: Socket, private val deadline: Long) : InputStream() {
        private val input = client.getInputStream()

        override fun read(): Int {
            val one = ByteArray(1)
            val n = read(one, 0, 1)
            return if (n < 0) -1 else one[0].toInt() and 0xFF
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            while (true) {
                val left = deadline - clock()
                if (left <= 0 || !tokenValid()) throw SocketTimeoutException("rok zahteva")
                client.soTimeout = left.coerceAtMost(readSliceMs.toLong()).toInt().coerceAtLeast(1)
                try {
                    return input.read(b, off, len)
                } catch (_: SocketTimeoutException) {
                    // samo isečak; petlja ponovo proverava rok i kraj servera
                }
            }
        }
    }

    companion object {
        /** Najduže trajanje servera (Boby #229): 2 minuta. */
        const val LIFETIME_MS = 120_000L
        const val POLL_MS = 250
        /** Rok za ceo zahtev jedne veze (zaglavlje i telo), po satu servera (M3). */
        const val REQUEST_DEADLINE_MS = 3_000L

        /** Najduže jedno čitanje sa soketa pre ponovne provere roka i kraja servera (M3). */
        const val READ_SLICE_MS = 250
        private const val BACKLOG = 4
    }
}
