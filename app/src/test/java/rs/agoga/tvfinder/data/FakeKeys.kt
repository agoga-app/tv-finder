package rs.agoga.tvfinder.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.model.DetectedRegion
import rs.agoga.tvfinder.domain.model.RegionSource
import rs.agoga.tvfinder.domain.port.KeyStorePort
import rs.agoga.tvfinder.domain.port.RegionPort

/** Lažni ključevi: očigledno lažni stringovi (NOTREAL), ne liče na prave. */
class FakeKeys(vararg saved: Pair<KeyKind, String>) : KeyStorePort {
    private val values = saved.toMap().toMutableMap()
    val states = KeyKind.entries.associateWith {
        MutableStateFlow<KeyState>(values[it]?.let { v -> KeyState.Saved(v.takeLast(4)) } ?: KeyState.Missing)
    }
    override fun state(kind: KeyKind): StateFlow<KeyState> = states.getValue(kind)
    override suspend fun read(kind: KeyKind): String? = values[kind]
    override suspend fun save(kind: KeyKind, value: String) { values[kind] = value }
    override suspend fun remove(kind: KeyKind) { values.remove(kind) }
    override suspend fun clearRejected(kind: KeyKind) {
        values[kind]?.let { states.getValue(kind).value = KeyState.Saved(it.takeLast(4)) }
    }
    override suspend fun markRejected(kind: KeyKind) {
        states.getValue(kind).value = KeyState.Rejected(values[kind].orEmpty().takeLast(4))
    }
}

/** Region za testove adaptera (#202). */
class FixedRegion(code: String) : RegionPort {
    override val region = DetectedRegion(code, RegionSource.TIME_ZONE)
}
