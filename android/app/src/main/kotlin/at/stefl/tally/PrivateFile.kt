package at.stefl.tally

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.ProviderException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts what is written. */
interface Vault {
    fun seal(data: ByteArray): ByteArray

    fun open(data: ByteArray): ByteArray
}

/**
 * A file on this phone only: encrypted, and never in a backup (res/xml/data_extraction_rules.xml).
 */
class PrivateFile(
    private val file: File,
    private val vault: Vault = KeystoreVault,
    private val executor: Executor = writer,
) {
    /**
     * Null when there is no file, or none that can be understood. Throws while the key can't be
     * used, such as on a locked phone: then nothing may be written over the file.
     */
    @Throws(IOException::class, GeneralSecurityException::class)
    fun read(): String? {
        if (!file.exists()) return null
        return try {
            vault.open(file.readBytes()).decodeToString()
        } catch (_: AEADBadTagException) {
            null
        } catch (_: KeyPermanentlyInvalidatedException) {
            null
        }
    }

    /** What is in memory still works when this fails. */
    fun write(text: String) = executor.execute {
        try {
            val next = File(file.path + ".new")
            next.writeBytes(vault.seal(text.encodeToByteArray()))
            if (!next.renameTo(file)) next.delete()
        } catch (_: IOException) {} catch (_: GeneralSecurityException) {}
    }

    fun delete() = executor.execute { file.delete() }

    private companion object {
        val writer: Executor = Executors.newSingleThreadExecutor()
    }
}

/**
 * Encrypts with a key that never leaves the secure hardware. From Android 15 on, the key works only
 * while the phone is unlocked. Before, some phones refuse such a key after an unlock by face.
 */
object KeystoreVault : Vault {
    private const val NAME = "files"
    private const val STORE = "AndroidKeyStore"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128

    override fun seal(data: ByteArray): ByteArray = checked {
        val cipher = cipher()
        cipher.init(Cipher.ENCRYPT_MODE, key())
        cipher.iv + cipher.doFinal(data)
    }

    override fun open(data: ByteArray): ByteArray = checked {
        if (data.size < IV_SIZE) throw AEADBadTagException()
        val cipher = cipher()
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, data, 0, IV_SIZE))
        cipher.doFinal(data, IV_SIZE, data.size - IV_SIZE)
    }

    /** Trouble in the secure hardware comes as an unchecked exception. */
    private fun checked(action: () -> ByteArray): ByteArray =
        try {
            action()
        } catch (e: ProviderException) {
            throw GeneralSecurityException(e)
        }

    private fun cipher() = Cipher.getInstance("AES/GCM/NoPadding")

    @Synchronized
    private fun key(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(NAME, null) as? SecretKey)?.let {
            return it
        }
        val purposes = KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        val spec =
            KeyGenParameterSpec.Builder(NAME, purposes)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
        if (Build.VERSION.SDK_INT >= 35) spec.setUnlockedDeviceRequired(true)
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE)
        generator.init(spec.build())
        return generator.generateKey()
    }
}
