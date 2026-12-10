package com.example.clothingstore

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.clothingstore.data.Product
import com.example.clothingstore.data.SessionManager
import com.example.clothingstore.databinding.ActivityMainBinding
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.NavHelper
import com.example.clothingstore.ui.ProductAdapter
import com.example.clothingstore.ui.ProductViewModel
import com.example.clothingstore.ui.SortMode
import com.example.clothingstore.ui.StockFilter

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: ProductViewModel by viewModels()

    private var categories: List<String> = emptyList()
    private var totalCount = 0
    private var shownCount = 0
    private var selectedCategory: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val session = SessionManager(this)
        if (!session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        NavHelper.bindHeader(this, binding.header, "Sản phẩm")
        NavHelper.setup(this, binding.bottomNav, R.id.nav_products)

        val adapter = ProductAdapter(
            onRestock = { showRestock(it) },
            onEdit = {
                startActivity(
                    Intent(this, AddEditProductActivity::class.java).putExtra("product_id", it.id)
                )
            },
            onDelete = { confirmDelete(it) }
        )
        binding.rvProducts.layoutManager = LinearLayoutManager(this)
        binding.rvProducts.adapter = adapter

        viewModel.products.observe(this) { list ->
            adapter.submitList(list)
            shownCount = list.size
            updateEmptyState()
        }
        binding.btnSeed.setOnClickListener {
            viewModel.seedDemo()
            toast("Đã thêm 8 sản phẩm mẫu")
        }

        viewModel.summary.observe(this) { s ->
            totalCount = s.count
            updateEmptyState()
            binding.tvCount.text = "${s.count} mẫu"
            binding.tvTotalQty.text = "${s.totalQty} cái"
            binding.tvCostValue.text = Money.format(s.costValue)
            binding.tvRetailValue.text = Money.format(s.retailValue)
        }

        viewModel.categories.observe(this) { list ->
            categories = list
            // Loại đang lọc không còn sản phẩm nào thì bỏ lọc
            if (selectedCategory != null && selectedCategory !in list) {
                selectedCategory = null
                viewModel.setCategory(null)
                binding.chipCategory.text = "Loại: Tất cả"
            }
        }

        binding.etSearch.addTextChangedListener { viewModel.setKeyword(it.toString()) }

        binding.chipGroupStock.setOnCheckedStateChangeListener { _, checkedIds ->
            val filter = when (checkedIds.firstOrNull()) {
                R.id.chipLow -> StockFilter.LOW
                R.id.chipOut -> StockFilter.OUT
                else -> StockFilter.ALL
            }
            viewModel.setStockFilter(filter)
        }
        binding.chipCategory.setOnClickListener { showCategoryDialog() }
        binding.chipSort.setOnClickListener { showSortDialog() }

        binding.fabAdd.setOnClickListener {
            startActivity(Intent(this, AddEditProductActivity::class.java))
        }
    }

    /** Kho trống hẳn thì mời nạp dữ liệu mẫu; đang lọc ra rỗng thì chỉ báo không có kết quả. */
    private fun updateEmptyState() {
        val empty = shownCount == 0
        binding.emptyBox.visibility = if (empty) View.VISIBLE else View.GONE
        binding.btnSeed.visibility = if (empty && totalCount == 0) View.VISIBLE else View.GONE
        binding.tvEmpty.text =
            if (totalCount == 0) "Chưa có sản phẩm nào" else "Không có sản phẩm phù hợp"
    }

    private fun showRestock(p: Product) {
        val etQty = EditText(this).apply {
            hint = "Số lượng nhập thêm"
            inputType = InputType.TYPE_CLASS_NUMBER
        }
        val etCost = EditText(this).apply {
            hint = "Giá nhập mới (trống = giữ ${Money.format(p.costPrice)})"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
            addView(etQty)
            addView(etCost)
        }
        val scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            addView(box)
        }
        AlertDialog.Builder(this)
            .setTitle("Nhập thêm: ${p.name}")
            .setMessage("Tồn hiện tại: ${p.quantity}")
            .setView(scroll)
            .setPositiveButton("Nhập kho") { _, _ ->
                val qty = etQty.text.toString().toIntOrNull()
                if (qty == null || qty <= 0) {
                    toast("Số lượng phải lớn hơn 0"); return@setPositiveButton
                }
                val cost = etCost.text.toString().toDoubleOrNull()
                viewModel.restock(p.id, qty, cost)
                toast("Đã nhập thêm $qty cái")
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun confirmDelete(p: Product) {
        AlertDialog.Builder(this)
            .setTitle("Xóa sản phẩm")
            .setMessage("Bạn có chắc muốn xóa \"${p.name}\"? Các hóa đơn cũ vẫn được giữ lại.")
            .setPositiveButton("Xóa") { _, _ -> viewModel.delete(p) }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun showCategoryDialog() {
        if (categories.isEmpty()) { toast("Chưa có loại sản phẩm nào"); return }
        val labels = (listOf("Tất cả loại") + categories).toTypedArray()
        val checked = if (selectedCategory == null) 0 else categories.indexOf(selectedCategory) + 1
        AlertDialog.Builder(this)
            .setTitle("Lọc theo loại")
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                selectedCategory = if (which == 0) null else categories[which - 1]
                viewModel.setCategory(selectedCategory)
                binding.chipCategory.text = "Loại: ${selectedCategory ?: "Tất cả"}"
                dialog.dismiss()
            }
            .show()
    }

    private fun showSortDialog() {
        val modes = SortMode.entries
        AlertDialog.Builder(this)
            .setTitle("Sắp xếp theo")
            .setSingleChoiceItems(
                modes.map { it.label }.toTypedArray(),
                modes.indexOf(viewModel.currentSort())
            ) { dialog, which ->
                viewModel.setSort(modes[which])
                binding.chipSort.text = modes[which].label
                dialog.dismiss()
            }
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
