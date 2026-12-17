package rs.agoga.tvfinder.util.qr

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.security.MessageDigest

/**
 * QR enkoder (0.8-pilot, Nayuki port): poređenje sa nezavisnom bibliotekom (segno 1.6.6, Python, byte režim, ECC M,
 * bez boost-a; fixture-i ispod su njen izlaz) i povratno čitanje malim dekoderom koji ne koristi kod enkodera:
 * format bitovi (BCH), maska, cik-cak čitanje, Reed-Solomon sindromi, bajt režim.
 */
class QrCodeTest {

    private val url = "http://192.168.1.23:51234/t/0123456789abcdef0123456789abcdef"

    private fun rows(qr: QrCode): List<String> =
        (0 until qr.size).map { y -> (0 until qr.size).joinToString("") { x -> if (qr[x, y]) "1" else "0" } }

    private fun sha(qr: QrCode): String =
        MessageDigest.getInstance("SHA-256").digest(rows(qr).joinToString("\n").toByteArray()).joinToString("") { "%02x".format(it) }

    /*
     * Referenca: segno 1.6.6 (byte, M, bez boost-a). segno posle terminatora dodaje jedan višak 0x00 kad ima mesta
     * (zxing-cpp čita i njegov i naš QR), pa se porede samo pune kapacitete, gde dopune nema: tu moraju biti isti bit po bit.
     */
    @Test fun fullV1_matchesSegnoModuleForModule() {
        // segno ovde bira masku 3, a pravilo kaznenih bodova po Nayuki-ju masku 2: biblioteke se razlikuju u pravilu N3,
        // a svaka maska je ispravan QR. Zato se poredi matrica sa istom (zadatom) maskom.
        val qr = QrCode.encodeText("HELLO WORLD123", mask = 3) // 14 bajtova = puna v1 M
        assertEquals(1, qr.version)
        assertEquals(21, qr.size)
        assertEquals(2, QrCode.encodeText("HELLO WORLD123").mask)
        val segno = listOf(
            "111111101100101111111", "100000101101101000001", "101110100100001011101", "101110101100001011101",
            "101110100011001011101", "100000100110001000001", "111111101010101111111", "000000001110100000000",
            "101101110010001001011", "110000011011011101100", "010101100101010100011", "110000011000100101010",
            "010000110010110000101", "000000001100101100101", "111111101000011110000", "100000101001110101101",
            "101110100111001001010", "101110101111101001110", "101110101000100100100", "100000100001011110001",
            "111111101101010100000",
        )
        assertEquals(segno, rows(qr))
        val byMask = listOf(
            "9297387c89263028", "1be2e3ba18685e88", "6f0e044b78950399", "2349df66edd0a8cb",
            "21957c13c0f908d3", "4fa2b997afa05a06", "fbb00a9cc81b230b", "4b031b6204932a15",
        )
        for (mask in 0..7) assertEquals("maska $mask", byMask[mask], sha(QrCode.encodeText("HELLO WORLD123", mask = mask)).take(16))
    }

    @Test fun fullV4LanUrlAndV9_matchSegnoForEveryMaskAndAutoMask() {
        val lan = "http://192.168.100.23:51234/t/0123456789abcdef0123456789abcdef" // 62 bajta = puna v4 M (2 bloka)
        val v4 = listOf(
            "89d3808e387bca48", "83415285831cd5f8", "b14aae54da981847", "7efc5f90e11e8c28",
            "35dbd0a938917fc6", "b013648c97753c31", "53864c015f123243", "1b50914600a92508",
        )
        for (mask in 0..7) {
            val qr = QrCode.encodeText(lan, mask = mask)
            assertEquals(4, qr.version)
            assertEquals(33, qr.size)
            assertEquals("v4 maska $mask", v4[mask], sha(qr).take(16))
        }
        val auto4 = QrCode.encodeText(lan)
        assertEquals("segno bira masku 2", 2, auto4.mask)
        assertEquals("b14aae54da9818471bd7f9977b48192c87adffe4470285fc3178f165a1535857", sha(auto4))

        // 180 bajtova = puna v9 M: 5 blokova dve dužine, informacija o verziji (v7+).
        val v9 = listOf(
            "21e02ceea8d235cf", "474787f2d6d200d6", "c02f5b023db7d099", "1b10291ba4ee3ae7",
            "1231b79f617c76ea", "bb951e084fa9fee1", "c60da0aaa57e606b", "4ba1334db7fe7512",
        )
        val long = "x".repeat(180)
        for (mask in 0..7) assertEquals("v9 maska $mask", v9[mask], sha(QrCode.encodeText(long, mask = mask)).take(16))
        val auto9 = QrCode.encodeText(long)
        assertEquals(9, auto9.version)
        assertEquals("segno bira masku 0", 0, auto9.mask)
    }

    @Test fun lanUrlWithRealTokenFitsVersion5AtMost() {
        // Najduža adresa: 15 znakova IP-a, 5 znakova porta, 32 heksa tokena = 63 bajta -> v5 (37x37).
        val longest = "http://192.168.100.200:65535/t/" + "f".repeat(32)
        assertEquals(63, longest.length)
        assertEquals(5, QrCode.encodeText(longest).version)
        assertEquals(4, QrCode.encodeText(url).version)
    }

    @Test fun dataCapacityMatchesStandardTableForVersions1To10() {
        val table = mapOf(
            QrCode.Ecc.LOW to listOf(19, 34, 55, 80, 108, 136, 156, 194, 232, 274),
            QrCode.Ecc.MEDIUM to listOf(16, 28, 44, 64, 86, 108, 124, 154, 182, 216),
            QrCode.Ecc.QUARTILE to listOf(13, 22, 34, 48, 62, 76, 88, 110, 132, 154),
            QrCode.Ecc.HIGH to listOf(9, 16, 26, 36, 46, 60, 66, 86, 100, 122),
        )
        for ((ecc, caps) in table) {
            caps.forEachIndexed { i, cap -> assertEquals("v${i + 1} $ecc", cap, QrCode.numDataCodewords(i + 1, ecc)) }
        }
    }

    @Test fun smallestVersionIsChosenAndTooLongIsRejected() {
        // Bajt režim, M: v4 prima 62 bajta, v5 84, v10 213 (16-bitni brojač).
        assertEquals(4, QrCode.encodeBytes(ByteArray(62) { 'a'.code.toByte() }).version)
        assertEquals(5, QrCode.encodeBytes(ByteArray(63) { 'a'.code.toByte() }).version)
        assertEquals(10, QrCode.encodeBytes(ByteArray(213) { 'a'.code.toByte() }).version)
        try {
            QrCode.encodeBytes(ByteArray(214))
            fail("214 bajtova ne staje u verziju 10")
        } catch (_: QrCode.DataTooLongException) {
        }
    }

    @Test fun roundTripThroughIndependentDecoder() {
        val payloads = listOf(
            "HELLO",
            url,
            "http://10.0.0.5:65535/t/" + "f".repeat(32),
            "Šogun ili nešto kao Dark, ali kraće",
            "x".repeat(150), // v8, više blokova različite dužine
            "y".repeat(200), // v10, 16-bitni brojač
        )
        for (p in payloads) {
            for (mask in listOf(-1, 3, 6)) {
                val qr = QrCode.encodeText(p, mask = mask)
                assertArrayEquals("$p maska $mask", p.toByteArray(Charsets.UTF_8), MiniDecoder.decode(qr))
            }
        }
    }

    @Test fun functionPatternsAreInPlace() {
        val qr = QrCode.encodeText(url)
        // Tri tragača 7x7: ivica tamna, prsten svetao, jezgro 3x3 tamno; separator svetao.
        for ((ox, oy) in listOf(0 to 0, qr.size - 7 to 0, 0 to qr.size - 7)) {
            for (d in 0..6) {
                assertTrue(qr[ox + d, oy] && qr[ox + d, oy + 6] && qr[ox, oy + d] && qr[ox + 6, oy + d])
            }
            for (d in 1..5) assertTrue(!qr[ox + d, oy + 1] && !qr[ox + 1, oy + d])
            for (dy in 2..4) for (dx in 2..4) assertTrue(qr[ox + dx, oy + dy])
        }
        for (i in 8 until qr.size - 8) {
            assertEquals("tajming red", i % 2 == 0, qr[i, 6])
            assertEquals("tajming kolona", i % 2 == 0, qr[6, i])
        }
        assertTrue("tamni modul", qr[8, qr.size - 8])
        // Tiha zona: van matrice je svetlo.
        assertTrue(!qr[-1, 0] && !qr[0, -1] && !qr[qr.size, 0] && !qr[0, qr.size])
    }
}

/** Mali dekoder za test: ne deli kod sa enkoderom; tabele su prepisane iz standarda (ISO/IEC 18004). */
private object MiniDecoder {
    private val ALIGN = mapOf(
        1 to intArrayOf(), 2 to intArrayOf(6, 18), 3 to intArrayOf(6, 22), 4 to intArrayOf(6, 26), 5 to intArrayOf(6, 30),
        6 to intArrayOf(6, 34), 7 to intArrayOf(6, 22, 38), 8 to intArrayOf(6, 24, 42), 9 to intArrayOf(6, 26, 46),
        10 to intArrayOf(6, 28, 50),
    )

    /** Nivo M: (broj blokova, ECC reči po bloku) po verziji. */
    private val BLOCKS_M = mapOf(
        1 to (1 to 10), 2 to (1 to 16), 3 to (1 to 26), 4 to (2 to 18), 5 to (2 to 24),
        6 to (4 to 16), 7 to (4 to 18), 8 to (4 to 22), 9 to (5 to 22), 10 to (5 to 26),
    )

    fun decode(qr: QrCode): ByteArray {
        val n = qr.size
        val version = (n - 17) / 4
        // Format: prva kopija oko gornjeg levog tragača.
        val coords = (0..5).map { 8 to it } + listOf(8 to 7, 8 to 8, 7 to 8) + (9..14).map { 14 - it to 8 }
        var bits = 0
        coords.forEachIndexed { i, (x, y) -> if (qr[x, y]) bits = bits or (1 shl i) }
        // Druga kopija mora da se slaže.
        var bits2 = 0
        for (i in 0 until 8) if (qr[n - 1 - i, 8]) bits2 = bits2 or (1 shl i)
        for (i in 8 until 15) if (qr[8, n - 15 + i]) bits2 = bits2 or (1 shl i)
        check(bits == bits2) { "dve kopije formata se razlikuju" }
        val raw = bits xor 0x5412
        val data = raw ushr 10
        check(bchRemainder(data) == raw and 0x3FF) { "BCH formata ne valja" }
        check(data ushr 3 == 0) { "nivo nije M" }
        val mask = data and 7

        val function = Array(n) { BooleanArray(n) }
        fun mark(x0: Int, y0: Int, w: Int, h: Int) {
            for (y in y0 until y0 + h) for (x in x0 until x0 + w) if (x in 0 until n && y in 0 until n) function[y][x] = true
        }
        mark(0, 0, 9, 9)
        mark(n - 8, 0, 8, 9)
        mark(0, n - 8, 9, 8)
        mark(6, 0, 1, n)
        mark(0, 6, n, 1)
        val al = ALIGN.getValue(version)
        for (cy in al) for (cx in al) {
            if (cx == 6 && cy == 6 || cx == 6 && cy == al.last() || cx == al.last() && cy == 6) continue
            mark(cx - 2, cy - 2, 5, 5)
        }
        if (version >= 7) {
            mark(n - 11, 0, 3, 6)
            mark(0, n - 11, 6, 3)
        }

        val stream = ArrayList<Boolean>()
        var right = n - 1
        var upward = true
        while (right > 0) {
            if (right == 6) right--
            for (i in 0 until n) {
                val y = if (upward) n - 1 - i else i
                for (x in listOf(right, right - 1)) {
                    if (!function[y][x]) stream += qr[x, y] xor maskBit(mask, x, y)
                }
            }
            upward = !upward
            right -= 2
        }
        val codewords = IntArray(stream.size / 8) { i -> (0 until 8).fold(0) { acc, b -> acc shl 1 or if (stream[i * 8 + b]) 1 else 0 } }

        val (numBlocks, eccLen) = BLOCKS_M.getValue(version)
        val total = codewords.size
        val shortLen = total / numBlocks
        val longCount = total % numBlocks
        val lens = IntArray(numBlocks) { if (it < numBlocks - longCount) shortLen else shortLen + 1 }
        val blocks = Array(numBlocks) { IntArray(lens[it]) }
        var k = 0
        val dataLens = lens.map { it - eccLen }
        for (i in 0 until dataLens.max()) for (b in 0 until numBlocks) if (i < dataLens[b]) blocks[b][i] = codewords[k++]
        for (i in 0 until eccLen) for (b in 0 until numBlocks) blocks[b][dataLens[b] + i] = codewords[k++]
        check(k == total)
        for (b in blocks) check(syndromesZero(b, eccLen)) { "Reed-Solomon sindrom nije nula" }

        val dataBits = ArrayList<Boolean>()
        blocks.forEachIndexed { bi, b -> for (i in 0 until dataLens[bi]) for (s in 7 downTo 0) dataBits += (b[i] ushr s) and 1 == 1 }
        var pos = 0
        fun read(len: Int): Int = (0 until len).fold(0) { acc, _ -> acc shl 1 or if (dataBits[pos++]) 1 else 0 }
        check(read(4) == 0b0100) { "nije bajt režim" }
        val count = read(if (version <= 9) 8 else 16)
        return ByteArray(count) { read(8).toByte() }
    }

    private fun maskBit(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (y + x) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (y + x) % 3 == 0
        4 -> (y / 2 + x / 3) % 2 == 0
        5 -> (y * x) % 2 + (y * x) % 3 == 0
        6 -> ((y * x) % 2 + (y * x) % 3) % 2 == 0
        else -> ((y + x) % 2 + (y * x) % 3) % 2 == 0
    }

    private fun bchRemainder(data: Int): Int {
        var v = data shl 10
        for (i in 14 downTo 10) if ((v ushr i) and 1 == 1) v = v xor (0x537 shl (i - 10))
        return v
    }

    private val EXP = IntArray(512)
    private val LOG = IntArray(256)

    init {
        var x = 1
        for (i in 0 until 255) {
            EXP[i] = x
            LOG[x] = i
            x = x shl 1
            if (x and 0x100 != 0) x = x xor 0x11D
        }
        for (i in 255 until 512) EXP[i] = EXP[i - 255]
    }

    /** Kodna reč je deljiva generatorom ⇔ vrednost u α^0..α^(ecc-1) je nula. */
    private fun syndromesZero(block: IntArray, ecc: Int): Boolean = (0 until ecc).all { j ->
        var s = 0
        for (c in block) s = (if (s == 0) 0 else EXP[LOG[s] + j]) xor c
        s == 0
    }
}
