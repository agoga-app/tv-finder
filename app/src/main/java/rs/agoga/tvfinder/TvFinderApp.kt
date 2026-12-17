package rs.agoga.tvfinder

import android.app.Application
import rs.agoga.tvfinder.di.AppContainer

/** Drži [AppContainer] za život procesa (spine, di/). */
class TvFinderApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
