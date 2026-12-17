package rs.agoga.tvfinder.platform.phoneinput

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.URLDecoder
import java.security.MessageDigest

/** Ishod jedne HTTP veze ka serveru „Type on phone“. */
sealed interface Exchange {
    /** Ispravan POST sa upitom: odgovor je poslat, upit ide u pretragu, token više ne važi. */
    data class Submitted(val query: String) : Exchange

    /** Sve ostalo: odgovoreno je statusom [status] (200 za stranicu, 404, 413…). */
    data class Answered(val status: Int) : Exchange
}

/**
 * Minimalni HTTP/1.1 za jedan zahtev po vezi (Boby #229), čist Kotlin nad tokovima, pod JVM testom.
 * - `GET /t/<token>` -> mala samostalna stranica (bez spoljnih resursa i skripti).
 * - `POST /t/<token>` sa upitom (form ili text/plain) -> [Exchange.Submitted]; tekst preko [MAX_QUERY_CHARS] -> 413.
 * - Sve ostalo (druga putanja, istekao token, druga metoda, pokvaren zahtev) -> 404.
 * Telo zahteva se nikad ne loguje; ova klasa ne loguje ništa.
 */
class PhoneInputProtocol(token: String) {
    private val path = "/t/$token"
    private val pathBytes = path.toByteArray(Charsets.US_ASCII)

    /** [tokenValid] se pita tek kad je putanja tačna: false posle prvog slanja, isteka ili zatvaranja. */
    fun serve(input: InputStream, output: OutputStream, tokenValid: () -> Boolean): Exchange {
        val head = readHead(input) ?: return answer(output, 404, NOT_FOUND_PAGE)
        val lines = head.split("\r\n")
        val parts = lines.first().split(' ')
        if (parts.size != 3 || !parts[2].startsWith("HTTP/1.")) return answer(output, 404, NOT_FOUND_PAGE)
        val (method, target) = parts
        if (!MessageDigest.isEqual(target.toByteArray(Charsets.UTF_8), pathBytes) || !tokenValid()) {
            return answer(output, 404, NOT_FOUND_PAGE)
        }
        val headers = lines.drop(1).mapNotNull { line ->
            val i = line.indexOf(':')
            if (i <= 0) null else line.substring(0, i).trim().lowercase() to line.substring(i + 1).trim()
        }.toMap()
        return when (method) {
            "GET" -> answer(output, 200, FORM_PAGE)
            "POST" -> post(input, output, headers)
            else -> answer(output, 404, NOT_FOUND_PAGE)
        }
    }

    private fun post(input: InputStream, output: OutputStream, headers: Map<String, String>): Exchange {
        if (headers.containsKey("transfer-encoding")) return answer(output, 404, NOT_FOUND_PAGE)
        val length = headers["content-length"]?.toLongOrNull() ?: return answer(output, 404, NOT_FOUND_PAGE)
        if (length < 0) return answer(output, 404, NOT_FOUND_PAGE)
        if (length > MAX_BODY_BYTES) return answer(output, 413, TOO_LONG_PAGE)
        val body = readExactly(input, length.toInt()) ?: return answer(output, 404, NOT_FOUND_PAGE)
        val text = decode(body, headers["content-type"].orEmpty()) ?: return answer(output, 404, NOT_FOUND_PAGE)
        val query = clean(text)
        if (query.length > MAX_QUERY_CHARS) return answer(output, 413, TOO_LONG_PAGE)
        if (query.isEmpty()) return answer(output, 400, EMPTY_PAGE)
        answer(output, 200, SENT_PAGE)
        return Exchange.Submitted(query)
    }

    private fun answer(output: OutputStream, status: Int, page: String): Exchange.Answered {
        val body = page.toByteArray(Charsets.UTF_8)
        val head = buildString {
            append("HTTP/1.1 ").append(status).append(' ').append(REASONS.getValue(status)).append("\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ").append(body.size).append("\r\n")
            append("Cache-Control: no-store\r\n")
            append("Referrer-Policy: no-referrer\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Content-Security-Policy: ").append(CSP).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        runCatching {
            output.write(head.toByteArray(Charsets.US_ASCII))
            output.write(body)
            output.flush()
        }
        return Exchange.Answered(status)
    }

    companion object {
        /** Isto kao Query.MAX_LENGTH: upit duži od ovoga se odbija (413), ne skraćuje. */
        const val MAX_QUERY_CHARS = 300

        /** 300 znakova u form kodiranju (npr. ćirilica %D0%B0) staje u ovo; veće telo se ni ne čita. */
        const val MAX_BODY_BYTES = 4_096
        const val MAX_HEAD_BYTES = 8_192

        private const val CSP = "default-src 'none'; style-src 'unsafe-inline'; form-action 'self'; base-uri 'none'; frame-ancestors 'none'"
        private val REASONS = mapOf(200 to "OK", 400 to "Bad Request", 404 to "Not Found", 413 to "Payload Too Large")

        /** Zaglavlje do praznog reda; null ako je predugo ili veza pukne. */
        internal fun readHead(input: InputStream): String? {
            val buf = ByteArrayOutputStream()
            var match = 0
            val end = byteArrayOf('\r'.code.toByte(), '\n'.code.toByte(), '\r'.code.toByte(), '\n'.code.toByte())
            while (buf.size() < MAX_HEAD_BYTES) {
                val b = input.read()
                if (b < 0) return null
                buf.write(b)
                match = if (b.toByte() == end[match]) match + 1 else if (b.toByte() == end[0]) 1 else 0
                if (match == 4) return buf.toString(Charsets.ISO_8859_1.name()).removeSuffix("\r\n\r\n")
            }
            return null
        }

        private fun readExactly(input: InputStream, n: Int): ByteArray? {
            val out = ByteArray(n)
            var off = 0
            while (off < n) {
                val r = input.read(out, off, n - off)
                if (r < 0) return null
                off += r
            }
            return out
        }

        /** Telo u tekst: form polje `q`, ili text/plain (i forma sa enctype text/plain, `q=...`). */
        internal fun decode(body: ByteArray, contentType: String): String? {
            val raw = String(body, Charsets.UTF_8)
            return if (contentType.lowercase().startsWith("application/x-www-form-urlencoded")) {
                val value = raw.split('&').firstOrNull { it.substringBefore('=') == "q" }?.substringAfter('=', "") ?: return ""
                try {
                    URLDecoder.decode(value, "UTF-8")
                } catch (_: IllegalArgumentException) {
                    null
                }
            } else {
                raw.removePrefix("q=")
            }
        }

        /**
         * Bez kontrolnih (Cc) i nevidljivih formatirajućih znakova (Cf: U+202E, U+200B…, N4 a); razmaci sabijeni u jedan.
         * Nevidljivi se brišu (ne postaju razmak), da „Da\u200Brk“ ostane „Dark“.
         */
        internal fun clean(text: String): String =
            text.filter { Character.getType(it) != Character.FORMAT.toInt() }
                .map { if (it.isISOControl()) ' ' else it }.joinToString("").replace(Regex("\\s+"), " ").trim()

        private const val STYLE =
            "body{margin:0;padding:24px;background:#0C0E11;color:#F3F1EC;font:20px/1.4 -apple-system,system-ui,sans-serif}" +
                "h1{font-size:26px;margin:0 0 16px}" +
                "input{width:100%;box-sizing:border-box;font-size:24px;padding:16px;border-radius:10px;" +
                "border:2px solid #E3C27A;background:#16191D;color:#F3F1EC}" +
                "button{margin-top:16px;width:100%;font-size:24px;font-weight:600;padding:16px;border:0;" +
                "border-radius:10px;background:#E3C27A;color:#0C0E11}" +
                "p{color:#B8BBBF;font-size:18px}"

        private fun page(body: String): String =
            "<!doctype html><html lang=\"sr\"><head><meta charset=\"utf-8\">" +
                "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">" +
                "<meta name=\"referrer\" content=\"no-referrer\">" +
                "<title>TV Finder</title><style>$STYLE</style></head><body>$body</body></html>"

        internal val FORM_PAGE = page(
            "<h1>TV Finder</h1>" +
                "<form method=\"post\" accept-charset=\"UTF-8\" autocomplete=\"off\">" +
                "<input name=\"q\" type=\"text\" inputmode=\"text\" enterkeyhint=\"search\" autocapitalize=\"off\" " +
                "autocorrect=\"off\" spellcheck=\"false\" maxlength=\"$MAX_QUERY_CHARS\" required autofocus " +
                "placeholder=\"What do you want to watch?\" aria-label=\"What do you want to watch?\">" +
                "<button type=\"submit\">Search on TV</button></form>" +
                "<p>Tap the mic on your keyboard to dictate.</p>",
        )
        internal val SENT_PAGE = page("<h1>Sent to TV</h1><p>Look at the TV. You can close this page.</p>")
        internal val EMPTY_PAGE = page("<h1>Nothing to send</h1><p>Go back and type what you want to watch.</p>")
        internal val TOO_LONG_PAGE = page("<h1>Too long</h1><p>Keep it under $MAX_QUERY_CHARS characters.</p>")
        internal val NOT_FOUND_PAGE = page("<h1>This code has expired</h1><p>Press Type on phone on the TV for a new one.</p>")
    }
}
