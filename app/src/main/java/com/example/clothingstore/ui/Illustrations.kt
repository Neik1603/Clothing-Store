package com.example.clothingstore.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.LayerDrawable
import androidx.core.content.ContextCompat
import com.example.clothingstore.R
import com.example.clothingstore.data.Product

/**
 * Ảnh minh họa quần áo vẽ bằng vector: tự chọn hình theo loại/tên sản phẩm
 * và tô màu theo ô "Màu sắc", dùng khi sản phẩm chưa có ảnh chụp.
 */
object Illustrations {

    enum class Kind(val body: Int, val detail: Int) {
        TSHIRT(R.drawable.ill_tshirt_body, R.drawable.ill_tshirt_detail),
        SHIRT(R.drawable.ill_shirt_body, R.drawable.ill_shirt_detail),
        POLO(R.drawable.ill_polo_body, R.drawable.ill_polo_detail),
        JACKET(R.drawable.ill_jacket_body, R.drawable.ill_jacket_detail),
        CARDIGAN(R.drawable.ill_cardigan_body, R.drawable.ill_cardigan_detail),
        PANTS(R.drawable.ill_pants_body, R.drawable.ill_pants_detail),
        DRESS(R.drawable.ill_dress_body, R.drawable.ill_dress_detail)
    }

    private val RULES: List<Pair<Regex, Kind>> = listOf(
        Regex("\\b(cardigan|len|sweater)\\b") to Kind.CARDIGAN,
        Regex("\\b(khoac|bomber|jacket|hoodie|blazer|vest)\\b") to Kind.JACKET,
        Regex("\\bpolo\\b") to Kind.POLO,
        Regex("\\b(so mi|somi|shirt)\\b") to Kind.SHIRT,
        Regex("\\b(vay|dam|dress|skirt)\\b") to Kind.DRESS,
        Regex("\\b(quan|jean|jeans|short|shorts|pants|trouser|kaki)\\b") to Kind.PANTS,
        Regex("\\b(ao|thun|tee|phong|tshirt)\\b") to Kind.TSHIRT
    )

    // Khóa dài được thử trước để "xanh duong" thắng "xanh"
    private val COLORS: List<Pair<String, Int>> = listOf(
        "xanh reu" to 0xFF6B7F4E, "xanh duong" to 0xFF3F7FD0, "xanh dam" to 0xFF1F3A6B,
        "xanh navy" to 0xFF1F3A6B, "xanh la" to 0xFF3FA35B, "xanh ngoc" to 0xFF2BB5A8,
        "xanh den" to 0xFF1E2A3A, "xam tro" to 0xFF8A8D8F, "xam dam" to 0xFF5C6063,
        "xam nhat" to 0xFFC4C7C9, "nau sua" to 0xFFC9A98A, "nau" to 0xFF7A5238,
        "xanh" to 0xFF3F7FD0, "den" to 0xFF2B2B2B, "trang" to 0xFFF5F5F5,
        "xam" to 0xFF9E9E9E, "do" to 0xFFD94646, "vang" to 0xFFF2C230,
        "hong" to 0xFFF2A0B8, "tim" to 0xFF8E5BB5, "be" to 0xFFE3D3B8,
        "kem" to 0xFFF0E6CF, "cam" to 0xFFF28C38, "kaki" to 0xFFB5A27A,
        "bo" to 0xFFB5C26A, "ghi" to 0xFFB0B3B5,
        "black" to 0xFF2B2B2B, "white" to 0xFFF5F5F5, "red" to 0xFFD94646,
        "blue" to 0xFF3F7FD0, "green" to 0xFF3FA35B, "pink" to 0xFFF2A0B8,
        "yellow" to 0xFFF2C230, "gray" to 0xFF9E9E9E, "grey" to 0xFF9E9E9E
    ).sortedByDescending { it.first.length }.map { it.first to it.second.toInt() }

    private val DEFAULT_COLOR = 0xFF90A4AE.toInt()

    fun kindOf(category: String, name: String): Kind? {
        val text = "$category $name".normalizeVi()
        return RULES.firstOrNull { it.first.containsMatchIn(text) }?.second
    }

    fun colorOf(colorName: String): Int {
        val key = colorName.normalizeVi()
        if (key.isEmpty()) return DEFAULT_COLOR
        val padded = " $key "
        return COLORS.firstOrNull { padded.contains(" ${it.first} ") }?.second
            ?: COLORS.firstOrNull { it.first.length >= 4 && key.contains(it.first) }?.second
            ?: DEFAULT_COLOR
    }

    private fun isDark(color: Int): Boolean {
        val lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)
        return lum < 90
    }

    /** Trả về ảnh minh họa cho sản phẩm, hoặc null nếu không nhận ra loại. */
    fun drawableFor(context: Context, p: Product): Drawable? = drawableFor(context, p.category, p.name, p.color)

    fun drawableFor(context: Context, category: String, name: String, colorName: String): Drawable? {
        val kind = kindOf(category, name) ?: return null
        val fabric = colorOf(colorName)
        val body = ContextCompat.getDrawable(context, kind.body)?.mutate() ?: return null
        val detail = ContextCompat.getDrawable(context, kind.detail)?.mutate() ?: return null
        body.setTint(fabric)
        // Vải tối thì nét chi tiết đổi sang trắng để vẫn nhìn rõ
        detail.setTint(if (isDark(fabric)) Color.WHITE else Color.BLACK)
        return LayerDrawable(arrayOf(body, detail))
    }
}
