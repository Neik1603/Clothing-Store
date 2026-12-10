package com.example.clothingstore.data

import android.content.Context
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class SessionManager(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("session", Context.MODE_PRIVATE)

    fun isLoggedIn() = prefs.getLong("user_id", -1L) != -1L
    fun username(): String = prefs.getString("username", "") ?: ""

    /** Tên hiển thị (tên cửa hàng); chưa đặt thì dùng tên đăng nhập. */
    fun displayName(): String =
        (prefs.getString("display_name", "") ?: "").ifBlank { username() }

    fun login(id: Long, username: String, displayName: String = username) {
        prefs.edit()
            .putLong("user_id", id)
            .putString("username", username)
            .putString("display_name", displayName)
            .apply()
    }

    fun logout() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFIX = "pbkdf2"
        private const val SEP = '$'
        private const val ITERATIONS = 60_000

        /** Băm kiểu cũ (SHA-256 + tên đăng nhập), chỉ còn dùng để nhận ra tài khoản đời đầu. */
        private fun legacyHash(username: String, password: String): String =
            MessageDigest.getInstance("SHA-256")
                .digest("$username:$password".toByteArray())
                .joinToString("") { "%02x".format(it) }

        private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray =
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1")
                .generateSecret(PBEKeySpec(password.toCharArray(), salt, iterations, 256))
                .encoded

        private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
        private fun String.hexToBytes() =
            ByteArray(length / 2) { substring(it * 2, it * 2 + 2).toInt(16).toByte() }

        /** Mật khẩu mới: băm PBKDF2 kèm muối ngẫu nhiên riêng cho từng tài khoản. */
        fun newHash(password: String): String {
            val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
            val hash = pbkdf2(password, salt, ITERATIONS).toHex()
            return listOf(PREFIX, ITERATIONS.toString(), salt.toHex(), hash).joinToString(SEP.toString())
        }

        /** Kiểm tra mật khẩu với chuỗi đã lưu (hỗ trợ cả định dạng cũ). */
        fun verify(username: String, password: String, stored: String): Boolean {
            if (stored.startsWith(PREFIX + SEP)) {
                val parts = stored.split(SEP)
                if (parts.size != 4) return false
                return try {
                    val actual = pbkdf2(password, parts[2].hexToBytes(), parts[1].toInt())
                    MessageDigest.isEqual(actual, parts[3].hexToBytes())
                } catch (e: Exception) {
                    false
                }
            }
            return MessageDigest.isEqual(
                legacyHash(username, password).toByteArray(), stored.toByteArray()
            )
        }

        fun isLegacy(stored: String) = !stored.startsWith(PREFIX + SEP)
    }
}
