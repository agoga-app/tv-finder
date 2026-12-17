package rs.agoga.tvfinder.domain.model

/** Odakle je region (#202): Settings to prikazuje samo za čitanje. */
enum class RegionSource { TIME_ZONE, LOCALE, DEFAULT }

/** [code] je ISO 3166-1 alpha-2 (npr. "RS"), isti kao TMDB `watch/providers` ključ. */
data class DetectedRegion(val code: String, val source: RegionSource)
