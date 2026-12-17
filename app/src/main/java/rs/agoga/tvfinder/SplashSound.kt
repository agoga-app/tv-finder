package rs.agoga.tvfinder

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

/*
 * Zvuk splasha 4.6 (BRAND.md „Zvuk splasha (4.6)“, #212/#213): sintetisan u kodu, bez zvučnih fajlova
 * (repo je javan, MIT) i bez biblioteke. Ovde je samo čista matematika (bez Androida), pod JVM testom
 * SplashSoundTest; puštanje je u SplashSoundPlayer. Početci znakova su konstante iz SplashTiming.kt,
 * pa promena ritma slike pomera i zvuk.
 */
object SplashSound {

    const val SAMPLE_RATE = 44_100

    /** Ceo zvuk traje koliko i splash. */
    const val TOTAL_SAMPLES: Int = (SPLASH_TOTAL_MS * SAMPLE_RATE / 1000).toInt()

    /** Vrh celog zvuka (BRAND.md: oko −12 dBFS). */
    const val PEAK_DBFS = -12.0

    /** Poslednjih 50 ms je čista tišina. */
    const val TAIL_SILENCE_MS = 50L

    /** OK preskače splash: brzo utišavanje umesto tvrdog reza (BRAND.md). */
    const val SKIP_FADE_MS = 80L

    /** Opadanje udara; posle ovoga udar je tačno nula. */
    const val THRUM_DECAY_MS = 1_200L

    /** Znak zvuka i njegov prozor na satu splasha (0 = prvi iscrtani kadar). */
    enum class Cue(val startMs: Long, val endMs: Long) {
        /** Tihi šum „pera“ dok se kaciga crta. */
        PEN(SPLASH_SHELL_START_MS, SPLASH_HAIR_END_MS),

        /** Dubok topao udar na otkrivanje AGOGA. */
        THRUM(SPLASH_WORDMARK_START_MS, SPLASH_WORDMARK_START_MS + THRUM_DECAY_MS),

        /** Visok sjaj na zlatni odsjaj. */
        SHIMMER(SPLASH_GLINT_START_MS, SPLASH_GLINT_END_MS),
    }

    /** Indeks uzorka za vreme [ms] od prvog kadra. */
    fun sampleAt(ms: Long): Int = (ms * SAMPLE_RATE / 1000).toInt()

    /** Relativni nivoi znakova pre normalizacije (udar je 1). */
    private const val PEN_LEVEL = 0.063 // oko −24 dB ispod udara
    private const val SHIMMER_LEVEL = 0.1 // oko −20 dB ispod udara

    /** Sirov znak, ceo splash dug (nula van prozora), bez normalizacije i bez utišavanja na kraju. */
    fun render(cue: Cue): FloatArray {
        val out = FloatArray(TOTAL_SAMPLES)
        when (cue) {
            Cue.PEN -> renderPen(out)
            Cue.THRUM -> renderThrum(out)
            Cue.SHIMMER -> renderShimmer(out)
        }
        return out
    }

    /** Svi znakovi zajedno, sa utišavanjem 3500 → 3950 ms i tišinom do kraja, pre normalizacije. */
    fun mix(): FloatArray {
        val out = FloatArray(TOTAL_SAMPLES)
        for (cue in Cue.entries) {
            val part = render(cue)
            for (i in out.indices) out[i] += part[i]
        }
        val fadeStart = sampleAt(SPLASH_FADE_START_MS)
        val silentFrom = sampleAt(SPLASH_TOTAL_MS - TAIL_SILENCE_MS)
        for (i in fadeStart until TOTAL_SAMPLES) {
            out[i] *= if (i >= silentFrom) 0f else 1f - (i - fadeStart).toFloat() / (silentFrom - fadeStart)
        }
        return out
    }

    /** Konačan PCM 16-bit mono 44,1 kHz: miks normalizovan tako da je vrh tačno [PEAK_DBFS]. */
    fun pcm16(): ShortArray {
        val mixed = mix()
        var peak = 0f
        for (v in mixed) peak = maxOf(peak, abs(v))
        val target = 10.0.pow(PEAK_DBFS / 20.0) * Short.MAX_VALUE
        val gain = if (peak > 0f) target / peak else 0.0
        return ShortArray(mixed.size) { (mixed[it] * gain).roundToInt().coerceIn(-Short.MAX_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort() }
    }

    /** RIFF/WAVE fajl (PCM 16-bit mono) za slušanje pre TV-a. */
    fun toWav(pcm: ShortArray): ByteArray {
        val dataBytes = pcm.size * 2
        val buf = java.nio.ByteBuffer.allocate(44 + dataBytes).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        buf.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVE".toByteArray())
        buf.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(SAMPLE_RATE).putInt(SAMPLE_RATE * 2).putShort(2).putShort(16)
        buf.put("data".toByteArray()).putInt(dataBytes)
        for (s in pcm) buf.putShort(s)
        return buf.array()
    }

    /** Deterministički šum (xorshift), isti zvuk pri svakom pokretanju. */
    private class Noise(seed: Int) {
        private var state = seed
        fun next(): Float {
            state = state xor (state shl 13)
            state = state xor (state ushr 17)
            state = state xor (state shl 5)
            return state / Int.MAX_VALUE.toFloat()
        }
    }

    private fun onePoleCoef(cutoffHz: Double): Float = (1.0 - exp(-2.0 * PI * cutoffHz / SAMPLE_RATE)).toFloat()

    /** Pero: beli šum kroz pojasni filtar (~1,5–5 kHz), talasanje jačine, ulaz 120 ms, izlaz 250 ms. */
    private fun renderPen(out: FloatArray) {
        val start = sampleAt(Cue.PEN.startMs)
        val end = sampleAt(Cue.PEN.endMs)
        val attack = sampleAt(120)
        val release = sampleAt(250)
        val noise = Noise(0x5A11E)
        val hp = onePoleCoef(1_500.0)
        val lp = onePoleCoef(5_000.0)
        var low = 0f
        var band = 0f
        var band2 = 0f
        var peak = 1e-9f
        for (i in start until end) {
            val n = noise.next()
            low += hp * (n - low)
            val high = n - low
            band += lp * (high - band)
            band2 += lp * (band - band2)
            val k = i - start
            val t = k.toDouble() / SAMPLE_RATE
            val env = minOf(1f, k.toFloat() / attack, (end - i).toFloat() / release)
            // Potez pera: sporo talasanje i sitnije „zrno“, da ne zvuči kao ravan šum u signalu.
            val wobble = (0.65 + 0.25 * sin(2 * PI * 2.3 * t) + 0.1 * sin(2 * PI * 7.1 * t)).toFloat()
            out[i] = band2 * env * wobble
            peak = maxOf(peak, abs(out[i]))
        }
        val scale = (PEN_LEVEL / peak).toFloat()
        for (i in start until end) out[i] *= scale
    }

    /** Udar: sinusi 55 i 65 Hz sa padom visine, meki 2. i 3. harmonik, kratak šumni dodir; napad 6 ms, opadanje 1,2 s. */
    private fun renderThrum(out: FloatArray) {
        val start = sampleAt(Cue.THRUM.startMs)
        val end = minOf(sampleAt(Cue.THRUM.endMs), TOTAL_SAMPLES)
        val taper = sampleAt(150)
        val noise = Noise(0x7A0)
        val clickLp = onePoleCoef(900.0)
        var click = 0f
        var phase55 = 0.0
        var phase65 = 0.0
        var peak = 1e-9f
        for (i in start until end) {
            val t = (i - start).toDouble() / SAMPLE_RATE
            // Blag pad visine: +8 % na početku, do osnovne visine za oko 80 ms.
            val glide = 1.0 + 0.08 * exp(-t / 0.027)
            phase55 += 2 * PI * 55.0 * glide / SAMPLE_RATE
            phase65 += 2 * PI * 65.0 * glide / SAMPLE_RATE
            val attack = 1.0 - exp(-t / 0.002)
            val body = exp(-t / 0.30)
            val upper = exp(-t / 0.18)
            var v = attack * (
                body * (sin(phase55) + 0.5 * sin(phase65)) +
                    upper * (0.35 * sin(2 * phase55) + 0.12 * sin(3 * phase55))
                )
            click += clickLp * (noise.next() - click)
            v += 0.6 * click * attack * exp(-t / 0.012)
            // Meki kraj poslednjih 150 ms, da udar završi tačno na nuli.
            val tail = minOf(1.0, (end - i).toDouble() / taper)
            out[i] = (v * tail).toFloat()
            peak = maxOf(peak, abs(out[i]))
        }
        for (i in start until end) out[i] /= peak
    }

    /** Sjaj: tri tiha visoka sinusa sa treperenjem 9 Hz, meki prozor preko celog odsjaja. */
    private fun renderShimmer(out: FloatArray) {
        val start = sampleAt(Cue.SHIMMER.startMs)
        val end = sampleAt(Cue.SHIMMER.endMs)
        val len = (end - start).toDouble()
        val partials = doubleArrayOf(2_637.0, 3_520.0, 5_274.0)
        val weights = doubleArrayOf(1.0, 0.6, 0.35)
        var peak = 1e-9f
        for (i in start until end) {
            val t = (i - start).toDouble() / SAMPLE_RATE
            val x = (i - start) / len
            // Brži ulaz, duži rep: sin² prozor iskrivljen ka početku (vrh odsjaja je na prvoj trećini).
            val w = sin(PI * x.pow(0.6))
            val env = w * w
            val tremolo = 0.8 + 0.2 * sin(2 * PI * 9.0 * t)
            var v = 0.0
            for (p in partials.indices) v += weights[p] * sin(2 * PI * partials[p] * t + p)
            out[i] = (v * env * tremolo).toFloat()
            peak = maxOf(peak, abs(out[i]))
        }
        val scale = (SHIMMER_LEVEL / peak).toFloat()
        for (i in start until end) out[i] *= scale
    }
}
