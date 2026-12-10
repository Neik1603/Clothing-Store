package com.example.clothingstore

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.CategoryRevenue
import com.example.clothingstore.data.TopProduct
import com.example.clothingstore.ui.NavHelper
import com.example.clothingstore.databinding.ActivityStatsBinding
import com.example.clothingstore.databinding.ItemStatBarRowBinding
import com.example.clothingstore.ui.LOW_STOCK
import com.example.clothingstore.ui.Money
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class StatsActivity : AppCompatActivity() {

    private enum class Period { TODAY, WEEK, MONTH, YEAR }

    private lateinit var binding: ActivityStatsBinding
    private val db by lazy { AppDatabase.getInstance(this) }
    private var period = Period.TODAY
    private var loadJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStatsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.toolbar.setNavigationOnClickListener { finish() }
        NavHelper.setup(this, binding.bottomNav, R.id.nav_stats)

        binding.chipPeriod.setOnCheckedStateChangeListener { _, ids ->
            period = when (ids.firstOrNull()) {
                R.id.chipWeek -> Period.WEEK
                R.id.chipMonth -> Period.MONTH
                R.id.chipYear -> Period.YEAR
                else -> Period.TODAY
            }
            load()
        }
        binding.tvStockAlert.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        loadJob?.cancel()
        loadJob = lifecycleScope.launch {
            val dao = db.orderDao()
            val (from, to) = range(period)
            // Kỳ trước: bắt đầu từ đầu kỳ trước đó, dài bằng khoảng thời gian đã trôi qua của kỳ này
            val prevFrom = previousStart(period, from)
            val prevTo = prevFrom + (to - from)

            val revenue = dao.revenueBetween(from, to)
            val profit = dao.profitBetween(from, to)
            val count = dao.countBetween(from, to)
            val prevRevenue = dao.revenueBetween(prevFrom, prevTo)
            val prevProfit = dao.profitBetween(prevFrom, prevTo)
            val prevCount = dao.countBetween(prevFrom, prevTo)

            binding.tvRevenue.text = Money.format(revenue)
            binding.tvProfit.text = Money.format(profit)
            binding.tvOrders.text = count.toString()
            binding.tvAvg.text = Money.format(if (count > 0) revenue / count else 0.0)
            showDelta(binding.tvRevenueDelta, revenue, prevRevenue)
            showDelta(binding.tvProfitDelta, profit, prevProfit)
            showDelta(binding.tvOrdersDelta, count.toDouble(), prevCount.toDouble())

            fillTop(dao.topProductsBetween(from, to))
            fillCategories(dao.revenueByCategory(from, to))
            loadChart()
            loadStockAlert()
        }
    }

    // ---- Khoảng thời gian [from, to) ----
    private fun startOfDay(): Calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    private fun range(p: Period): Pair<Long, Long> {
        val cal = startOfDay()
        when (p) {
            Period.TODAY -> {}
            Period.WEEK -> cal.add(Calendar.DAY_OF_YEAR, -6)
            Period.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
            Period.YEAR -> cal.set(Calendar.DAY_OF_YEAR, 1)
        }
        return cal.timeInMillis to System.currentTimeMillis() + 1
    }

    /** Đầu kỳ liền trước: hôm qua, 7 ngày trước, tháng trước, năm trước. */
    private fun previousStart(p: Period, from: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = from }
        when (p) {
            Period.TODAY -> cal.add(Calendar.DAY_OF_YEAR, -1)
            Period.WEEK -> cal.add(Calendar.DAY_OF_YEAR, -7)
            Period.MONTH -> cal.add(Calendar.MONTH, -1)
            Period.YEAR -> cal.add(Calendar.YEAR, -1)
        }
        return cal.timeInMillis
    }

    // ---- % so với kỳ trước ----
    private fun showDelta(tv: TextView, cur: Double, prev: Double) {
        val gray = 0xFF757575.toInt()
        val up = ContextCompat.getColor(this, R.color.brand_up)
        val down = ContextCompat.getColor(this, R.color.brand_down)
        when {
            prev <= 0.0 && cur <= 0.0 -> { tv.text = "— so với kỳ trước"; tv.setTextColor(gray) }
            prev <= 0.0 -> { tv.text = "▲ Mới so với kỳ trước"; tv.setTextColor(up) }
            else -> {
                val pct = (cur - prev) / prev * 100
                tv.text = (if (pct >= 0) "▲ " else "▼ ") + "${abs(pct).roundToInt()}% so với kỳ trước"
                tv.setTextColor(if (pct >= 0) up else down)
            }
        }
    }

    // ---- Biểu đồ cột ----
    private suspend fun loadChart() {
        val dao = db.orderDao()
        val now = System.currentTimeMillis() + 1
        val bars = ArrayList<Pair<String, Double>>()

        if (period == Period.YEAR) {
            val cal = startOfDay().apply { set(Calendar.DAY_OF_YEAR, 1) }
            val orders = dao.ordersBetween(cal.timeInMillis, now)
            val sums = DoubleArray(12)
            val c = Calendar.getInstance()
            orders.forEach {
                c.timeInMillis = it.createdAt
                sums[c.get(Calendar.MONTH)] += it.total
            }
            val last = Calendar.getInstance().get(Calendar.MONTH)
            for (m in 0..last) bars.add("T${m + 1}" to sums[m])
            binding.tvChartTitle.text = "Doanh thu theo tháng"
        } else {
            val days = if (period == Period.MONTH) Calendar.getInstance().get(Calendar.DAY_OF_MONTH) else 7
            val from = startOfDay().apply { add(Calendar.DAY_OF_YEAR, -(days - 1)) }.timeInMillis
            val orders = dao.ordersBetween(from, now)
            val sums = DoubleArray(days)
            orders.forEach {
                val idx = ((it.createdAt - from) / 86_400_000L).toInt().coerceIn(0, days - 1)
                sums[idx] += it.total
            }
            val fmt = SimpleDateFormat("dd/MM", Locale.getDefault())
            val c = Calendar.getInstance().apply { timeInMillis = from }
            for (i in 0 until days) {
                bars.add(fmt.format(c.time) to sums[i])
                c.add(Calendar.DAY_OF_YEAR, 1)
            }
            binding.tvChartTitle.text =
                if (period == Period.MONTH) "Doanh thu theo ngày trong tháng" else "Doanh thu 7 ngày gần nhất"
        }
        binding.barChart.setData(bars)
    }

    // ---- Top bán chạy ----
    private fun fillTop(list: List<TopProduct>) {
        binding.topList.removeAllViews()
        if (list.isEmpty()) { addEmpty(binding.topList, "Chưa có dữ liệu"); return }
        val max = list.maxOf { it.qty }.coerceAtLeast(1)
        list.forEachIndexed { i, t ->
            val row = ItemStatBarRowBinding.inflate(layoutInflater, binding.topList, false)
            row.tvTitle.text = "${i + 1}. ${t.name}"
            row.tvValue.text = "${t.qty} cái"
            row.progress.progress = t.qty * 100 / max
            binding.topList.addView(row.root)
        }
    }

    // ---- Doanh thu theo loại ----
    private fun fillCategories(list: List<CategoryRevenue>) {
        binding.categoryList.removeAllViews()
        if (list.isEmpty()) { addEmpty(binding.categoryList, "Chưa có dữ liệu"); return }
        val total = list.sumOf { it.amount }.coerceAtLeast(1.0)
        val max = list.maxOf { it.amount }.coerceAtLeast(1.0)
        list.forEach { c ->
            val row = ItemStatBarRowBinding.inflate(layoutInflater, binding.categoryList, false)
            row.tvTitle.text = c.catName
            row.tvValue.text = "${Money.format(c.amount)} (${(c.amount / total * 100).roundToInt()}%)"
            row.progress.progress = (c.amount / max * 100).roundToInt()
            binding.categoryList.addView(row.root)
        }
    }

    // ---- Cảnh báo tồn kho ----
    private suspend fun loadStockAlert() {
        val products = db.productDao().getAllOnce()
        val out = products.count { it.quantity <= 0 }
        val low = products.count { it.quantity in 1..LOW_STOCK }
        binding.tvStockAlert.text =
            if (out + low == 0) "✅ Kho hàng đang ổn"
            else "⚠️ $low sắp hết • $out hết hàng — chạm để xem"
    }

    private fun addEmpty(container: LinearLayout, text: String) {
        val pad = (16 * resources.displayMetrics.density).toInt()
        container.addView(TextView(this).apply {
            this.text = text
            alpha = 0.7f
            setPadding(pad, pad, pad, pad)
        })
    }
}