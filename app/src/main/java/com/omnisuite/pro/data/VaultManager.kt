package com.omnisuite.pro.data

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.omnisuite.pro.model.FileCategory
import com.omnisuite.pro.model.OmniFileItem
import com.omnisuite.pro.model.VaultEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.KeyStore
import java.security.MessageDigest
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.CipherOutputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object BiometricAuthHelper {

    fun isBiometricAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val bm = context.getSystemService(BiometricManager::class.java)
                val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    bm.canAuthenticate(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    bm.canAuthenticate()
                }
                status == BiometricManager.BIOMETRIC_SUCCESS
            } else {
                true
            }
        }.getOrDefault(false)
    }

    fun authenticate(
        activity: Activity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Thiết bị không hỗ trợ sinh trắc học")
            return
        }
        runCatching {
            val builder = BiometricPrompt.Builder(activity)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                builder.setNegativeButton("Dùng mã PIN", activity.mainExecutor) { _, _ ->
                    onError("Chuyển sang mã PIN")
                }
            }

            builder.build().authenticate(
                CancellationSignal(),
                activity.mainExecutor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty().ifBlank { "Đã hủy xác thực" })
                    }

                    override fun onAuthenticationFailed() {
                        onError("Vân tay/khuôn mặt không khớp")
                    }
                }
            )
        }.onFailure {
            onError(it.message ?: "Không thể khởi chạy sinh trắc học")
        }
    }
}

/**
 * Kho bảo mật AES-256-GCM dùng AndroidKeyStore + PIN SHA-256 + Sinh trắc học.
 */
class VaultManager(private val context: Context) {

    companion object {
        private const val KEY_ALIAS = "omnisuite_pro_vault_aes256_gcm"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }

    private val prefs = context.getSharedPreferences("omnisuite_vault_prefs", Context.MODE_PRIVATE)
    private val vaultDir: File get() = File(context.filesDir, "encrypted_vault").apply { mkdirs() }
    private val previewDir: File get() = File(context.cacheDir, "vault_preview").apply { mkdirs() }

    fun hasPinConfigured(): Boolean = !prefs.getString("vault_pin_hash", null).isNullOrBlank()

    fun setPin(pin: String) {
        prefs.edit().putString("vault_pin_hash", sha256("omni_salt_$pin")).apply()
    }

    fun verifyPin(pin: String): Boolean {
        val stored = prefs.getString("vault_pin_hash", null) ?: return false
        return stored == sha256("omni_salt_$pin")
    }

    private fun sha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    private fun getOrCreateMasterKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun listEntries(): List<VaultEntry> {
        val raw = prefs.getString("vault_index_json", "[]") ?: "[]"
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val encName = o.optString("encryptedFileName")
                    if (!File(vaultDir, encName).exists()) continue
                    add(
                        VaultEntry(
                            id = o.optString("id"),
                            originalName = o.optString("originalName"),
                            originalPath = o.optString("originalPath"),
                            category = runCatching { FileCategory.valueOf(o.optString("category")) }.getOrDefault(FileCategory.OTHER),
                            extension = o.optString("extension"),
                            sizeBytes = o.optLong("sizeBytes"),
                            encryptedFileName = encName,
                            ivBase64 = o.optString("ivBase64"),
                            lockedAt = o.optLong("lockedAt")
                        )
                    )
                }
            }.sortedByDescending { it.lockedAt }
        }.getOrDefault(emptyList())
    }

    private fun saveEntries(entries: List<VaultEntry>) {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("originalName", e.originalName)
                    put("originalPath", e.originalPath)
                    put("category", e.category.name)
                    put("extension", e.extension)
                    put("sizeBytes", e.sizeBytes)
                    put("encryptedFileName", e.encryptedFileName)
                    put("ivBase64", e.ivBase64)
                    put("lockedAt", e.lockedAt)
                }
            )
        }
        prefs.edit().putString("vault_index_json", arr.toString()).apply()
    }

    suspend fun lockFile(item: OmniFileItem, sourceFile: File, deleteOriginal: Boolean = false): Result<VaultEntry> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = UUID.randomUUID().toString()
                val encFileName = "$id.omni_vault"
                val encFile = File(vaultDir, encFileName)

                val cipher = Cipher.getInstance(TRANSFORMATION)
                cipher.init(Cipher.ENCRYPT_MODE, getOrCreateMasterKey())
                val ivBase64 = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)

                FileInputStream(sourceFile).use { input ->
                    CipherOutputStream(FileOutputStream(encFile), cipher).use { cos ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            cos.write(buffer, 0, read)
                        }
                    }
                }

                if (deleteOriginal && sourceFile.exists()) {
                    sourceFile.delete()
                }

                val entry = VaultEntry(
                    id = id,
                    originalName = item.name,
                    originalPath = item.path,
                    category = item.category,
                    extension = item.extension,
                    sizeBytes = sourceFile.length(),
                    encryptedFileName = encFileName,
                    ivBase64 = ivBase64,
                    lockedAt = System.currentTimeMillis()
                )
                val updated = listEntries().toMutableList().apply { add(0, entry) }
                saveEntries(updated)
                entry
            }
        }

    suspend fun decryptToPreview(entry: VaultEntry): Result<OmniFileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val encFile = File(vaultDir, entry.encryptedFileName)
            require(encFile.exists()) { "Không tìm thấy dữ liệu mã hóa" }
            val iv = Base64.decode(entry.ivBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateMasterKey(), GCMParameterSpec(GCM_TAG_BITS, iv))

            val safeName = entry.originalName.replace(Regex("[^a-zA-Z0-9._\\-\\p{L} ]"), "_")
            val outFile = File(previewDir, "${entry.id}_$safeName")

            CipherInputStream(FileInputStream(encFile), cipher).use { cis ->
                FileOutputStream(outFile).use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = cis.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
            }

            OmniFileItem(
                id = outFile.absolutePath,
                name = entry.originalName,
                path = outFile.absolutePath,
                extension = entry.extension,
                mimeType = "*/*",
                sizeBytes = outFile.length(),
                lastModified = entry.lockedAt,
                category = entry.category,
                isVaultTemp = true
            )
        }
    }

    suspend fun restoreEntry(entry: VaultEntry, targetDir: File): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val preview = decryptToPreview(entry).getOrThrow()
            targetDir.mkdirs()
            val outFile = File(targetDir, entry.originalName)
            File(preview.path).copyTo(outFile, overwrite = true)
            File(preview.path).delete()
            deleteEntry(entry)
            outFile
        }
    }

    fun deleteEntry(entry: VaultEntry) {
        File(vaultDir, entry.encryptedFileName).delete()
        val updated = listEntries().filterNot { it.id == entry.id }
        saveEntries(updated)
    }

    fun clearPreviewCache() {
        runCatching {
            previewDir.listFiles()?.forEach { it.delete() }
        }
    }
}
