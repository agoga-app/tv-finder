package rs.agoga.tvfinder.buildcheck

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * N10 (pregled 5.1): parser dex-a iz buildSrc koji koriste checkReleaseDexLogging (M5) i checkReleaseNoTestCode (#255).
 * Mali dex se sklapa ovde (header + string_ids + type_ids + method_ids + string_data), bez d8 i bez APK-a.
 */
class DexScanTest {

    /** Sklapa najmanji dex koji parser čita: [methods] su parovi (deskriptor klase, ime metoda). */
    private fun dex(types: List<String>, methods: List<Pair<String, String>>): ByteArray {
        val strings = (types + methods.map { it.first } + methods.map { it.second }).distinct()
        val allTypes = (types + methods.map { it.first }).distinct()
        val headerSize = 0x70
        val stringIdsOff = headerSize
        val typeIdsOff = stringIdsOff + 4 * strings.size
        val methodIdsOff = typeIdsOff + 4 * allTypes.size
        var dataOff = methodIdsOff + 8 * methods.size
        val data = ByteArrayOutputStream()
        val stringOffsets = strings.map { s ->
            val at = dataOff + data.size()
            var len = s.length
            do { // uleb128
                var b = len and 0x7F
                len = len ushr 7
                if (len != 0) b = b or 0x80
                data.write(b)
            } while (len != 0)
            data.write(s.toByteArray(Charsets.UTF_8))
            data.write(0)
            at
        }
        val buf = ByteBuffer.allocate(dataOff + data.size()).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("dex\n035\u0000".toByteArray(Charsets.US_ASCII))
        buf.putInt(0x38, strings.size); buf.putInt(0x3C, stringIdsOff)
        buf.putInt(0x40, allTypes.size); buf.putInt(0x44, typeIdsOff)
        buf.putInt(0x58, methods.size); buf.putInt(0x5C, methodIdsOff)
        stringOffsets.forEachIndexed { i, off -> buf.putInt(stringIdsOff + 4 * i, off) }
        allTypes.forEachIndexed { i, t -> buf.putInt(typeIdsOff + 4 * i, strings.indexOf(t)) }
        methods.forEachIndexed { i, (cls, name) ->
            buf.putShort(methodIdsOff + 8 * i, allTypes.indexOf(cls).toShort())
            buf.putShort(methodIdsOff + 8 * i + 2, 0)
            buf.putInt(methodIdsOff + 8 * i + 4, strings.indexOf(name))
        }
        buf.position(dataOff)
        buf.put(data.toByteArray())
        return buf.array()
    }

    private val log = "Landroid/util/Log;"

    @Test
    fun n10_findsOneLogIAndNothingElse() {
        val d = dex(listOf("Lrs/agoga/tvfinder/A;"), listOf(log to "i", log to "e", log to "w", "Lrs/agoga/tvfinder/A;" to "d"))
        assertEquals(listOf("i"), DexScan.diagnosticLogCalls(d))
    }

    @Test
    fun n10_logVAndDAreFoundAndOtherLogClassesAreNot() {
        val d = dex(emptyList(), listOf(log to "v", "Lfoo/Log;" to "i", log to "d", "Landroid/util/LogPrinter;" to "i"))
        assertEquals(listOf("v", "d"), DexScan.diagnosticLogCalls(d))
        assertEquals(listOf("Landroid/util/Log;", "Lfoo/Log;", "Landroid/util/LogPrinter;"), DexScan.types(d))
    }

    @Test
    fun n10_noLogCallsGiveEmptyList() {
        assertEquals(emptyList<String>(), DexScan.diagnosticLogCalls(dex(listOf("La;"), listOf(log to "e", "La;" to "i"))))
    }

    @Test
    fun n10_longStringsWithMultiByteLengthAreRead() {
        // Dužina 300 je uleb128 od dva bajta: parser mora da ih preskoči oba.
        val longName = "L" + "x".repeat(298) + ";"
        val d = dex(listOf(longName), listOf(longName to "i", log to "i"))
        assertEquals(listOf("i"), DexScan.diagnosticLogCalls(d))
        assertEquals(longName, DexScan.types(d).first())
        assertEquals(longName + "->i", DexScan.methods(d).first().toString())
    }

    @Test
    fun p255_testTypesAreFoundIncludingArrays() {
        val d = dex(
            listOf(
                "Landroidx/test/runner/AndroidJUnitRunner;",
                "[Landroidx/compose/ui/test/SemanticsNodeInteraction;",
                "Landroidx/compose/ui/text/TextStyle;",
                "Landroidx/testing/NotOurs;",
                "Lrs/agoga/tvfinder/MainActivity;",
            ),
            emptyList(),
        )
        assertEquals(
            listOf("Landroidx/test/runner/AndroidJUnitRunner;", "[Landroidx/compose/ui/test/SemanticsNodeInteraction;"),
            DexScan.testTypes(d),
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun n10_notADexIsRejectedNotSilentlyEmpty() {
        DexScan.methods(ByteArray(0x70))
    }

    @Test
    fun n10_realDebugApkParses() {
        // Ako je debug APK već sagrađen: parser na pravom dex-u nalazi MainActivity (tj. ne vraća tiho prazno).
        val apk = File("build/outputs/apk/debug").walkTopDown().firstOrNull { it.isFile && it.name.endsWith(".apk") }
        assumeTrue("debug APK još nije sagrađen", apk != null)
        val types = ZipFile(apk!!).use { zip ->
            zip.entries().asSequence().filter { Regex("""classes\d*\.dex""").matches(it.name) }
                .flatMap { e -> DexScan.types(zip.getInputStream(e).use { it.readBytes() }) }.toList()
        }
        assertTrue(types.contains("Lrs/agoga/tvfinder/MainActivity;"))
    }
}
