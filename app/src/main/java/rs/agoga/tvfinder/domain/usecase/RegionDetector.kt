package rs.agoga.tvfinder.domain.usecase

import rs.agoga.tvfinder.domain.model.Availability
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource

/**
 * Izbor regiona (#202, odluka Boby): prvo vremenska zona TV-a (Europe/Belgrade -> RS), jer jezik TV-a
 * ne kaže gde je TV (Aleksandrov TV ima en-GB), pa zemlja iz Locale, pa [FALLBACK]. Bez mreže.
 * [regionOfZone] je android.icu.util.TimeZone.getRegion na uređaju; u testu obična mapa.
 */
object RegionDetector {
    const val FALLBACK = "RS"
    private val ISO2 = Regex("^[A-Z]{2}$")

    fun detect(timeZoneId: String?, regionOfZone: (String) -> String?, localeCountry: String?): DetectedRegion {
        val fromZone = timeZoneId?.let { id -> runCatching { regionOfZone(id) }.getOrNull() }?.uppercase()
        if (fromZone != null && ISO2.matches(fromZone)) return DetectedRegion(fromZone, RegionSource.TIME_ZONE)
        val fromLocale = localeCountry?.uppercase()
        if (fromLocale != null && ISO2.matches(fromLocale)) return DetectedRegion(fromLocale, RegionSource.LOCALE)
        return DetectedRegion(FALLBACK, RegionSource.DEFAULT)
    }
}

/**
 * Filter rezultata po regionu (#202): ostaju naslovi koji se u regionu gledaju bez kupovine (flatrate, free, ads).
 * Nepoznata dostupnost (greška TMDB-a ili nije tražena) ne skriva naslov: bolje šum nego prazan ekran zbog mreže.
 */
object RegionFilter {
    fun isStreaming(av: Availability?): Boolean = av == null || av.streaming.isNotEmpty()
}
