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
 * Priča 0.1b, pregled M1 (vreme iz 4.6: ukupno SPLASH_TOTAL_MS): petlja splasha (runSplash) sa lažnim satom kadrova, na JVM-u kroz runBlocking.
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

    private fun run(frames: List<Long>, skipRequested: () -> Boolean = { false }): Pair<Recorded, FakeFrameClock> {
        val clock = FakeFrameClock(frames)
        val rec = Recorded()
        runBlocking {
            runSplash(nextFrameMs = clock::next, setElapsed = { rec.elapsed += it }, setActive = { rec.active += it }, skipRequested = skipRequested)
        }
        return rec to clock
    }

    @Test
    fun timeIsMeasuredFromFirstFrame() {
        // Uređaj radi već 10 s: kadrovi 10 000, 13 999, 14 000 -> vidljiv, vidljiv, gotov.
        val (rec, clock) = run(listOf(10_000L, 13_999L, 14_000L))
        assertEquals(listOf(3_999L, SPLASH_TOTAL_MS), rec.elapsed)
        assertTrue("3999 ms posle prvog kadra splash još stoji", SplashTiming.isVisible(rec.elapsed[0]))
        assertEquals("posle 4000 ms nema splasha", false, SplashTiming.isVisible(rec.elapsed.last()))
        assertEquals("petlja ne traži kadar posle kraja", 3, clock.requested)
    }

    @Test
    fun fadeFramesAreReportedUntilTotal() {
        val (rec, clock) = run(listOf(5_000L, 5_016L, 8_750L, 8_999L, 9_016L))
        assertEquals(listOf(16L, 3_750L, 3_999L, 4_016L), rec.elapsed)
        assertEquals(0.5f, SplashTiming.alpha(3_750L), 1e-6f)
        assertEquals(5, clock.requested)
    }

    @Test
    fun slowFirstFramesDoNotShortenSplash() {
        // Prvi kadar je spor (npr. 300 ms posle onCreate); merenje kreće od njega, ne od nule.
        val (rec, _) = run(listOf(300L, 400L, 4_200L, 4_300L))
        assertEquals(listOf(100L, 3_900L, SPLASH_TOTAL_MS), rec.elapsed)
    }

    @Test
    fun story46_okSkipEndsSplashOnNextFrame() {
        // OK stigne posle drugog kadra (500 ms): sledeći kadar je kraj (elapsed = ukupno), bez nestajanja.
        var skip = false
        val clock = FakeFrameClock(listOf(1_000L, 1_500L, 1_516L, 1_532L))
        val elapsed = mutableListOf<Long>()
        val active = mutableListOf<Boolean>()
        runBlocking {
            runSplash(
                nextFrameMs = clock::next,
                setElapsed = { elapsed += it; if (it == 500L) skip = true },
                setActive = { active += it },
                skipRequested = { skip },
            )
        }
        assertEquals(listOf(500L, SPLASH_TOTAL_MS), elapsed)
        assertEquals("posle preskakanja nema više kadrova", 3, clock.requested)
        assertEquals("gutanje se gasi tačno jednom", listOf(true, false), active)
        assertEquals("preskočen splash je potpuno nestao", 0f, SplashTiming.alpha(elapsed.last()), 0f)
    }

    @Test
    fun activeIsTrueThenFalseExactlyOnce() {
        // Pregled F1: bez setActive(false) daljinski ostaje mrtav; dvaput je takođe greška.
        val (rec, _) = run(listOf(10_000L, 10_499L, 14_000L))
        assertEquals(listOf(true, false), rec.active)
    }

    @Test
    fun activeIsTrueBeforeFirstFrame() {
        val active = mutableListOf<Boolean>()
        var activeWhenFirstFrameRequested: List<Boolean>? = null
        val frames = ArrayDeque(listOf(0L, SPLASH_TOTAL_MS))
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
