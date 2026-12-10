package com.example.clothingstore

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.lifecycle.switchMap
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.SessionManager
import com.example.clothingstore.databinding.ActivityHomeBinding
import com.example.clothingstore.databinding.ItemHomeRowBinding
import com.example.clothingstore.ui.LOW_STOCK
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.NavHelper
import com.example.clothingstore.ui.ShortcutHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class HomeActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHomeBinding
    private val dayStart = MutableLiveData<Long>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val session = SessionManager(this)
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Header vẽ tràn lên dưới thanh trạng thái, chữ trạng thái màu sáng
        WindowCompat.getInsetsController(window, binding.root).isAppearanceLightStatusBars = false
        val dp = resources.displayMetrics.density
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            // Phòng khi máy chưa báo chiều cao thanh trạng thái thì lấy từ tài nguyên hệ thống
            val resId = resources.getIdentifier("status_bar_height", "dimen", "android")
            val statusBar = if (resId > 0) resources.getDimensionPixelSize(resId) else 0
            val top = maxOf(bars.top, statusBar)
            binding.header.setPadding(
                (20 * dp).toInt(), top + (16 * dp).toInt(),
                (20 * dp).toInt(), (64 * dp).toInt()
            )
            binding.root.setPadding(bars.left, 0, bars.right, bars.bottom)
            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
        binding.root.post { ShortcutHelper.offerPin(this) }

        binding.tvGreeting.text = "Xin chào, ${session.displayName()} 👋"
        binding.tvDate.text = SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN"))
            .format(Date()).replaceFirstChar { it.uppercase() }

        binding.cardSales.setOnClickListener { open(SalesActivity::class.java) }
        binding.cardProducts.setOnClickListener { open(MainActivity::class.java) }
        binding.cardCustomers.setOnClickListener { open(CustomersActivity::class.java) }
        binding.cardOrders.setOnClickListener { open(OrdersActivity::class.java) }
        binding.cardStats.setOnClickListener { open(StatsActivity::class.java) }

        binding.btnLogout.setOnClickListener { NavHelper.confirmLogout(this) }

        val db = AppDatabase.getInstance(this)
        dayStart.value = startOfDay()

        // Mốc đầu ngày đổi (qua nửa đêm) thì các số liệu "hôm nay" tự tính lại
        dayStart.switchMap { db.orderDao().revenueSince(it).asLiveData() }.observe(this) {
            binding.tvRevenue.text = Money.format(it)
        }
        dayStart.switchMap { db.orderDao().profitSince(it).asLiveData() }.observe(this) {
            binding.tvProfit.text = Money.format(it)
        }
        dayStart.switchMap { db.orderDao().orderCountSince(it).asLiveData() }.observe(this) {
            binding.tvOrders.text = it.toString()
        }

        // Sắp hết hàng
        db.productDao().getAll().asLiveData().observe(this) { list ->
            val low = list.filter { it.quantity <= LOW_STOCK }.sortedBy { it.quantity }.take(5)
            binding.lowStockList.removeAllViews()
            if (low.isEmpty()) {
                addEmpty(binding.lowStockList, "Kho hàng đang ổn 👍")
            } else {
                low.forEach { p ->
                    val row = ItemHomeRowBinding.inflate(layoutInflater, binding.lowStockList, false)
                    row.tvTitle.text = p.name
                    row.tvSub.text = "${p.category} • Size ${p.size} • ${p.color}"
                    row.tvValue.text = if (p.quantity <= 0) "Hết hàng" else "Còn ${p.quantity}"
                    row.tvValue.setTextColor(ContextCompat.getColor(this, R.color.brand_down))
                    row.root.setOnClickListener { open(MainActivity::class.java) }
                    binding.lowStockList.addView(row.root)
                }
            }
        }

        // Hóa đơn gần đây
        db.orderDao().getAllOrders().asLiveData().observe(this) { orders ->
            val fmt = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
            binding.recentList.removeAllViews()
            if (orders.isEmpty()) {
                addEmpty(binding.recentList, "Chưa có hóa đơn nào")
            } else {
                orders.take(5).forEach { o ->
                    val row = ItemHomeRowBinding.inflate(layoutInflater, binding.recentList, false)
                    val customer = o.customerName.ifBlank { "Khách lẻ" }
                    row.tvTitle.text = "#${o.id} • $customer"
                    row.tvSub.text = fmt.format(Date(o.createdAt))
                    row.tvValue.text = Money.format(o.total)
                    row.tvValue.setTextColor(ContextCompat.getColor(this, R.color.brand_dark))
                    row.root.setOnClickListener { open(OrdersActivity::class.java) }
                    binding.recentList.addView(row.root)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized) {
            val today = startOfDay()
            if (dayStart.value != today) dayStart.value = today
        }
    }

    private fun open(cls: Class<*>) = startActivity(Intent(this, cls))

    private fun addEmpty(container: LinearLayout, text: String) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        container.addView(TextView(this).apply {
            this.text = text
            alpha = 0.7f
            setPadding(pad, pad, pad, pad)
        })
    }

    private fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}