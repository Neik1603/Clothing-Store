package com.example.clothingstore.ui

import android.content.Context
import android.content.Intent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.clothingstore.HomeActivity
import com.example.clothingstore.R

/**
 * Đưa logo app ra màn hình chính điện thoại.
 * Android bắt buộc người dùng xác nhận nên app chỉ hỏi một lần khi mở lần đầu.
 */
object ShortcutHelper {

    private const val PREFS = "shortcut"
    private const val KEY_ASKED = "asked"

    fun offerPin(activity: AppCompatActivity) {
        val prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ASKED, false)) return
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(activity)) return
        prefs.edit().putBoolean(KEY_ASKED, true).apply()

        AlertDialog.Builder(activity)
            .setTitle("Thêm logo ra màn hình chính?")
            .setMessage("Tạo lối tắt ${activity.getString(R.string.app_name)} ngay trên màn hình chính điện thoại để mở app nhanh hơn.")
            .setPositiveButton("Thêm") { _, _ -> pin(activity) }
            .setNegativeButton("Để sau", null)
            .show()
    }

    fun pin(context: Context) {
        val intent = Intent(context, HomeActivity::class.java).setAction(Intent.ACTION_MAIN)
        val info = ShortcutInfoCompat.Builder(context, "open_app")
            .setShortLabel(context.getString(R.string.app_name))
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(intent)
            .build()
        ShortcutManagerCompat.requestPinShortcut(context, info, null)
    }
}
