package rs.agoga.tvfinder.platform.region

import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.usecase.RegionDetector
import java.util.Locale
import java.util.TimeZone

/**
 * Region TV-a sa uređaja (#202): android.icu.util.TimeZone.getRegion(id zone), pa Locale.country, pa RS.
 * Bez dozvola i bez mreže. Računa se jednom po procesu (zona se na TV-u retko menja; restart aplikacije je dovoljan).
 */
class RegionAdapter : RegionPort {
    override val region: DetectedRegion by lazy {
        RegionDetector.detect(
            timeZoneId = TimeZone.getDefault().id,
            regionOfZone = { id -> android.icu.util.TimeZone.getRegion(id) },
            localeCountry = Locale.getDefault().country,
        )
    }
}
