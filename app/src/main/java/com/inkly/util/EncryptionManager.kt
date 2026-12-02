package com.inkly.util

import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 单篇加密：主密码 -> PBKDF2 -> AES-256-GCM。
 * 只在本机保存 salt 与验证串，密码本身不落盘。
 */
class EncryptionManager(context: Context) {

    private val prefs = context.getSharedPreferences("inkly_crypto", Context.MODE_PRIVATE)

    fun hasPassword(): Boolean = prefs.contains(KEY_SALT) && prefs.contains(KEY_VERIFIER)

    /** 设置或重置主密码，返回是否成功。 */
    fun setupPassword(password: String): Boolean = runCatching {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(password, salt)
        val verifier = encrypt(key, VERIFY_TEXT)
        prefs.edit()
            .putString(KEY_SALT, b64(salt))
            .putString(KEY_VERIFIER, verifier)
            .apply()
        true
    }.getOrDefault(false)

    /** 校验密码，成功返回派生密钥。 */
    fun unlock(password: String): ByteArray? = runCatching {
        val salt = prefs.getString(KEY_SALT, null)?.let { unb64(it) } ?: return null
        val verifier = prefs.getString(KEY_VERIFIER, null) ?: return null
        val key = deriveKey(password, salt)
        if (decrypt(key, verifier) == VERIFY_TEXT) key else null
    }.getOrNull()

    fun encrypt(key: ByteArray, plain: String): String {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val ct = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return b64(iv + ct)
    }

    fun decrypt(key: ByteArray, payload: String): String {
        val bytes = unb64(payload)
        val iv = bytes.copyOfRange(0, 12)
        val ct = bytes.copyOfRange(12, bytes.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }

    private fun deriveKey(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    private fun b64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)
    private fun unb64(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)

    companion object {
        private const val KEY_SALT = "salt"
        private const val KEY_VERIFIER = "verifier"
        private const val VERIFY_TEXT = "inkly-verify"
    }
}
