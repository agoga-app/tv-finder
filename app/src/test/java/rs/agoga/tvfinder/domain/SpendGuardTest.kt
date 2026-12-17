package rs.agoga.tvfinder.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import rs.agoga.tvfinder.domain.model.AppError
import rs.agoga.tvfinder.domain.model.AppResult
import rs.agoga.tvfinder.domain.model.ClaudeAnswer
import rs.agoga.tvfinder.domain.model.ClaudeIntent
import rs.agoga.tvfinder.domain.model.ClaudeModels
import rs.agoga.tvfinder.domain.model.ClaudeUsage
import rs.agoga.tvfinder.domain.model.SpendLimit
import rs.agoga.tvfinder.domain.port.ClaudeReply
import rs.agoga.tvfinder.domain.port.RecommendationPort
import rs.agoga.tvfinder.domain.usecase.GuardedClaude
import rs.agoga.tvfinder.domain.usecase.QueryRouter
import rs.agoga.tvfinder.domain.usecase.SpendGuard
import rs.agoga.tvfinder.domain.usecase.SpendGuard.ReserveResult
import java.time.Instant
import java.time.YearMonth

class SpendGuardTest {
    private val dec = YearMonth.of(2026, 12)
    private val jan = YearMonth.of(2027, 1)
    private val clock = MutableClock(Instant.parse("2026-12-17T20:00:00Z"))
    private val settings = FakeSettings()
    private val ledger = FakeLedger()
    private val guard = SpendGuard(settings, ledger, clock)

    private fun granted(r: ReserveResult) = (r as ReserveResult.Granted).reservation

    @Test fun reservationIsMaxCostPerAd4() {
        assertEquals(1_324L, guard.reservationMicros(ClaudeModels.HAIKU))
        assertEquals(52_960L, guard.reservationMicros(ClaudeModels.OPUS))
        // Nepoznat model -> najskuplja cena.
        assertEquals(52_960L, guard.reservationMicros("claude-unknown"))
    }

    @Test fun costRoundsUpToWholeMicros() {
        // 1 ulazni Haiku token = 0,1 µUSD -> 1 µUSD.
        assertEquals(1L, guard.costMicros(ClaudeUsage(ClaudeModels.HAIKU, 1, 0)))
        // 1500 in × 0,1 + 400 out × 0,5 = 150 + 200 = 350.
        assertEquals(350L, guard.costMicros(ClaudeUsage(ClaudeModels.HAIKU, 1500, 400)))
        assertEquals(0L, guard.costMicros(ClaudeUsage(ClaudeModels.HAIKU, 0, 0)))
    }

    @Test fun n2_priceComesFromTheRequestedModelNotTheResponse() = runBlocking {
        // Haiku zahtev, odgovor sa datumom u imenu: cena Haiku-a (1000 × 0,1 + 1000 × 0,5), ne Opusa (40 puta više).
        val r = granted(guard.reserve(ClaudeModels.HAIKU))
        guard.settle(r, ClaudeUsage("claude-haiku-5-5-20261201", 1000, 1000))
        assertEquals(600L, ledger.months[dec])
        assertNull("oblik traženog modela nije nepoznat model", guard.status.value.unknownModelSeen)
        // Odgovor sa sasvim drugim modelom: i dalje cena traženog, ali Settings to prijavljuje.
        guard.settle(granted(guard.reserve(ClaudeModels.HAIKU)), ClaudeUsage("claude-other-9", 1000, 1000))
        assertEquals(1_200L, ledger.months[dec])
        assertEquals("claude-other-9", guard.status.value.unknownModelSeen)
    }

    @Test fun unknownRequestedModelUsesMostExpensivePriceAndIsReported() = runBlocking {
        val r = granted(guard.reserve("claude-unknown"))
        guard.settle(r, ClaudeUsage("claude-unknown", 1000, 1000))
        assertEquals(4_000L + 20_000L, ledger.months[dec])
        assertEquals("claude-unknown", guard.status.value.unknownModelSeen)
    }

    @Test fun limitOffDenies() = runBlocking {
        settings.setLimit(SpendLimit.Off)
        assertEquals(ReserveResult.Denied(AppError.LimitOff), guard.reserve())
        assertTrue(!guard.canAfford())
    }

    @Test fun overLimitDenies() = runBlocking {
        ledger.months[dec] = 5_000_000L - 1_323L
        assertEquals(ReserveResult.Denied(AppError.SpendLimitReached), guard.reserve())
        ledger.months[dec] = 5_000_000L - 1_324L
        assertTrue(guard.reserve() is ReserveResult.Granted)
    }

    @Test fun loweringLimitBelowSpentDeniesImmediately() = runBlocking {
        ledger.months[dec] = 2_000_000L
        settings.setLimit(SpendLimit.Usd(1_000_000L))
        assertEquals(ReserveResult.Denied(AppError.SpendLimitReached), guard.reserve())
    }

    @Test fun concurrentReservationsCannotExceedLimitTogether() = runBlocking {
        settings.setModel(ClaudeModels.OPUS)
        settings.setLimit(SpendLimit.Usd(1_000_000L)) // 1 USD / 52.960 = 18 rezervacija
        val results = (1..50).map { async { guard.reserve() } }.awaitAll()
        assertEquals(18, results.count { it is ReserveResult.Granted })
    }

    @Test fun settleBooksIntoReservationMonthEvenAfterMidnight() = runBlocking {
        clock.instant = Instant.parse("2026-12-31T23:59:59Z")
        val r = granted(guard.reserve())
        clock.instant = Instant.parse("2027-01-01T00:00:01Z")
        guard.settle(r, ClaudeUsage(ClaudeModels.HAIKU, 1500, 400))
        assertEquals(350L, ledger.months[dec])
        assertNull(ledger.months[jan])
        assertEquals(jan, guard.status.value.month)
        assertEquals(0L, guard.status.value.spentMicros)
    }

    @Test fun settleFullBooksWholeReservationAndReleaseBooksNothing() = runBlocking {
        guard.settleFull(granted(guard.reserve()))
        assertEquals(1_324L, ledger.months[dec])
        guard.release(granted(guard.reserve()))
        assertEquals(1_324L, ledger.months[dec])
        assertEquals(0L, guard.status.value.reservedMicros)
    }

    @Test fun actualCostAboveReservationIsBooked() = runBlocking {
        guard.settle(granted(guard.reserve()), ClaudeUsage(ClaudeModels.HAIKU, 10_000, 4_000))
        assertEquals(3_000L, ledger.months[dec])
    }

    @Test fun bothModelsInSameMonth() = runBlocking {
        guard.settle(granted(guard.reserve()), ClaudeUsage(ClaudeModels.HAIKU, 1000, 1000))
        guard.settle(granted(guard.reserve(ClaudeModels.OPUS)), ClaudeUsage(ClaudeModels.OPUS, 1000, 1000))
        assertEquals(600L + 24_000L, ledger.months[dec])
    }

    @Test fun cancelledCallBooksFullReservation() = runTest {
        // 5.2 §4: virtuelno vreme; rok upita iz koda (12 s), ne stvarnih 50 ms.
        val slow = object : RecommendationPort {
            override suspend fun ask(query: String, model: String): ClaudeReply {
                delay(60_000)
                error("ne stiže")
            }
        }
        val claude = GuardedClaude(slow, guard, settings)
        assertNull(withTimeoutOrNull(QueryRouter.CLAUDE_DEADLINE_MS) { claude.ask("dark") })
        assertEquals(QueryRouter.CLAUDE_DEADLINE_MS, currentTime)
        assertEquals(1_324L, ledger.months[dec])
    }

    @Test fun notSentCallIsReleasedAndRefusalWithUsageIsSettled() = runBlocking {
        val notSent = object : RecommendationPort {
            override suspend fun ask(query: String, model: String): ClaudeReply =
                ClaudeReply.Failed(AppError.NoNetwork, null, maybeReachedServer = false)
        }
        assertEquals(AppResult.Err(AppError.NoNetwork), GuardedClaude(notSent, guard, settings).ask("x"))
        assertNull(ledger.months[dec])

        val refused = object : RecommendationPort {
            override suspend fun ask(query: String, model: String): ClaudeReply = ClaudeReply.Failed(
                AppError.BadResponse(rs.agoga.tvfinder.domain.model.Backend.ANTHROPIC),
                ClaudeUsage(ClaudeModels.HAIKU, 1500, 10),
                maybeReachedServer = true,
            )
        }
        GuardedClaude(refused, guard, settings).ask("x")
        assertEquals(155L, ledger.months[dec])
    }

    @Test fun answeredCallPassesQueryClippedTo300() = runBlocking {
        var seen = ""
        val ok = object : RecommendationPort {
            override suspend fun ask(query: String, model: String): ClaudeReply {
                seen = query
                return ClaudeReply.Answered(
                    ClaudeAnswer(ClaudeIntent.UNCLEAR, emptyList(), emptyList()),
                    ClaudeUsage(model, 10, 10),
                )
            }
        }
        GuardedClaude(ok, guard, settings).ask("a".repeat(1000))
        assertEquals(300, seen.length)
    }
}
