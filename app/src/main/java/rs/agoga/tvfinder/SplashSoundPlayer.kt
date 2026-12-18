package rs.agoga.tvfinder

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import rs.agoga.tvfinder.util.diag.DiagLog

/**
 * Pušta zvuk splasha 4.6 (BRAND.md „Zvuk splasha (4.6)“) kroz AudioTrack MODE_STATIC na media toku, pa prati
 * jačinu TV-a. Bez dozvole i bez biblioteke. Sve operacije nad AudioTrack-om idu redom na jednoj pozadinskoj
 * niti: pravljenje talasa (SplashSound.pcm16) i punjenje počinju odmah pri hladnom startu, a [start] na prvom
 * kadru splasha. Ako talas kasni, zvuk kreće od mesta koje odgovara proteklom vremenu, da udar ostane na AGOGA.
 * Zvuk je ukras: svaka greška se samo beleži, aplikacija radi i bez njega.
 */
class SplashSoundPlayer {

    private val executor: ExecutorService = Executors.newSingleThreadExecutor { r -> Thread(r, "splash-zvuk") }

    /** Zatvoren posle [fadeOutAndRelease] ili [release]; dira se samo sa glavne niti. */
    private var closed = false

    /** Dira se samo na niti [executor]. */
    private var track: AudioTrack? = null

    init {
        executor.execute(::prepare)
    }

    private fun prepare() {
        try {
            val started = SystemClock.elapsedRealtime()
            val pcm = SplashSound.pcm16()
            // BRAND.md: ako pravljenje talasa na TV-u traje preko 50 ms, prebaciti ga na start aplikacije.
            // Merenje ide iza zastavice (test-plan §12.2 t. 5, priča 5.7).
            DiagLog.log(DiagLog.Topic.SPLASH) { "talas: ${SystemClock.elapsedRealtime() - started} ms" }
            val built = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SplashSound.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            if (built.write(pcm, 0, pcm.size) != pcm.size) {
                built.release()
                Log.w(TAG, "AudioTrack nije primio ceo talas")
                return
            }
            track = built
        } catch (e: Exception) {
            Log.w(TAG, "zvuk splasha nije pripremljen", e)
        }
    }

    /** Prvi kadar splasha: kreće zvuk (sat zvuka = sat slike od ovog trenutka). */
    fun start() {
        if (closed) return
        val requestedAt = SystemClock.uptimeMillis()
        executor.execute {
            val t = track ?: return@execute
            try {
                val head = SplashSound.sampleAt(SystemClock.uptimeMillis() - requestedAt)
                if (head >= SplashSound.TOTAL_SAMPLES) return@execute
                if (head > 0) t.setPlaybackHeadPosition(head)
                t.play()
            } catch (e: Exception) {
                Log.w(TAG, "zvuk splasha nije pušten", e)
            }
        }
    }

    /** Kraj splasha (i preskok sa OK): utišavanje SKIP_FADE_MS, pa stop i oslobađanje. */
    fun fadeOutAndRelease() = close(fadeMs = SplashSound.SKIP_FADE_MS)

    /** Activity staje: odmah stop i oslobađanje. */
    fun release() = close(fadeMs = 0L)

    private fun close(fadeMs: Long) {
        if (closed) return
        closed = true
        executor.execute {
            val t = track ?: return@execute
            track = null
            try {
                if (fadeMs > 0 && t.playState == AudioTrack.PLAYSTATE_PLAYING) {
                    val steps = 8
                    for (s in 1..steps) {
                        t.setVolume(1f - s.toFloat() / steps)
                        Thread.sleep(fadeMs / steps)
                    }
                }
                t.stop()
            } catch (e: Exception) {
                Log.w(TAG, "zvuk splasha nije zaustavljen", e)
            } finally {
                t.release()
            }
        }
        executor.shutdown()
    }

    private companion object {
        const val TAG = "SplashSound"
    }
}
