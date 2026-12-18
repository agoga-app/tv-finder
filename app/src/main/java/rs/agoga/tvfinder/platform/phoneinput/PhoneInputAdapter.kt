package rs.agoga.tvfinder.platform.phoneinput

import android.os.SystemClock
import android.util.Log
import rs.agoga.tvfinder.domain.port.PhoneInputEnd
import rs.agoga.tvfinder.domain.port.PhoneInputPort
import rs.agoga.tvfinder.domain.port.PhoneInputSession
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.security.SecureRandom
import rs.agoga.tvfinder.util.diag.DiagLog

/** LAN IPv4 adresa TV-a preko NetworkInterface (bez ACCESS_WIFI_STATE, Boby #229). */
object LanAddress {
    data class Candidate(val interfaceName: String, val address: Inet4Address)

    /** Samo privatne (site-local) IPv4 adrese; prednost imaju wlan i eth, pa prva ostala. Null ako nema nijedne. */
    fun choose(candidates: List<Candidate>): Inet4Address? {
        val lan = candidates.filter { it.address.isSiteLocalAddress && !it.address.isLoopbackAddress }
        return (lan.firstOrNull { it.interfaceName.startsWith("wlan") || it.interfaceName.startsWith("eth") } ?: lan.firstOrNull())
            ?.address
    }

    fun find(): Inet4Address? = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual && !it.isPointToPoint }
            .flatMap { ni -> ni.inetAddresses.toList().filterIsInstance<Inet4Address>().map { Candidate(ni.name, it) } }
    }.getOrNull()?.let(::choose)
}

/** Jednokratni token: 128 nasumičnih bita kao 32 heksa znaka (Boby #229). */
object PhoneInputToken {
    fun new(random: SecureRandom = SecureRandom()): String =
        ByteArray(16).also(random::nextBytes).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
}

/** Android strana porta: LAN adresa, nasumičan port, monotoni sat. Loguje samo port i razlog zaustavljanja. */
class PhoneInputAdapter : PhoneInputPort {
    private val random = SecureRandom()

    /** Poslednja otvorena sesija (N4 c): [closeOpen] je zatvara kad aplikacija ode u pozadinu. */
    @Volatile private var open: PhoneInputSession? = null

    override fun closeOpen() {
        open?.close()
        open = null
    }

    override fun open(onQuery: (String) -> Unit, onClosed: (PhoneInputEnd) -> Unit): PhoneInputSession? {
        val address = LanAddress.find() ?: run {
            Log.w(TAG, "nema LAN IPv4 adrese")
            return null
        }
        val token = PhoneInputToken.new(random)
        // Nasumičan port iz dinamičkog opsega; ako je zauzet, još par pokušaja, pa port koji da sistem.
        val ports = List(PORT_ATTEMPTS) { DYNAMIC_PORT_MIN + random.nextInt(DYNAMIC_PORT_COUNT) } + 0
        for (port in ports) {
            try {
                return PhoneInputServer(
                    address, token, onQuery, onClosed,
                    clock = SystemClock::elapsedRealtime,
                    port = port,
                    // Port i razlog zaustavljanja samo iza dijagnostičke zastavice (priča 5.7).
                    log = { line -> DiagLog.log(DiagLog.Topic.PHONE) { line } },
                ).start().also { open = it }
            } catch (_: IOException) {
                // port zauzet: sledeći
            }
        }
        Log.w(TAG, "server nije mogao da se veže")
        return null
    }

    private companion object {
        const val TAG = "PhoneInput"
        const val PORT_ATTEMPTS = 4
        const val DYNAMIC_PORT_MIN = 49_152
        const val DYNAMIC_PORT_COUNT = 16_384
    }
}
