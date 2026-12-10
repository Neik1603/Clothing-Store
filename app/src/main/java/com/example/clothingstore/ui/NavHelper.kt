package com.example.clothingstore.ui

import android.content.Intent
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.example.clothingstore.CustomersActivity
import com.example.clothingstore.HomeActivity
import com.example.clothingstore.LoginActivity
import com.example.clothingstore.MainActivity
import com.example.clothingstore.R
import com.example.clothingstore.SalesActivity
import com.example.clothingstore.StatsActivity
import com.example.clothingstore.data.SessionManager
import com.example.clothingstore.databinding.LayoutHeaderBinding
import com.google.android.material.bottomnavigation.BottomNavigationView

/** Thanh điều hướng dưới và phần đầu trang dùng chung cho các màn hình. */
object NavHelper {

    /**
     * Trang chủ là màn gốc. Bấm tab "Trang chủ" thì quay về menu chính; bấm tab khác thì mở màn đó
     * và đóng màn hiện tại, nên nút Back luôn đưa người dùng về Trang chủ.
     */
    fun setup(activity: AppCompatActivity, nav: BottomNavigationView, current: Int) {
        nav.selectedItemId = current
        nav.setOnItemSelectedListener { item ->
            if (item.itemId == current) return@setOnItemSelectedListener true
            val intent = when (item.itemId) {
                R.id.nav_home -> Intent(activity, HomeActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                R.id.nav_products -> Intent(activity, MainActivity::class.java)
                R.id.nav_sales -> Intent(activity, SalesActivity::class.java)
                R.id.nav_customers -> Intent(activity, CustomersActivity::class.java)
                else -> Intent(activity, StatsActivity::class.java)
            }
            activity.startActivity(intent)
            activity.finish()
            false
        }
    }

    fun bindHeader(activity: AppCompatActivity, header: LayoutHeaderBinding, title: String) {
        header.tvTitle.text = title
        header.tvSubtitle.text = SessionManager(activity).displayName()
        header.btnLogout.setOnClickListener { confirmLogout(activity) }
    }

    fun confirmLogout(activity: AppCompatActivity) {
        AlertDialog.Builder(activity)
            .setTitle("Đăng xuất")
            .setMessage("Bạn có chắc muốn đăng xuất?")
            .setPositiveButton("Đăng xuất") { _, _ ->
                SessionManager(activity).logout()
                activity.startActivity(
                    Intent(activity, LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }
            .setNegativeButton("Hủy", null)
            .show()
    }
}
