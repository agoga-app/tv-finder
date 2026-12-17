package rs.agoga.tvfinder.platform.packages

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.model.ServiceId
import rs.agoga.tvfinder.domain.port.InstalledAppsPort

/** AD-8: paket iz kataloga postoji i ima leanback ili običnu launch nameru. Bez QUERY_ALL_PACKAGES. */
class InstalledAppsAdapter(context: Context) : InstalledAppsPort {
    private val pm: PackageManager = context.applicationContext.packageManager

    private val _installed = MutableStateFlow(scan())
    override val installed: StateFlow<Set<ServiceId>> = _installed.asStateFlow()

    override fun refresh() {
        _installed.value = scan()
    }

    fun isLaunchable(service: ServiceId): Boolean {
        val pkg = ServiceCatalog[service].androidPackage
        return try {
            pm.getPackageInfo(pkg, 0)
            (pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)) != null
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun scan(): Set<ServiceId> = ServiceCatalog.all.map { it.id }.filter { isLaunchable(it) }.toSet()
}
