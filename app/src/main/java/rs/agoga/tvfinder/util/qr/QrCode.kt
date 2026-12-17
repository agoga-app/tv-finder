/*
 * QR Code generator library (Kotlin port, trimmed)
 *
 * Ported from Project Nayuki's "QR Code generator library" (Java version).
 * Copyright (c) Project Nayuki. (MIT License)
  * Source: www.nayuki.io/page/qr-code-generator-library
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy of
 * this software and associated documentation files (the "Software"), to deal in
 * the Software without restriction, including without limitation the rights to
 * use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of
 * the Software, and to permit persons to whom the Software is furnished to do so,
 * subject to the following conditions:
 * - The above copyright notice and this permission notice shall be included in
 *   all copies or substantial portions of the Software.
 * - The Software is provided "as is", without warranty of any kind, express or
 *   implied, including but not limited to the warranties of merchantability,
 *   fitness for a particular purpose and noninfringement. In no event shall the
 *   authors or copyright holders be liable for any claim, damages or other
 *   liability, whether in an action of contract, tort or otherwise, arising from,
 *   out of or in connection with the Software or the use or other dealings in the
 *   Software.
 *
 * Changes for TV Finder (0.8-pilot): Kotlin, byte mode only (one segment), versions 1..10 only,
 * no ECC boost by default; drawing, Reed-Solomon, masking and penalty rules follow the original.
 */
package rs.agoga.tvfinder.util.qr

/**
 * Nepromenljiva QR matrica. [size] = 4 * [version] + 17; [get] vraća true za tamni modul.
 * Pravi se sa [encodeText] ili [encodeBytes]; tihu zonu (4 modula) dodaje onaj ko crta.
 */
class QrCode private constructor(
    val version: Int,
    val ecc: Ecc,
    dataCodewords: ByteArray,
    forcedMask: Int,
) {
    /** Nivo ispravljanja grešaka; [formatBits] su dva bita iz standarda. */
    enum class Ecc(val formatBits: Int) { LOW(1), MEDIUM(0), QUARTILE(3), HIGH(2) }

    class DataTooLongException(message: String) : IllegalArgumentException(message)

    val size: Int = version * 4 + 17
    val mask: Int
    private val modules = Array(size) { BooleanArray(size) }
    private val isFunction = Array(size) { BooleanArray(size) }

    init {
        require(version in MIN_VERSION..MAX_VERSION) { "verzija $version" }
        require(forcedMask in -1..7) { "maska $forcedMask" }
        drawFunctionPatterns()
        drawCodewords(addEccAndInterleave(dataCodewords))
        var msk = forcedMask
        if (msk == -1) {
            var minPenalty = Int.MAX_VALUE
            for (i in 0 until 8) {
                applyMask(i)
                drawFormatBits(i)
                val penalty = penaltyScore()
                if (penalty < minPenalty) {
                    msk = i
                    minPenalty = penalty
                }
                applyMask(i) // XOR još jednom vraća stanje
            }
        }
        mask = msk
        applyMask(msk)
        drawFormatBits(msk)
    }

    /** Tamni modul na (x, y); van matrice je svetlo (tiha zona). */
    operator fun get(x: Int, y: Int): Boolean = x in 0 until size && y in 0 until size && modules[y][x]

    // ---- crtanje funkcijskih šablona ----

    private fun drawFunctionPatterns() {
        for (i in 0 until size) {
            setFunctionModule(6, i, i % 2 == 0)
            setFunctionModule(i, 6, i % 2 == 0)
        }
        drawFinderPattern(3, 3)
        drawFinderPattern(size - 4, 3)
        drawFinderPattern(3, size - 4)
        val pos = alignmentPatternPositions()
        val n = pos.size
        for (i in 0 until n) {
            for (j in 0 until n) {
                if (!(i == 0 && j == 0 || i == 0 && j == n - 1 || i == n - 1 && j == 0)) drawAlignmentPattern(pos[i], pos[j])
            }
        }
        drawFormatBits(0)
        drawVersion()
    }

    private fun drawFormatBits(msk: Int) {
        val data = ecc.formatBits shl 3 or msk
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        val bits = (data shl 10 or rem) xor 0x5412
        for (i in 0..5) setFunctionModule(8, i, bit(bits, i))
        setFunctionModule(8, 7, bit(bits, 6))
        setFunctionModule(8, 8, bit(bits, 7))
        setFunctionModule(7, 8, bit(bits, 8))
        for (i in 9 until 15) setFunctionModule(14 - i, 8, bit(bits, i))
        for (i in 0 until 8) setFunctionModule(size - 1 - i, 8, bit(bits, i))
        for (i in 8 until 15) setFunctionModule(8, size - 15 + i, bit(bits, i))
        setFunctionModule(8, size - 8, true) // uvek tamni modul
    }

    private fun drawVersion() {
        if (version < 7) return
        var rem = version
        repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
        val bits = version shl 12 or rem
        for (i in 0 until 18) {
            val b = bit(bits, i)
            val a = size - 11 + i % 3
            val c = i / 3
            setFunctionModule(a, c, b)
            setFunctionModule(c, a, b)
        }
    }

    private fun drawFinderPattern(x: Int, y: Int) {
        for (dy in -4..4) {
            for (dx in -4..4) {
                val dist = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                val xx = x + dx
                val yy = y + dy
                if (xx in 0 until size && yy in 0 until size) setFunctionModule(xx, yy, dist != 2 && dist != 4)
            }
        }
    }

    private fun drawAlignmentPattern(x: Int, y: Int) {
        for (dy in -2..2) {
            for (dx in -2..2) setFunctionModule(x + dx, y + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
        }
    }

    private fun setFunctionModule(x: Int, y: Int, dark: Boolean) {
        modules[y][x] = dark
        isFunction[y][x] = true
    }

    // ---- kodne reči ----

    private fun addEccAndInterleave(data: ByteArray): ByteArray {
        require(data.size == numDataCodewords(version, ecc))
        val numBlocks = NUM_ERROR_CORRECTION_BLOCKS[ecc.ordinal][version]
        val blockEccLen = ECC_CODEWORDS_PER_BLOCK[ecc.ordinal][version]
        val rawCodewords = numRawDataModules(version) / 8
        val numShortBlocks = numBlocks - rawCodewords % numBlocks
        val shortBlockLen = rawCodewords / numBlocks
        val divisor = reedSolomonDivisor(blockEccLen)
        var k = 0
        val blocks = Array(numBlocks) { i ->
            val dat = data.copyOfRange(k, k + shortBlockLen - blockEccLen + if (i < numShortBlocks) 0 else 1)
            k += dat.size
            val block = dat.copyOf(shortBlockLen + 1)
            val ecc = reedSolomonRemainder(dat, divisor)
            ecc.copyInto(block, block.size - blockEccLen)
            block
        }
        val result = ByteArray(rawCodewords)
        k = 0
        for (i in blocks[0].indices) {
            for (j in blocks.indices) {
                // Preskače bajt-dopunu u kratkim blokovima.
                if (i != shortBlockLen - blockEccLen || j >= numShortBlocks) {
                    result[k] = blocks[j][i]
                    k++
                }
            }
        }
        return result
    }

    private fun drawCodewords(data: ByteArray) {
        var i = 0
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) {
                for (j in 0..1) {
                    val x = right - j
                    val upward = (right + 1) and 2 == 0
                    val y = if (upward) size - 1 - vert else vert
                    if (!isFunction[y][x] && i < data.size * 8) {
                        modules[y][x] = bit(data[i ushr 3].toInt(), 7 - (i and 7))
                        i++
                    }
                }
            }
            right -= 2
        }
        check(i == data.size * 8)
    }

    private fun applyMask(msk: Int) {
        for (y in 0 until size) {
            for (x in 0 until size) {
                val invert = when (msk) {
                    0 -> (x + y) % 2 == 0
                    1 -> y % 2 == 0
                    2 -> x % 3 == 0
                    3 -> (x + y) % 3 == 0
                    4 -> (x / 3 + y / 2) % 2 == 0
                    5 -> x * y % 2 + x * y % 3 == 0
                    6 -> (x * y % 2 + x * y % 3) % 2 == 0
                    7 -> ((x + y) % 2 + x * y % 3) % 2 == 0
                    else -> error("maska $msk")
                }
                modules[y][x] = modules[y][x] xor (invert && !isFunction[y][x])
            }
        }
    }

    // ---- kazneni bodovi za izbor maske ----

    private fun penaltyScore(): Int {
        var result = 0
        for (y in 0 until size) {
            var runColor = false
            var runX = 0
            val history = IntArray(7)
            for (x in 0 until size) {
                if (modules[y][x] == runColor) {
                    runX++
                    if (runX == 5) result += PENALTY_N1 else if (runX > 5) result++
                } else {
                    finderPenaltyAddHistory(runX, history)
                    if (!runColor) result += finderPenaltyCountPatterns(history) * PENALTY_N3
                    runColor = modules[y][x]
                    runX = 1
                }
            }
            result += finderPenaltyTerminateAndCount(runColor, runX, history) * PENALTY_N3
        }
        for (x in 0 until size) {
            var runColor = false
            var runY = 0
            val history = IntArray(7)
            for (y in 0 until size) {
                if (modules[y][x] == runColor) {
                    runY++
                    if (runY == 5) result += PENALTY_N1 else if (runY > 5) result++
                } else {
                    finderPenaltyAddHistory(runY, history)
                    if (!runColor) result += finderPenaltyCountPatterns(history) * PENALTY_N3
                    runColor = modules[y][x]
                    runY = 1
                }
            }
            result += finderPenaltyTerminateAndCount(runColor, runY, history) * PENALTY_N3
        }
        for (y in 0 until size - 1) {
            for (x in 0 until size - 1) {
                val c = modules[y][x]
                if (c == modules[y][x + 1] && c == modules[y + 1][x] && c == modules[y + 1][x + 1]) result += PENALTY_N2
            }
        }
        val dark = modules.sumOf { row -> row.count { it } }
        val total = size * size
        val k = (kotlin.math.abs(dark * 20 - total * 10) + total - 1) / total - 1
        result += k * PENALTY_N4
        return result
    }

    private fun finderPenaltyCountPatterns(h: IntArray): Int {
        val n = h[1]
        val core = n > 0 && h[2] == n && h[3] == n * 3 && h[4] == n && h[5] == n
        return (if (core && h[0] >= n * 4 && h[6] >= n) 1 else 0) + (if (core && h[6] >= n * 4 && h[0] >= n) 1 else 0)
    }

    private fun finderPenaltyTerminateAndCount(currentRunColor: Boolean, currentRunLength: Int, h: IntArray): Int {
        var len = currentRunLength
        if (currentRunColor) {
            finderPenaltyAddHistory(len, h)
            len = 0
        }
        len += size
        finderPenaltyAddHistory(len, h)
        return finderPenaltyCountPatterns(h)
    }

    private fun finderPenaltyAddHistory(currentRunLength: Int, h: IntArray) {
        var len = currentRunLength
        if (h[0] == 0) len += size
        h.copyInto(h, 1, 0, h.size - 1)
        h[0] = len
    }

    private fun alignmentPatternPositions(): IntArray {
        if (version == 1) return IntArray(0)
        val numAlign = version / 7 + 2
        val step = (version * 8 + numAlign * 3 + 5) / (numAlign * 4 - 4) * 2
        val result = IntArray(numAlign)
        result[0] = 6
        var pos = size - 7
        for (i in numAlign - 1 downTo 1) {
            result[i] = pos
            pos -= step
        }
        return result
    }

    companion object {
        const val MIN_VERSION = 1

        /** Dovoljno za URL lokalnog servera (do 213 bajtova na nivou M). */
        const val MAX_VERSION = 10

        private const val PENALTY_N1 = 3
        private const val PENALTY_N2 = 3
        private const val PENALTY_N3 = 40
        private const val PENALTY_N4 = 10

        /** Tekst kao UTF-8 u bajt režimu (jedan segment). */
        fun encodeText(text: String, ecc: Ecc = Ecc.MEDIUM, mask: Int = -1): QrCode =
            encodeBytes(text.toByteArray(Charsets.UTF_8), ecc, mask)

        /** Najmanja verzija 1..[MAX_VERSION] u koju staju [data] na nivou [ecc]; [mask] -1 = izbor po kaznenim bodovima. */
        fun encodeBytes(data: ByteArray, ecc: Ecc = Ecc.MEDIUM, mask: Int = -1): QrCode {
            var version = MIN_VERSION
            while (true) {
                val capacityBits = numDataCodewords(version, ecc) * 8
                if (usedBits(data.size, version) <= capacityBits) break
                if (version >= MAX_VERSION) throw DataTooLongException("${data.size} bajtova ne staje u verziju $MAX_VERSION")
                version++
            }
            val bb = BitBuffer()
            bb.append(0x4, 4) // bajt režim
            bb.append(data.size, charCountBits(version))
            for (b in data) bb.append(b.toInt() and 0xFF, 8)
            val capacityBits = numDataCodewords(version, ecc) * 8
            bb.append(0, minOf(4, capacityBits - bb.length))
            bb.append(0, (8 - bb.length % 8) % 8)
            var pad = 0xEC
            while (bb.length < capacityBits) {
                bb.append(pad, 8)
                pad = pad xor 0xEC xor 0x11
            }
            return QrCode(version, ecc, bb.toBytes(), mask)
        }

        private fun charCountBits(version: Int): Int = if (version <= 9) 8 else 16

        private fun usedBits(bytes: Int, version: Int): Int {
            val ccBits = charCountBits(version)
            if (bytes >= 1 shl ccBits) return Int.MAX_VALUE
            return 4 + ccBits + bytes * 8
        }

        internal fun numRawDataModules(ver: Int): Int {
            var result = (16 * ver + 128) * ver + 64
            if (ver >= 2) {
                val numAlign = ver / 7 + 2
                result -= (25 * numAlign - 10) * numAlign - 55
                if (ver >= 7) result -= 36
            }
            return result
        }

        internal fun numDataCodewords(ver: Int, ecc: Ecc): Int =
            numRawDataModules(ver) / 8 - ECC_CODEWORDS_PER_BLOCK[ecc.ordinal][ver] * NUM_ERROR_CORRECTION_BLOCKS[ecc.ordinal][ver]

        private fun reedSolomonDivisor(degree: Int): ByteArray {
            val result = ByteArray(degree)
            result[degree - 1] = 1
            var root = 1
            for (i in 0 until degree) {
                for (j in result.indices) {
                    result[j] = reedSolomonMultiply(result[j].toInt() and 0xFF, root).toByte()
                    if (j + 1 < result.size) result[j] = (result[j].toInt() xor result[j + 1].toInt()).toByte()
                }
                root = reedSolomonMultiply(root, 0x02)
            }
            return result
        }

        private fun reedSolomonRemainder(data: ByteArray, divisor: ByteArray): ByteArray {
            val result = ByteArray(divisor.size)
            for (b in data) {
                val factor = (b.toInt() xor result[0].toInt()) and 0xFF
                result.copyInto(result, 0, 1, result.size)
                result[result.size - 1] = 0
                for (i in result.indices) result[i] = (result[i].toInt() xor reedSolomonMultiply(divisor[i].toInt() and 0xFF, factor)).toByte()
            }
            return result
        }

        /** Množenje u GF(2^8) sa polinomom 0x11D. */
        private fun reedSolomonMultiply(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor ((y ushr i) and 1) * x
            }
            return z
        }

        private fun bit(x: Int, i: Int): Boolean = (x ushr i) and 1 != 0

        // Tabele iz standarda (indeks 0 je dopuna); redovi su L, M, Q, H.
        private val ECC_CODEWORDS_PER_BLOCK = arrayOf(
            intArrayOf(-1, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18),
            intArrayOf(-1, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26),
            intArrayOf(-1, 13, 22, 18, 26, 18, 24, 18, 22, 20, 24),
            intArrayOf(-1, 17, 28, 22, 16, 22, 28, 26, 26, 24, 28),
        )
        private val NUM_ERROR_CORRECTION_BLOCKS = arrayOf(
            intArrayOf(-1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4),
            intArrayOf(-1, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5),
            intArrayOf(-1, 1, 1, 2, 2, 4, 4, 6, 6, 8, 8),
            intArrayOf(-1, 1, 1, 2, 4, 4, 4, 5, 6, 8, 8),
        )
    }

    private class BitBuffer {
        private val bits = ArrayList<Boolean>()
        val length: Int get() = bits.size

        fun append(value: Int, len: Int) {
            require(len in 0..31 && value ushr len == 0) { "vrednost $value ne staje u $len bita" }
            for (i in len - 1 downTo 0) bits += (value ushr i) and 1 != 0
        }

        fun toBytes(): ByteArray {
            val out = ByteArray(bits.size / 8)
            for (i in bits.indices) if (bits[i]) out[i ushr 3] = (out[i ushr 3].toInt() or (1 shl (7 - (i and 7)))).toByte()
            return out
        }
    }
}
