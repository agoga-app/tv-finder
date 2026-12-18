package rs.agoga.tvfinder.domain.port

import kotlinx.coroutines.flow.StateFlow
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState

/**
 * Jedini vlasnik ključeva i njihovog stanja (AD-1). Adapter: `data/keys` (AES-GCM u privatnim
 * SharedPreferences, AES ključ u AndroidKeyStore). Vrednost ključa nikad ne ide u log ni u izuzetak.
 */
interface KeyStorePort {
    fun state(kind: KeyKind): StateFlow<KeyState>

    /** Dešifrovan ključ ili null (Missing ili neuspelo dešifrovanje). Samo za mrežne adaptere. */
    suspend fun read(kind: KeyKind): String?

    /** Čuva ključ (trim); stanje postaje Saved. */
    suspend fun save(kind: KeyKind, value: String)

    suspend fun remove(kind: KeyKind)

    /** Zove ga samo adapter koji je dobio 401/403 za taj ključ. */
    suspend fun markRejected(kind: KeyKind)

    /** Uspešan „Check“ (5.6, Recenzent N2): sačuvan ključ više nije Rejected. Podrazumevano ništa (lažnjaci). */
    suspend fun clearRejected(kind: KeyKind) {}
}
