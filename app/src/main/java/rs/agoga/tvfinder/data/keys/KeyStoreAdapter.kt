package rs.agoga.tvfinder.data.keys

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import rs.agoga.tvfinder.domain.model.KeyKind
import rs.agoga.tvfinder.domain.model.KeyState
import rs.agoga.tvfinder.domain.port.KeyStorePort
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AD-1: AES-GCM šifrat u privatnim SharedPreferences, AES ključ u AndroidKeyStore (neizvoziv).
 * Neuspelo dešifrovanje = Missing. Vrednost ključa se nikad ne loguje i ne ide u izuzetak.
 */
class KeyStoreAdapter(
    context: Context,
    private val io: CoroutineDispatcher = Dispatchers.IO,
) : KeyStorePort {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val states: Map<KeyKind, MutableStateFlow<KeyState>> =
        KeyKind.entries.associateWith { MutableStateFlow(initialState(it)) }

    override fun state(kind: KeyKind): StateFlow<KeyState> = states.getValue(kind).asStateFlow()

    override suspend fun read(kind: KeyKind): String? = withContext(io) { decrypt(kind) }

    override suspend fun save(kind: KeyKind, value: String) = withContext(io) {
        val clean = value.trim()
        if (clean.isEmpty()) {
            removeNow(kind)
            return@withContext
        }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ct = cipher.doFinal(clean.toByteArray(Charsets.UTF_8))
        val blob = b64(cipher.iv) + ":" + b64(ct)
        prefs.edit().putString(slot(kind), blob).remove(rejectedSlot(kind)).commit()
        states.getValue(kind).value = KeyState.Saved(clean.takeLast(4))
    }

    override suspend fun remove(kind: KeyKind) = withContext(io) { removeNow(kind) }

    override suspend fun markRejected(kind: KeyKind) = withContext(io) {
        val key = decrypt(kind) ?: return@withContext
        prefs.edit().putBoolean(rejectedSlot(kind), true).commit()
        states.getValue(kind).value = KeyState.Rejected(key.takeLast(4))
    }

    override suspend fun clearRejected(kind: KeyKind) = withContext(io) {
        val key = decrypt(kind) ?: return@withContext
        prefs.edit().remove(rejectedSlot(kind)).commit()
        states.getValue(kind).value = KeyState.Saved(key.takeLast(4))
    }

    private fun removeNow(kind: KeyKind) {
        prefs.edit().remove(slot(kind)).remove(rejectedSlot(kind)).commit()
        states.getValue(kind).value = KeyState.Missing
    }

    private fun initialState(kind: KeyKind): KeyState {
        val key = decrypt(kind) ?: return KeyState.Missing
        return if (prefs.getBoolean(rejectedSlot(kind), false)) KeyState.Rejected(key.takeLast(4))
        else KeyState.Saved(key.takeLast(4))
    }

    private fun decrypt(kind: KeyKind): String? = try {
        val blob = prefs.getString(slot(kind), null)
        if (blob == null) {
            null
        } else {
            val (iv, ct) = blob.split(":", limit = 2).map { Base64.decode(it, Base64.NO_WRAP) }
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }
    } catch (_: Exception) {
        // Namerno bez poruke izuzetka: ne sme da nosi ni deo podataka (AD-1).
        null
    }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        gen.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return gen.generateKey()
    }

    private fun b64(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun slot(kind: KeyKind) = "enc_" + kind.name.lowercase()
    private fun rejectedSlot(kind: KeyKind) = "rejected_" + kind.name.lowercase()

    private companion object {
        const val PREFS = "tvfinder_keys"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "tvfinder_keys_aes"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
