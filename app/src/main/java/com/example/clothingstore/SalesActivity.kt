package com.example.clothingstore

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.Observer
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.Customer
import com.example.clothingstore.data.SessionManager
import com.example.clothingstore.databinding.ActivitySalesBinding
import com.example.clothingstore.databinding.DialogCheckoutBinding
import com.example.clothingstore.databinding.SheetCartBinding
import com.example.clothingstore.ui.CartAdapter
import com.example.clothingstore.ui.CartLine
import com.example.clothingstore.ui.CheckoutResult
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.NavHelper
import com.example.clothingstore.ui.SaleProductAdapter
import com.example.clothingstore.ui.SalesViewModel
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class SalesActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySalesBinding
    private lateinit var adapter: SaleProductAdapter
    private val vm: SalesViewModel by viewModels()
    private val customerDao by lazy { AppDatabase.getInstance(this).customerDao() }
    private var selectedCat: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySalesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        NavHelper.bindHeader(this, binding.header, "Bán hàng")
        NavHelper.setup(this, binding.bottomNav, R.id.nav_sales)
        binding.btnHistory.setOnClickListener {
            startActivity(Intent(this, OrdersActivity::class.java))
        }

        adapter = SaleProductAdapter(
            onAdd = { p -> vm.add(p)?.let { toast(it) } },
            onRemove = { p -> vm.decrease(p.id) }
        )
        binding.rvProducts.layoutManager = LinearLayoutManager(this)
        binding.rvProducts.adapter = adapter

        vm.products.observe(this) { list ->
            adapter.submitList(list)
            binding.tvEmpty.visibility = if (list.isEmpty()) View.VISIBLE else View.GONE
        }
        vm.categories.observe(this) { buildChips(it) }
        binding.etSearch.addTextChangedListener { vm.setKeyword(it.toString()) }

        vm.cart.observe(this) { lines ->
            adapter.setCart(lines.associate { it.product.id to it.qty })
            val count = lines.sumOf { it.qty }
            binding.cartBar.visibility = if (count == 0) View.GONE else View.VISIBLE
            binding.tvCartCount.text = "$count món trong giỏ"
            binding.tvCartTotal.text = Money.format(vm.total())
        }

        binding.btnViewCart.setOnClickListener { showCart() }
    }

    /** Tạo hàng chip lọc theo loại từ danh sách loại hiện có. */
    private fun buildChips(cats: List<String>) {
        val group = binding.chipCategories
        group.setOnCheckedStateChangeListener(null)
        group.removeAllViews()
        if (selectedCat != null && selectedCat !in cats) {
            selectedCat = null
            vm.setCategory(null)
        }
        val map = HashMap<Int, String?>()
        fun addChip(label: String, cat: String?) {
            val chip = Chip(this).apply {
                id = View.generateViewId()
                text = label
                isCheckable = true
                isChecked = (cat == selectedCat)
            }
            map[chip.id] = cat
            group.addView(chip)
        }
        addChip("Tất cả", null)
        cats.forEach { addChip(it, it) }
        group.setOnCheckedStateChangeListener { _, ids ->
            selectedCat = map[ids.firstOrNull()]
            vm.setCategory(selectedCat)
        }
    }

    private fun showCart() {
        if (vm.cart.value.isNullOrEmpty()) { toast("Giỏ hàng trống"); return }

        val dialog = BottomSheetDialog(this)
        val sheet = SheetCartBinding.inflate(layoutInflater)
        dialog.setContentView(sheet.root)

        val cartAdapter = CartAdapter(
            onPlus = { l -> vm.add(l.product)?.let { toast(it) } },
            onMinus = { l -> vm.decrease(l.product.id) }
        )
        sheet.rvCart.layoutManager = LinearLayoutManager(this)
        sheet.rvCart.adapter = cartAdapter

        val dp = resources.displayMetrics.density
        val observer = Observer<List<CartLine>> { lines ->
            if (lines.isEmpty()) {
                dialog.dismiss()
                return@Observer
            }
            cartAdapter.submitList(lines)
            sheet.tvTotal.text = Money.format(vm.total())
            // Giỏ dài thì giới hạn chiều cao để nút bên dưới không bị đẩy ra ngoài
            val lp = sheet.rvCart.layoutParams
            lp.height = if (lines.size > 4) (320 * dp).toInt() else ViewGroup.LayoutParams.WRAP_CONTENT
            sheet.rvCart.layoutParams = lp
        }
        vm.cart.observe(this, observer)
        dialog.setOnDismissListener { vm.cart.removeObserver(observer) }

        sheet.btnClear.setOnClickListener { vm.clear() }
        sheet.btnCheckout.setOnClickListener {
            dialog.dismiss()
            checkout()
        }
        dialog.show()
        dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED
    }

    private fun checkout() {
        val lines = vm.cart.value.orEmpty()
        if (lines.isEmpty()) { toast("Giỏ hàng trống"); return }

        val view = DialogCheckoutBinding.inflate(layoutInflater)
        val subtotal = vm.total()
        view.tvItems.text = "${lines.sumOf { it.qty }} món"
        view.toggleDiscount.check(R.id.btnDiscAmount)

        // Số tiền giảm tính theo ₫ hoặc %, luôn nằm trong khoảng 0..tạm tính
        fun discountValue(): Double {
            val v = view.etDiscount.text.toString().toDoubleOrNull() ?: 0.0
            return if (view.toggleDiscount.checkedButtonId == R.id.btnDiscPercent)
                subtotal * v.coerceIn(0.0, 100.0) / 100.0
            else v.coerceIn(0.0, subtotal)
        }
        fun refreshTotal() {
            val d = discountValue()
            view.tvTotal.text = Money.format(subtotal - d)
            view.tvDiscountInfo.text =
                if (d > 0) "Tạm tính ${Money.format(subtotal)} • giảm ${Money.format(d)}" else ""
        }
        view.etDiscount.addTextChangedListener { refreshTotal() }
        view.toggleDiscount.addOnButtonCheckedListener { _, _, _ -> refreshTotal() }
        refreshTotal()

        view.btnPick.setOnClickListener {
            lifecycleScope.launch {
                val list = customerDao.getAllOnce()
                if (list.isEmpty()) { toast("Chưa có khách hàng nào"); return@launch }
                val labels = list.map {
                    if (it.phone.isBlank()) it.name else "${it.name} - ${it.phone}"
                }.toTypedArray()
                AlertDialog.Builder(this@SalesActivity)
                    .setTitle("Chọn khách hàng")
                    .setItems(labels) { _, i ->
                        view.etName.setText(list[i].name)
                        view.etPhone.setText(list[i].phone)
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Thanh toán")
            .setView(view.root)
            .setPositiveButton("Xác nhận thanh toán") { _, _ ->
                val name = view.etName.text.toString().trim()
                val phone = view.etPhone.text.toString().trim()
                val discount = discountValue()
                val payment = when (view.chipPayment.checkedChipId) {
                    R.id.chipTransfer -> "Chuyển khoản"
                    R.id.chipCard -> "Thẻ"
                    else -> "Tiền mặt"
                }
                lifecycleScope.launch {
                    val customer = resolveCustomer(name, phone)
                    val staff = SessionManager(this@SalesActivity).username()
                    val result = vm.checkout(customer, staff, discount, payment)
                    if (result.error != null) toast(result.error)
                    else showSuccess(result, customer?.name)
                }
            }
            .setNegativeButton("Quay lại", null)
            .show()
    }

    private fun showSuccess(r: CheckoutResult, customerName: String?) {
        AlertDialog.Builder(this)
            .setTitle("✅ Thanh toán thành công")
            .setMessage(
                "Hóa đơn #${r.orderId}\n" +
                        "Khách hàng: ${customerName ?: "Khách lẻ"}\n" +
                        "Tổng tiền: ${Money.format(r.total)}"
            )
            .setPositiveButton("Đơn mới", null)
            .setNeutralButton("Xem hóa đơn") { _, _ ->
                startActivity(Intent(this, OrdersActivity::class.java))
            }
            .show()
    }

    /** Tìm khách theo SĐT hoặc tên; chưa có thì tự thêm mới. Để trống cả hai = khách lẻ. */
    private suspend fun resolveCustomer(name: String, phone: String): Customer? {
        if (name.isEmpty() && phone.isEmpty()) return null
        val existing = (if (phone.isNotEmpty()) customerDao.findByPhone(phone) else null)
            ?: (if (name.isNotEmpty()) customerDao.findByName(name) else null)
        if (existing != null) return existing
        val newCustomer = Customer(name = name.ifEmpty { phone }, phone = phone)
        val id = customerDao.insert(newCustomer)
        return newCustomer.copy(id = id)
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}