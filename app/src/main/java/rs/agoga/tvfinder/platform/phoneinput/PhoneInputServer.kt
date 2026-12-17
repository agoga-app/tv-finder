package rs.agoga.tvfinder.platform.phoneinput

import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.domain.port.PhoneInputSession
import java.io.IOException
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Jednokratni HTTP server za „Type on phone“ (Boby #229): java.net.ServerSocket, bez biblioteke.
 * Vezan samo na LAN adresu [bindAddress]; jedna pozadinska nit; veze jedna po jedna.
 * Staje (tačno jednom, [onClosed] sa razlogom): posle prvog ispravnog upita, kad istekne [lifetimeMs]
 * po satu [clock], na [close], ili kad soket pukne. Posle toga token ne važi, pa i zahtev u letu dobija 404.
 * [log] dobija samo događaje životnog ciklusa (port, razlog), nikad telo zahteva ni token.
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
) : PhoneInputSession {

    private val protocol = PhoneInputProtocol(token)
    private val socket = ServerSocket()
    private val expiresAt: Long
    private val ended = AtomicBoolean(false)
    private val thread = Thread(::run, "tvf-phone-input").apply { isDaemon = true }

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

    /** Za testove: čeka da pozadinska nit izađe. */
    fun join(timeoutMs: Long) = thread.join(timeoutMs)

    private fun tokenValid(): Boolean = !ended.get() && clock() < expiresAt

    private fun end(reason: PhoneInputEnd, beforeClosed: () -> Unit = {}): Boolean {
        if (!ended.compareAndSet(false, true)) return false
        runCatching { socket.close() }
        log("server zaustavljen: $reason")
        beforeClosed()
        onClosed(reason)
        return true
    }

    private fun run() {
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
            val exchange = try {
                client.use { c ->
                    c.soTimeout = CLIENT_TIMEOUT_MS
                    protocol.serve(c.getInputStream(), c.getOutputStream(), ::tokenValid)
                }
            } catch (_: IOException) {
                null
            }
            if (exchange is Exchange.Submitted) end(PhoneInputEnd.SUBMITTED) { onQuery(exchange.query) }
        }
    }

    companion object {
        /** Najduže trajanje servera (Boby #229): 2 minuta. */
        const val LIFETIME_MS = 120_000L
        const val POLL_MS = 250
        const val CLIENT_TIMEOUT_MS = 5_000
        private const val BACKLOG = 4
    }
}
