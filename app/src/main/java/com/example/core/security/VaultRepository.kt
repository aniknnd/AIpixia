package com.example.core.security

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.core.database.VaultDao
import com.example.core.database.VaultItemEntity
import com.example.core.media.MediaStoreRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

class VaultRepository(
    private val context: Context,
    private val vaultDao: VaultDao,
    private val mediaStoreRepository: MediaStoreRepository,
) {
    private val prefs = context.getSharedPreferences("folio_vault_auth", Context.MODE_PRIVATE)

    val vaultItems: Flow<List<VaultItemEntity>> = vaultDao.observeAll()

    private val vaultDir: File
        get() = File(context.filesDir, "vault").apply {
            if (!exists()) mkdirs()
            val noMedia = File(this, ".nomedia")
            if (!noMedia.exists()) noMedia.createNewFile()
        }

    fun hasPin(): Boolean =
        !prefs.getString(KEY_PIN_HASH, null).isNullOrEmpty() &&
            !prefs.getString(KEY_PIN_SALT, null).isNullOrEmpty()

    fun setPin(pin: String): Boolean {
        if (pin.length !in 4..8 || !pin.all { it.isDigit() }) return false
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = hashPin(pin, salt)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, hash)
            .apply()
        return true
    }

    fun verifyPin(pin: String): Boolean {
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val storedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidate = hashPin(pin, salt)
        return MessageDigest.isEqual(candidate.toByteArray(), storedHash.toByteArray())
    }

    private fun hashPin(pin: String, salt: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        var bytes = digest.digest(pin.toByteArray(Charsets.UTF_8))
        // Iterative stretching for stronger offline PIN protection
        repeat(4096) {
            digest.reset()
            digest.update(salt)
            bytes = digest.digest(bytes)
        }
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String = "Unlock Private Vault",
        subtitle: String = "Confirm your identity to view private media",
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        onError(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    onError("Authentication not recognized. Try again.")
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setNegativeButtonText("Use PIN")
            .build()
        prompt.authenticate(info)
    }

    suspend fun importFromUri(uri: Uri): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val isVideo = mime.startsWith("video/")
            var name = "private_${System.currentTimeMillis()}.${if (isVideo) "mp4" else "jpg"}"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) name = c.getString(idx) ?: name
                }
            }
            val safeName = "vlt_${System.currentTimeMillis()}_${name.replace(Regex("[^a-zA-Z0-9._-]"), "_")}"
            val outFile = File(vaultDir, safeName)
            resolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { out -> input.copyTo(out) }
            } ?: error("Unable to read selected media.")

            val entity = VaultItemEntity(
                fileName = safeName,
                storedPath = outFile.absolutePath,
                originalName = name,
                mimeType = mime,
                isVideo = isVideo,
                sizeBytes = outFile.length(),
            )
            val id = vaultDao.insert(entity)
            entity.copy(id = id)
        }
    }

    suspend fun restoreToGallery(item: VaultItemEntity): Result<Uri> = withContext(Dispatchers.IO) {
        val file = File(item.storedPath)
        if (!file.exists()) return@withContext Result.failure(IllegalStateException("Vault file missing."))
        val result = if (item.isVideo) {
            mediaStoreRepository.copyFileToVideoGallery(
                sourceFile = file,
                displayName = item.originalName,
                mimeType = item.mimeType,
                relativeSubfolder = "Alpixia/Restored"
            )
        } else {
            mediaStoreRepository.saveImageToGallery(
                displayName = item.originalName,
                mimeType = item.mimeType,
                relativeSubfolder = "Alpixia/Restored"
            ) { out ->
                file.inputStream().use { it.copyTo(out) }
            }
        }
        result
    }

    suspend fun secureDelete(item: VaultItemEntity): Unit = withContext(Dispatchers.IO) {
        val file = File(item.storedPath)
        if (file.exists()) {
            // Overwrite file contents before deletion for hygiene
            runCatching {
                val len = file.length()
                if (len > 0 && len < 64L * 1024L * 1024L) {
                    val zeros = ByteArray(8192)
                    file.outputStream().use { out ->
                        var remaining = len
                        while (remaining > 0) {
                            val chunk = minOf(remaining, zeros.size.toLong()).toInt()
                            out.write(zeros, 0, chunk)
                            remaining -= chunk
                        }
                        out.flush()
                    }
                }
            }
            file.delete()
        }
        vaultDao.deleteById(item.id)
    }

    companion object {
        private const val KEY_PIN_SALT = "pin_salt_b64"
        private const val KEY_PIN_HASH = "pin_hash_b64"
    }
}
