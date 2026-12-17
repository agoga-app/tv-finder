package rs.agoga.tvfinder.platform.launcher

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import rs.agoga.tvfinder.domain.model.LaunchOutcome
import rs.agoga.tvfinder.domain.model.LaunchPlan
import rs.agoga.tvfinder.domain.model.ServiceCatalog
import rs.agoga.tvfinder.domain.port.InstalledAppsPort
import rs.agoga.tvfinder.domain.port.LauncherPort

/**
 * AD-7. TitleLink: ACTION_VIEW sa paketom usluge (+ extras); ActivityNotFound/Security -> NeedsHome.
 * Home: getLeanbackLaunchIntentForPackage, pa getLaunchIntentForPackage. Nema paketa -> ServiceUnavailable.
 */
class LauncherAdapter(
    context: Context,
    private val installedApps: InstalledAppsPort,
) : LauncherPort {
    private val ctx = context.applicationContext
    private val pm = ctx.packageManager

    override fun launch(plan: LaunchPlan): LaunchOutcome {
        val pkg = ServiceCatalog[plan.serviceId].androidPackage
        val home = pm.getLeanbackLaunchIntentForPackage(pkg) ?: pm.getLaunchIntentForPackage(pkg)
        if (home == null) {
            installedApps.refresh()
            return LaunchOutcome.ServiceUnavailable
        }
        return when (plan) {
            is LaunchPlan.TitleLink -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(plan.uri))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                plan.extras.forEach { (k, v) -> intent.putExtra(k, v) }
                try {
                    ctx.startActivity(intent)
                    LaunchOutcome.OpenedTitle
                } catch (_: ActivityNotFoundException) {
                    LaunchOutcome.NeedsHome
                } catch (_: SecurityException) {
                    LaunchOutcome.NeedsHome
                }
            }
            is LaunchPlan.Home -> try {
                ctx.startActivity(home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                LaunchOutcome.OpenedHome
            } catch (_: ActivityNotFoundException) {
                installedApps.refresh()
                LaunchOutcome.ServiceUnavailable
            } catch (_: SecurityException) {
                installedApps.refresh()
                LaunchOutcome.ServiceUnavailable
            }
        }
    }
}
