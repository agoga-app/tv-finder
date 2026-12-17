package rs.agoga.tvfinder.domain.usecase

import rs.agoga.tvfinder.domain.model.Query

/** Skraćivanje i čišćenje teksta upita (AD-3). */
object QueryText {
    private val leadingPhrases = listOf(
        "hoću da gledam", "hocu da gledam", "želim da gledam", "zelim da gledam",
        "pusti mi", "nađi mi", "nadji mi", "pronađi mi", "pronadji mi", "daj mi",
        "pusti", "nađi", "nadji", "pronađi", "pronadji", "traži", "trazi",
        "search for", "look for", "play", "find", "search", "watch",
    )

    fun clip(text: String): String = text.trim().take(Query.MAX_LENGTH)

    /** Skida uvodni izraz („pusti mi“, „find“...) za TMDB pretragu; ako ostane prazno, vraća ulaz. */
    fun clean(text: String): String {
        val t = clip(text)
        val lower = t.lowercase()
        val phrase = leadingPhrases.firstOrNull { lower.startsWith("$it ") } ?: return t
        return t.substring(phrase.length).trim().ifEmpty { t }
    }
}
