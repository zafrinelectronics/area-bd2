package com.example.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Telegram transport for password-encrypted Apple Area Shop backup files.
 * Bot credentials and the backup password are encrypted with an Android Keystore key.
 */
object TelegramBackupManager {
    private const val TAG = "TelegramBackup"
    private const val PREFS = "telegram_backup_secure"
    private const val KEY_ALIAS = "apple_area_telegram_credentials_v1"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val client by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    data class Credentials(val botToken: String, val chatId: String, val backupPassword: String)

    fun saveCredentials(context: Context, token: String, chatId: String, password: String) {
        require(token.isNotBlank()) { "Enter the Telegram Bot Token." }
        require(password.length >= 8) { "Backup password must contain at least 8 characters." }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("token", encryptText(token.trim()))
            .putString("chat_id", encryptText(chatId.trim()))
            .putString("password", encryptText(password))
            .apply()
    }

    fun loadCredentials(context: Context): Credentials {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Credentials(
            botToken = decryptText(prefs.getString("token", null)),
            chatId = decryptText(prefs.getString("chat_id", null)),
            backupPassword = decryptText(prefs.getString("password", null))
        )
    }

    fun clearCredentials(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun isConfigured(context: Context): Boolean {
        val credentials = loadCredentials(context)
        return credentials.botToken.isNotBlank() &&
            credentials.chatId.isNotBlank() &&
            credentials.backupPassword.length >= 8
    }

    suspend fun testBot(token: String): Result<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.telegram.org/bot${token.trim()}/getMe")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!response.isSuccessful || !json.optBoolean("ok")) {
                    throw IllegalStateException(json.optString("description", "Telegram bot validation failed (HTTP ${response.code})."))
                }
                json.optJSONObject("result")?.optString("username").orEmpty().ifBlank { "Telegram bot connected." }
            }
        }
    }

    /** Detects the private chat ID after the user has pressed Start and sent /start to the bot. */
    suspend fun detectChatId(token: String): Result<String> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val request = Request.Builder()
                .url("https://api.telegram.org/bot${token.trim()}/getUpdates")
                .get()
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                if (!response.isSuccessful || !json.optBoolean("ok")) {
                    throw IllegalStateException(json.optString("description", "Could not read Telegram updates (HTTP ${response.code})."))
                }
                val updates = json.optJSONArray("result")
                var found = ""
                if (updates != null) {
                    for (i in updates.length() - 1 downTo 0) {
                        val update = updates.optJSONObject(i) ?: continue
                        val message = update.optJSONObject("message")
                            ?: update.optJSONObject("channel_post")
                            ?: continue
                        val chat = message.optJSONObject("chat") ?: continue
                        val id = chat.optLong("id", 0L)
                        if (id != 0L && chat.optString("type") == "private") {
                            found = id.toString()
                            break
                        }
                    }
                }
                if (found.isBlank()) throw IllegalStateException("No private chat found. Open your bot, press Start, and send /start, then try again.")
                found
            }
        }
    }

    suspend fun sendEncryptedBackup(context: Context, backupJson: String): Result<String> =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                val credentials = loadCredentials(context)
                require(credentials.botToken.isNotBlank()) { "Telegram Bot Token is not configured." }
                require(credentials.chatId.isNotBlank()) { "Telegram Chat ID is not configured." }
                require(credentials.backupPassword.length >= 8) { "Backup encryption password is not configured." }

                val file = File(context.cacheDir, "apple_area_shop_${System.currentTimeMillis()}.aabackup")
                try {
                    val encrypted = encryptBackup(backupJson.toByteArray(Charsets.UTF_8), credentials.backupPassword)
                    file.writeBytes(encrypted)
                    val requestBody = MultipartBody.Builder()
                        .setType(MultipartBody.FORM)
                        .addFormDataPart("chat_id", credentials.chatId)
                        .addFormDataPart("caption", "Apple Area Shop encrypted backup")
                        .addFormDataPart(
                            "document",
                            file.name,
                            file.asRequestBody("application/octet-stream".toMediaType())
                        )
                        .build()
                    val request = Request.Builder()
                        .url("https://api.telegram.org/bot${credentials.botToken}/sendDocument")
                        .post(requestBody)
                        .build()
                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val json = JSONObject(body)
                        if (!response.isSuccessful || !json.optBoolean("ok")) {
                            throw IllegalStateException(json.optString("description", "Telegram upload failed (HTTP ${response.code})."))
                        }
                        "Encrypted backup sent to Telegram."
                    }
                } finally {
                    file.delete()
                }
            }.onFailure { Log.e(TAG, "Telegram backup upload failed: request was not completed.") }
        }

    fun decryptBackup(context: Context, encrypted: ByteArray): Result<String> = runCatching {
        val password = loadCredentials(context).backupPassword
        require(password.length >= 8) { "Enter the same backup encryption password used on the original device." }
        val magic = "AASB1".toByteArray(Charsets.US_ASCII)
        require(encrypted.size > magic.size + 16 + 12 + 16) { "Backup file is incomplete." }
        require(encrypted.copyOfRange(0, magic.size).contentEquals(magic)) { "This is not an Apple Area Shop Telegram backup." }
        val saltStart = magic.size
        val salt = encrypted.copyOfRange(saltStart, saltStart + 16)
        val iv = encrypted.copyOfRange(saltStart + 16, saltStart + 28)
        val ciphertext = encrypted.copyOfRange(saltStart + 28, encrypted.size)
        val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        spec.clearPassword()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    /** File format: magic + salt + IV + AES-GCM ciphertext. */
    private fun encryptBackup(plain: ByteArray, password: String): ByteArray {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
        val keyBytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded
        spec.clearPassword()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plain)
        return "AASB1".toByteArray(Charsets.US_ASCII) + salt + iv + encrypted
    }

    private fun encryptText(value: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKeystoreKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    private fun decryptText(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return try {
            val bytes = Base64.decode(value, Base64.NO_WRAP)
            val iv = bytes.copyOfRange(0, 12)
            val ciphertext = bytes.copyOfRange(12, bytes.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKeystoreKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Could not decrypt Telegram settings", e)
            ""
        }
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }
}
