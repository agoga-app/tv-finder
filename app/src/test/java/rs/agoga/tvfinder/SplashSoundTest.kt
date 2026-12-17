package rs.agoga.tvfinder

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Zvuk splasha 4.6 (BRAND.md „Zvuk splasha (4.6)“): talas se pravi u kodu i proverava na JVM-u.
 * Sa -Ptvfinder.splashWav=<putanja> test upisuje i WAV za slušanje pre TV-a.
 */
class SplashSoundTest {

    private val pcm = SplashSound.pcm16()

    private fun ms(sample: Int) = sample * 1000.0 / SplashSound.SAMPLE_RATE

    private fun rms(data: FloatArray, fromMs: Long, toMs: Long): Double {
        val a = SplashSound.sampleAt(fromMs)
        val b = SplashSound.sampleAt(toMs)
        var sum = 0.0
        for (i in a until b) sum += data[i].toDouble() * data[i]
        return sqrt(sum / (b - a))
    }

    @Test
    fun lengthIsExactlyTheSplash() {
        assertEquals(44_100, SplashSound.SAMPLE_RATE)
        assertEquals(176_400, pcm.size)
        assertEquals(SplashSound.sampleAt(SPLASH_TOTAL_MS), pcm.size)
    }

    @Test
    fun peakIsAboutMinus12DbfsAndNeverClips() {
        val peak = pcm.maxOf { abs(it.toInt()) }
        val dbfs = 20 * log10(peak / 32767.0)
        assertTrue("vrh $dbfs dBFS ≤ −12", dbfs <= -12.0 + 1e-3)
        assertTrue("vrh $dbfs dBFS nije previše tih", dbfs >= -12.5)
        val raw = SplashSound.mix()
        assertTrue("miks pre normalizacije je konačan", raw.all { it.isFinite() })
        assertTrue("nijedan uzorak nije na granici 16 bita", pcm.none { it == Short.MAX_VALUE || it == Short.MIN_VALUE })
    }

    @Test
    fun silenceAtStartAndEnd() {
        val firstSound = pcm.indexOfFirst { it.toInt() != 0 }
        assertTrue("tišina do početka pera (${ms(firstSound)} ms)", firstSound >= SplashSound.sampleAt(SPLASH_SHELL_START_MS))
        val tail = SplashSound.sampleAt(SPLASH_TOTAL_MS - SplashSound.TAIL_SILENCE_MS)
        for (i in tail until pcm.size) assertEquals("tišina na kraju ($i)", 0, pcm[i].toInt())
        // Sve utihne sa slikom: posle početka nestajanja nivo samo opada, bez novog znaka.
        val lastSound = pcm.indexOfLast { it.toInt() != 0 }
        assertTrue("poslednji zvuk pre ${SPLASH_TOTAL_MS - SplashSound.TAIL_SILENCE_MS} ms", lastSound < tail)
    }

    @Test
    fun cueOnsetsAreAtTheTimelineSamples() {
        val expected = mapOf(
            SplashSound.Cue.PEN to (SPLASH_SHELL_START_MS to SPLASH_HAIR_END_MS),
            SplashSound.Cue.THRUM to (SPLASH_WORDMARK_START_MS to SPLASH_WORDMARK_START_MS + SplashSound.THRUM_DECAY_MS),
            SplashSound.Cue.SHIMMER to (SPLASH_GLINT_START_MS to SPLASH_GLINT_END_MS),
        )
        for ((cue, window) in expected) {
            assertEquals(cue.name, window, cue.startMs to cue.endMs)
            val wave = SplashSound.render(cue)
            val start = SplashSound.sampleAt(cue.startMs)
            val end = SplashSound.sampleAt(cue.endMs)
            val first = wave.indexOfFirst { it != 0f }
            val last = wave.indexOfLast { it != 0f }
            assertTrue("$cue počinje na ${cue.startMs} ms (prvi uzorak ${ms(first)} ms)", first in start..start + 2)
            assertTrue("$cue završava do ${cue.endMs} ms (poslednji ${ms(last)} ms)", last < end)
        }
        // Udar je u miksu jasno najglasniji odmah posle otkrivanja AGOGA.
        val mix = SplashSound.mix()
        val before = rms(mix, SPLASH_WORDMARK_START_MS - 100, SPLASH_WORDMARK_START_MS)
        val after = rms(mix, SPLASH_WORDMARK_START_MS + 5, SPLASH_WORDMARK_START_MS + 105)
        assertTrue("udar je bar 15 dB iznad pera (${20 * log10(after / before)} dB)", after > before * 5.6)
    }

    @Test
    fun levelsMatchBrand() {
        val pen = SplashSound.render(SplashSound.Cue.PEN).maxOf { abs(it) }
        val thrum = SplashSound.render(SplashSound.Cue.THRUM).maxOf { abs(it) }
        val shimmer = SplashSound.render(SplashSound.Cue.SHIMMER).maxOf { abs(it) }
        val penDb = 20 * log10(pen / thrum)
        val shimmerDb = 20 * log10(shimmer / thrum)
        assertTrue("pero oko −24 dB ispod udara ($penDb)", penDb in -26.0..-22.0)
        assertTrue("sjaj oko −20 dB ispod udara ($shimmerDb)", shimmerDb in -22.0..-18.0)
        // Udar opada: 1 s posle napada je bar 25 dB tiši.
        val thrumWave = SplashSound.render(SplashSound.Cue.THRUM)
        val early = rms(thrumWave, SPLASH_WORDMARK_START_MS, SPLASH_WORDMARK_START_MS + 50)
        val late = rms(thrumWave, SPLASH_WORDMARK_START_MS + 1_000, SPLASH_WORDMARK_START_MS + 1_050)
        assertTrue("udar opada (${20 * log10(late / early)} dB)", late < early * 0.056)
    }

    @Test
    fun deterministicAndFast() {
        assertTrue("isti talas pri svakom pravljenju", pcm.contentEquals(SplashSound.pcm16()))
        val t0 = System.nanoTime()
        SplashSound.pcm16()
        val ms = (System.nanoTime() - t0) / 1_000_000
        println("SplashSound.pcm16 na JVM-u: $ms ms")
        assertTrue("pravljenje na JVM-u ispod 1 s ($ms ms)", ms < 1_000)
    }

    @Test
    fun wavHeaderIsPcm16Mono() {
        val wav = SplashSound.toWav(pcm)
        assertEquals(44 + pcm.size * 2, wav.size)
        assertEquals("RIFF", String(wav, 0, 4))
        assertEquals("WAVE", String(wav, 8, 4))
        assertEquals("data", String(wav, 36, 4))
        System.getProperty("tvfinder.splashWav")?.takeIf { it.isNotBlank() }?.let { path ->
            File(path).apply { parentFile?.mkdirs() }.writeBytes(wav)
            println("WAV upisan: $path")
        }
    }

    @Test
    fun soundStartsOnTheFirstSplashFrame() {
        // runSplash javlja prvi kadar tačno jednom, posle prvog sata, pre prvog setElapsed.
        val events = mutableListOf<String>()
        val frames = ArrayDeque(listOf(10_000L, 10_016L, 14_000L))
        runBlocking {
            runSplash(
                nextFrameMs = { frames.removeFirst() },
                setElapsed = { events += "elapsed $it" },
                setActive = { events += "active $it" },
                onFirstFrame = { events += "first" },
            )
        }
        assertEquals(listOf("active true", "first", "elapsed 16", "elapsed $SPLASH_TOTAL_MS", "active false"), events)
    }
}
