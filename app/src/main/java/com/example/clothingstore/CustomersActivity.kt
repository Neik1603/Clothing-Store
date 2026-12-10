package com.example.clothingstore

import android.content.Intent
import android.net.Uri
import android.os.Bundle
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
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.Customer
import com.example.clothingstore.data.CustomerSummary
import com.example.clothingstore.databinding.ActivityCustomersBinding
import com.example.clothingstore.databinding.DialogCustomerBinding
import com.example.clothingstore.ui.CustomerAdapter
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.NavHelper
import com.example.clothingstore.ui.normalizeVi
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CustomersActivity : AppCompatActivity() {

    private enum class Filter { ALL, BOUGHT, NEVER, TOP }

    private lateinit var binding: ActivityCustomersBinding
    private lateinit var adapter: CustomerAdapter
    private var all: List<CustomerSummary> = emptyList()
    private var filter = Filter.ALL
    private val customerDao by lazy { AppDatabase.getInstance(this).customerDao() }
    private val orderDao by lazy { AppDatabase.getInstance(this).orderDao() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCustomersBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        NavHelper.bindHeader(this, binding.header, "Khách hàng")
        NavHelper.setup(this, binding.bottomNav, R.id.nav_customers)

        adapter = CustomerAdapter(onClick = { showActions(it) }, onCall = { dial(it) })
        binding.rvCustomers.layoutManager = LinearLayoutManager(this)
        binding.rvCustomers.adapter = adapter

        customerDao.getSummaries().asLiveData().observe(this) { all = it; applyFilter() }
        binding.etSearch.addTextChangedListener { applyFilter() }
        binding.chipGroup.setOnCheckedStateChangeListener { _, ids ->
            filter = when (ids.firstOrNull()) {
                R.id.chipBought -> Filter.BOUGHT
                R.id.chipNever -> Filter.NEVER
                R.id.chipTop -> Filter.TOP
                else -> Filter.ALL
            }
            applyFilter()
        }
        binding.fabAdd.setOnClickListener { showForm(null) }
    }

    private fun applyFilter() {
        val kw = binding.etSearch.text.toString().trim().normalizeVi()
        var list = if (kw.isEmpty()) all
        else all.filter { it.name.normalizeVi().contains(kw) || it.phone.contains(kw) }
        list = when (filter) {
            Filter.ALL -> list
            Filter.BOUGHT -> list.filter { it.orderCount > 0 }
            Filter.NEVER -> list.filter { it.orderCount == 0 }
            Filter.TOP -> list.filter { it.totalSpent > 0 }.sortedByDescending { it.totalSpent }
        }
        adapter.submitList(list)
        binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmpty.text =
            if (all.isEmpty()) "Chưa có khách hàng nào" else "Không tìm thấy khách hàng phù hợp"

        // Thẻ tổng quan tính trên toàn bộ khách, không phụ thuộc bộ lọc
        binding.tvCount.text = all.size.toString()
        binding.tvTotalSpent.text = Money.format(all.sumOf { it.totalSpent })
        val top = all.maxByOrNull { it.totalSpent }
        binding.tvTopName.text = if (top != null && top.totalSpent > 0) top.name else "—"
    }

    private fun showActions(c: CustomerSummary) {
        AlertDialog.Builder(this)
            .setTitle(c.name)
            .setItems(arrayOf("Xem lịch sử mua", "Gọi điện", "Sửa thông tin", "Xóa khách hàng")) { _, which ->
                when (which) {
                    0 -> showHistory(c)
                    1 -> dial(c)
                    2 -> showForm(c)
                    3 -> confirmDelete(c)
                }
            }
            .show()
    }

    /** Mở màn hình quay số (không cần cấp quyền gọi điện). */
    private fun dial(c: CustomerSummary) {
        if (c.phone.isBlank()) { toast("Khách hàng này chưa có số điện thoại"); return }
        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + c.phone.filter { it.isDigit() || it == '+' })))
    }

    private fun showHistory(c: CustomerSummary) {
        lifecycleScope.launch {
            val orders = orderDao.ordersOfCustomer(c.id)
            val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val text = if (orders.isEmpty()) "Chưa có hóa đơn nào"
            else orders.joinToString("\n") {
                "#${it.id} • ${fmt.format(Date(it.createdAt))} — ${Money.format(it.total)}"
            }
            AlertDialog.Builder(this@CustomersActivity)
                .setTitle("Lịch sử mua: ${c.name}")
                .setMessage(text)
                .setPositiveButton("Đóng", null)
                .show()
        }
    }

    private fun showForm(c: CustomerSummary?) {
        val form = DialogCustomerBinding.inflate(layoutInflater)
        form.etName.setText(c?.name ?: "")
        form.etPhone.setText(c?.phone ?: "")
        form.etAddress.setText(c?.address ?: "")

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (c == null) "Thêm khách hàng" else "Sửa khách hàng")
            .setView(form.root)
            .setPositiveButton("Lưu", null)   // gán sự kiện sau để nhập sai thì hộp thoại không bị đóng
            .setNegativeButton("Hủy", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                form.tilName.error = null
                form.tilPhone.error = null
                val name = form.etName.text.toString().trim()
                val phone = form.etPhone.text.toString().trim()
                val digits = phone.count { it.isDigit() }
                if (name.isEmpty()) {
                    form.tilName.error = "Vui lòng nhập tên khách hàng"; return@setOnClickListener
                }
                if (phone.isNotEmpty() && digits !in 9..11) {
                    form.tilPhone.error = "Số điện thoại gồm 9 đến 11 chữ số"; return@setOnClickListener
                }
                val customer = Customer(
                    id = c?.id ?: 0,
                    name = name,
                    phone = phone,
                    address = form.etAddress.text.toString().trim()
                )
                lifecycleScope.launch {
                    // Mỗi số điện thoại chỉ thuộc về một khách hàng
                    val sameNumber = if (phone.isNotEmpty()) customerDao.findByPhone(phone) else null
                    if (sameNumber != null && sameNumber.id != customer.id) {
                        form.tilPhone.error = "Số này đã thuộc về ${sameNumber.name}"
                        return@launch
                    }
                    if (c == null) customerDao.insert(customer) else customerDao.update(customer)
                    toast("Đã lưu")
                    dialog.dismiss()
                }
            }
        }
        dialog.show()
    }

    private fun confirmDelete(c: CustomerSummary) {
        AlertDialog.Builder(this)
            .setTitle("Xóa khách hàng")
            .setMessage("Xóa \"${c.name}\"? Các hóa đơn cũ vẫn được giữ lại.")
            .setPositiveButton("Xóa") { _, _ ->
                lifecycleScope.launch {
                    customerDao.delete(
                        Customer(id = c.id, name = c.name, phone = c.phone, address = c.address)
                    )
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}