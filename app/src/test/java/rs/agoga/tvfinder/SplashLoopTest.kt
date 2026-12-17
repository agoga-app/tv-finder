package rs.agoga.tvfinder

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Priča 0.1b, pregled M1: petlja splasha (runSplash) sa lažnim satom kadrova, na JVM-u kroz runBlocking.
 * U aplikaciji je sat `withFrameMillis { it }`; ovde vraća zadata vremena kadrova. Zamena za Compose
 * test sat iz kriterijuma (compose ui-test je nova zavisnost, nije dozvoljena; neslaganje Johnu i Muratu).
 */
class SplashLoopTest {

    /** Lažni sat: vraća zadata vremena kadrova redom i broji koliko je kadrova traženo. */
    private class FakeFrameClock(private val frames: List<Long>) {
        var requested = 0
            private set

        suspend fun next(): Long {
            check(requested < frames.size) { "petlja traži kadar posle kraja splasha" }
            return frames[requested++]
        }
    }

    private class Recorded {
        val elapsed = mutableListOf<Long>()
        val active = mutableListOf<Boolean>()
    }

    private fun run(frames: List<Long>): Pair<Recorded, FakeFrameClock> {
        val clock = FakeFrameClock(frames)
        val rec = Recorded()
        runBlocking {
            runSplash(nextFrameMs = clock::next, setElapsed = { rec.elapsed += it }, setActive = { rec.active += it })
        }
        return rec to clock
    }

    @Test
    fun timeIsMeasuredFromFirstFrame() {
        // Uređaj radi već 10 s: kadrovi 10 000, 10 499, 10 700 -> vidljiv, vidljiv, gotov (pregled F5).
        val (rec, clock) = run(listOf(10_000L, 10_499L, 10_700L))
        assertEquals(listOf(499L, 700L), rec.elapsed)
        assertTrue("499 ms posle prvog kadra splash još stoji", SplashTiming.isVisible(rec.elapsed[0]))
        assertEquals("na 499 ms potpuno neprovidan", 1f, SplashTiming.alpha(rec.elapsed[0]), 0f)
        assertEquals("posle 700 ms nema splasha", false, SplashTiming.isVisible(rec.elapsed.last()))
        assertEquals("petlja ne traži kadar posle kraja", 3, clock.requested)
    }

    @Test
    fun fadeFramesAreReportedUntilTotal() {
        val (rec, clock) = run(listOf(5_000L, 5_016L, 5_550L, 5_699L, 5_716L))
        assertEquals(listOf(16L, 550L, 699L, 716L), rec.elapsed)
        assertEquals(0.75f, SplashTiming.alpha(550L), 1e-6f)
        assertEquals(5, clock.requested)
    }

    @Test
    fun slowFirstFramesDoNotShortenSplash() {
        // Prvi kadar je spor (npr. 300 ms posle onCreate); merenje kreće od njega, ne od nule.
        val (rec, _) = run(listOf(300L, 400L, 900L, 1_000L))
        assertEquals(listOf(100L, 600L, 700L), rec.elapsed)
    }

    @Test
    fun activeIsTrueThenFalseExactlyOnce() {
        // Pregled F1: bez setActive(false) daljinski ostaje mrtav; dvaput je takođe greška.
        val (rec, _) = run(listOf(10_000L, 10_499L, 10_700L))
        assertEquals(listOf(true, false), rec.active)
    }

    @Test
    fun activeIsTrueBeforeFirstFrame() {
        val active = mutableListOf<Boolean>()
        var activeWhenFirstFrameRequested: List<Boolean>? = null
        val frames = ArrayDeque(listOf(0L, 700L))
        runBlocking {
            runSplash(
                nextFrameMs = {
                    if (activeWhenFirstFrameRequested == null) activeWhenFirstFrameRequested = active.toList()
                    frames.removeFirst()
                },
                setElapsed = {},
                setActive = { active += it },
            )
        }
        assertEquals("gutanje tastera uključeno pre prvog kadra", listOf(true), activeWhenFirstFrameRequested)
    }

    @Test
    fun activeIsFalseOnceWhenCancelledMidSplash() {
        // Pregled N1: otkazivanje usred splasha (npr. kompozicija ugašena) ne sme ostaviti gutanje tastera.
        val active = mutableListOf<Boolean>()
        val elapsed = mutableListOf<Long>()
        val reachedSecondFrame = CompletableDeferred<Unit>()
        runBlocking {
            val job = launch(start = CoroutineStart.UNDISPATCHED) {
                var n = 0
                runSplash(
                    nextFrameMs = {
                        n++
                        if (n == 1) {
                            10_000L
                        } else {
                            reachedSecondFrame.complete(Unit)
                            CompletableDeferred<Long>().await() // kadar koji nikad ne stiže
                        }
                    },
                    setElapsed = { elapsed += it },
                    setActive = { active += it },
                )
            }
            // Ako petlja ne stigne do drugog kadra (npr. vreme ne meri od prvog kadra), test pada, ne visi.
            withTimeout(5_000) { reachedSecondFrame.await() }
            job.cancel(CancellationException("kompozicija ugašena"))
            job.join()
        }
        assertEquals(listOf(true, false), active)
        assertEquals(emptyList<Long>(), elapsed)
    }
}
