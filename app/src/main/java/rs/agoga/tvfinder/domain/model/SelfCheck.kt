package rs.agoga.tvfinder.domain.model

/**
 * Ishod jedne mrežne provere samoprovere (priča 5.5). Nosi samo ono što sme na ekran: OK, HTTP kod ili kratak
 * razlog. Nikad ključ, zaglavlje ni telo odgovora (AD-1, AD-14).
 */
sealed interface CheckOutcome {
    data object Ok : CheckOutcome

    /** Ključ nije sačuvan; zahtev nije poslat. */
    data object NoKey : CheckOutcome

    /** Sačuvan ključ ima znak koji ne sme u zaglavlje (KeyShape.charsetOk); zahtev nije poslat. */
    data object KeyUnusable : CheckOutcome

    data class Http(val code: Int) : CheckOutcome

    data object Timeout : CheckOutcome

    data object NoNetwork : CheckOutcome

    /** 2xx, ali odgovor nije ono što očekujemo (npr. Wikidata bez Netflix ID-ja za poznat naslov). */
    data object Unexpected : CheckOutcome
}

/** Da li je usluga iz kataloga instalirana na TV-u (AD-8), u trenutku samoprovere. */
data class ServiceCheck(val service: ServiceInfo, val installed: Boolean)

/** Rezultat jednog prolaza samoprovere. Claude se namerno ne proverava (trošak; njegov dokaz je R2 smoke liste). */
data class SelfCheckReport(
    val tmdb: CheckOutcome,
    val wikidata: CheckOutcome,
    val services: List<ServiceCheck>,
)
