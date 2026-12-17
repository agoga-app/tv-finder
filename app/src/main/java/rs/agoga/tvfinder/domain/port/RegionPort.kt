package rs.agoga.tvfinder.domain.port

import rs.agoga.tvfinder.domain.model.DetectedRegion

/**
 * Zemlja u kojoj je TV (#202): određuje se na uređaju, bez geo-IP servisa i bez unosa u Settings.
 * Adapter `platform/region`; logika izbora je [rs.agoga.tvfinder.domain.usecase.RegionDetector].
 */
interface RegionPort {
    val region: DetectedRegion
}
