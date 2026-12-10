package com.example.clothingstore

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.asLiveData
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.room.withTransaction
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.Order
import com.example.clothingstore.databinding.ActivityOrdersBinding
import com.example.clothingstore.databinding.ItemOrderLineBinding
import com.example.clothingstore.databinding.SheetOrderDetailBinding
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.OrderAdapter
import com.example.clothingstore.ui.normalizeVi
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class OrdersActivity : AppCompatActivity() {

    private enum class Period { ALL, TODAY, WEEK, MONTH }

    private lateinit var binding: ActivityOrdersBinding
    private lateinit var adapter: OrderAdapter
    private val db by lazy { AppDatabase.getInstance(this) }
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    private var allOrders: List<Order> = emptyList()
    private var period = Period.ALL
    private var keyword = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityOrdersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        binding.toolbar.setNavigationOnClickListener { finish() }

        adapter = OrderAdapter { order -> showDetail(order) }
        binding.rvOrders.layoutManager = LinearLayoutManager(this)
        binding.rvOrders.adapter = adapter

        binding.etSearch.addTextChangedListener {
            keyword = it.toString().trim()
            applyFilter()
        }
        binding.chipPeriod.setOnCheckedStateChangeListener { _, ids ->
            period = when (ids.firstOrNull()) {
                R.id.chipToday -> Period.TODAY
                R.id.chipWeek -> Period.WEEK
                R.id.chipMonth -> Period.MONTH
                else -> Period.ALL
            }
            applyFilter()
        }

        db.orderDao().getAllOrders().asLiveData().observe(this) { orders ->
            allOrders = orders
            applyFilter()
        }
    }

    /** Lọc theo khoảng thời gian và từ khóa (tên khách hoặc mã hóa đơn), rồi cập nhật tổng quan. */
    private fun applyFilter() {
        val from = periodStart(period)
        val key = keyword.normalizeVi().removePrefix("#")
        val shown = allOrders.filter { o ->
            o.createdAt >= from &&
                    (key.isEmpty() ||
                            o.id.toString() == key ||
                            o.customerName.normalizeVi().contains(key))
        }
        adapter.submitList(shown)
        binding.tvEmpty.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
        binding.tvOrderCount.text = shown.size.toString()
        binding.tvRevenue.text = Money.format(shown.sumOf { it.total })
    }

    private fun periodStart(p: Period): Long {
        if (p == Period.ALL) return 0L
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        when (p) {
            Period.WEEK -> cal.add(Calendar.DAY_OF_YEAR, -6)
            Period.MONTH -> cal.set(Calendar.DAY_OF_MONTH, 1)
            else -> {}
        }
        return cal.timeInMillis
    }

    /** Chi tiết hóa đơn dạng bảng trượt từ dưới lên. */
    private fun showDetail(order: Order) {
        lifecycleScope.launch {
            val items = db.orderDao().itemsOf(order.id)

            val sheet = SheetOrderDetailBinding.inflate(layoutInflater)
            sheet.tvTitle.text = "Hóa đơn #${order.id}"
            val customer = if (order.customerName.isNotBlank()) order.customerName else "Khách lẻ"
            sheet.tvMeta.text = buildString {
                append(dateFmt.format(Date(order.createdAt)))
                append("\nKhách hàng: ").append(customer)
                if (order.staff.isNotBlank()) append("\nNhân viên: ").append(order.staff)
                append("\nThanh toán: ").append(order.paymentMethod)
            }
            items.forEach {
                val line = ItemOrderLineBinding.inflate(
                    LayoutInflater.from(this@OrdersActivity), sheet.llItems, false
                )
                line.tvName.text = it.productName
                line.tvDetail.text = "${Money.format(it.unitPrice)} × ${it.quantity}"
                line.tvAmount.text = Money.format(it.unitPrice * it.quantity)
                sheet.llItems.addView(line.root)
            }
            if (order.discount > 0) {
                sheet.rowDiscount.visibility = View.VISIBLE
                sheet.tvDiscount.text = "-" + Money.format(order.discount)
            }
            sheet.tvTotal.text = Money.format(order.total)

            val dialog = BottomSheetDialog(this@OrdersActivity)
            sheet.btnCancelOrder.setOnClickListener {
                dialog.dismiss()
                confirmCancel(order)
            }
            dialog.setContentView(sheet.root)
            dialog.show()
        }
    }

    /** Hủy hóa đơn: trả hàng về kho rồi xóa hóa đơn, làm trong một giao dịch để không bị lệch số liệu. */
    private fun confirmCancel(order: Order) {
        AlertDialog.Builder(this)
            .setTitle("Hủy hóa đơn #${order.id}?")
            .setMessage("Số lượng hàng trong hóa đơn sẽ được cộng lại vào kho và hóa đơn bị xóa khỏi doanh thu.")
            .setPositiveButton("Hủy hóa đơn") { _, _ ->
                lifecycleScope.launch {
                    try {
                        db.withTransaction {
                            db.orderDao().itemsOf(order.id).forEach {
                                db.productDao().addStock(it.productId, it.quantity)
                            }
                            db.orderDao().deleteItemsOf(order.id)
                            db.orderDao().deleteOrder(order.id)
                        }
                        Toast.makeText(this@OrdersActivity, "Đã hủy hóa đơn", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this@OrdersActivity, "Không thể hủy hóa đơn", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("Giữ lại", null)
            .show()
    }
}
