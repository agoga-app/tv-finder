package rs.agoga.tvfinder.platform.region

import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.port.RegionPort
import rs.agoga.tvfinder.domain.usecase.RegionDetector
import java.util.Locale
import java.util.TimeZone

/**
 * Region TV-a sa uređaja (#202): android.icu.util.TimeZone.getRegion(id zone), pa Locale.country, pa RS.
 * Bez dozvola i bez mreže. Računa se jednom po procesu (zona se na TV-u retko menja); „Check again“ u Settings
 * (priča 5.6) ga računa ponovo.
 */
class RegionAdapter : RegionPort {
    @Volatile private var current: DetectedRegion? = null

    override val region: DetectedRegion
        get() = current ?: detect().also { current = it }

    override fun refresh(): DetectedRegion {
        // Zona se čita iznova: TimeZone.getDefault je keširan u procesu; null vraća sistemsku zonu uređaja.
        TimeZone.setDefault(null)
        return detect().also { current = it }
    }

    private fun detect(): DetectedRegion {
        return RegionDetector.detect(
            timeZoneId = TimeZone.getDefault().id,
            regionOfZone = { id -> android.icu.util.TimeZone.getRegion(id) },
            localeCountry = Locale.getDefault().country,
        )
    }
}
