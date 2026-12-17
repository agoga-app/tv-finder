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
import rs.agoga.tvfinder.domain.usecase.PlanTrace

/**
 * AD-7. TitleLink: ACTION_VIEW sa paketom usluge (+ extras); ActivityNotFound/Security -> NeedsHome.
 * Home: ako plan ima searchUri (Max, #200 item 6), prvo VIEW ka ekranu pretrage sa paketom usluge; inače ili
 * ako to ne prođe: getLeanbackLaunchIntentForPackage, pa getLaunchIntentForPackage. Nema paketa -> ServiceUnavailable.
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
        PlanTrace.log("launch ${plan.serviceId}: ${if (plan is LaunchPlan.TitleLink) "TitleLink ${plan.uri}" else "Home"}")
        return when (plan) {
            is LaunchPlan.TitleLink -> {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(plan.uri))
                    .setPackage(pkg)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                plan.extras.forEach { (k, v) -> intent.putExtra(k, v) }
                try {
                    ctx.startActivity(intent)
                    PlanTrace.log("launch ${plan.serviceId}: VIEW poslat")
                    LaunchOutcome.OpenedTitle
                } catch (_: ActivityNotFoundException) {
                    PlanTrace.log("launch ${plan.serviceId}: VIEW ActivityNotFoundException -> NeedsHome")
                    LaunchOutcome.NeedsHome
                } catch (_: SecurityException) {
                    PlanTrace.log("launch ${plan.serviceId}: VIEW SecurityException -> NeedsHome")
                    LaunchOutcome.NeedsHome
                }
            }
            is LaunchPlan.Home -> plan.searchUri?.let { uri -> openSearch(pkg, uri) } ?: try {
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

    /** VIEW ka ekranu pretrage usluge; null kad aplikacija ne primi adresu (tada ide početni ekran). */
    private fun openSearch(pkg: String, uri: String): LaunchOutcome? {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            ctx.startActivity(intent)
            LaunchOutcome.OpenedHome
        } catch (_: ActivityNotFoundException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }
}
