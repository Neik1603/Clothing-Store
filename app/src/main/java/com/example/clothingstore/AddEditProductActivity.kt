package com.example.clothingstore

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.lifecycle.lifecycleScope
import com.example.clothingstore.data.Product
import com.example.clothingstore.databinding.ActivityAddEditProductBinding
import com.example.clothingstore.ui.ImageStore
import com.example.clothingstore.ui.KeyboardScrollHelper
import com.example.clothingstore.ui.Money
import com.example.clothingstore.ui.ProductViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AddEditProductActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddEditProductBinding
    private val viewModel: ProductViewModel by viewModels()
    private var productId = -1
    private var imagePath = ""          // ảnh đang hiển thị
    private var originalImagePath = ""  // ảnh đã lưu trong database
    private var saved = false

    private val defaultCategories = listOf(
        "Áo thun", "Áo sơ mi", "Áo polo", "Áo khoác", "Áo len",
        "Quần jean", "Quần tây", "Quần short", "Váy", "Đầm"
    )
    private val sizes = arrayOf("S", "M", "L", "XL", "XXL", "Freesize", "28", "29", "30", "31", "32", "34")
    private val colors = arrayOf(
        "Trắng", "Đen", "Xám", "Be", "Kem", "Nâu", "Đỏ", "Hồng", "Cam", "Vàng",
        "Xanh dương", "Xanh đậm", "Xanh rêu", "Xanh lá", "Tím"
    )

    private val pickImage =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri == null) return@registerForActivityResult
            lifecycleScope.launch {
                val path = withContext(Dispatchers.IO) {
                    ImageStore.saveFromUri(this@AddEditProductActivity, uri)
                }
                if (path == null) {
                    toast("Không đọc được ảnh"); return@launch
                }
                discardTempImage()
                imagePath = path
                refreshPreview()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddEditProductBinding.inflate(layoutInflater)
        setContentView(binding.root)

        KeyboardScrollHelper.attach(binding.root, binding.scrollView)

        productId = intent.getIntExtra("product_id", -1)
        binding.toolbar.title = if (productId == -1) "Thêm sản phẩm" else "Sửa sản phẩm"
        binding.toolbar.setNavigationOnClickListener { finish() }
        updateModeUi()

        imagePath = savedInstanceState?.getString("img") ?: ""
        originalImagePath = savedInstanceState?.getString("orig") ?: ""

        binding.etSize.setSimpleItems(sizes)
        binding.etColor.setSimpleItems(colors)
        // Gợi ý loại: các loại có sẵn trong kho cộng với danh sách mặc định
        binding.etCategory.setSimpleItems(defaultCategories.toTypedArray())
        viewModel.categories.observe(this) { fromDb ->
            val all = (defaultCategories + fromDb).distinct()
            binding.etCategory.setSimpleItems(all.toTypedArray())
        }

        // Gõ loại/tên/màu thì ảnh minh họa đổi theo (khi chưa có ảnh chụp)
        val onChange = { _: android.text.Editable? -> if (imagePath.isEmpty()) refreshPreview() }
        binding.etName.addTextChangedListener(afterTextChanged = onChange)
        binding.etCategory.addTextChangedListener(afterTextChanged = onChange)
        binding.etColor.addTextChangedListener(afterTextChanged = onChange)
        refreshPreview()

        // Chế độ sửa: nạp dữ liệu cũ lên form
        if (productId != -1 && savedInstanceState == null) {
            lifecycleScope.launch {
                viewModel.getById(productId)?.let { p ->
                    binding.etName.setText(p.name)
                    binding.etCategory.setText(p.category, false)
                    binding.etSize.setText(p.size, false)
                    binding.etColor.setText(p.color, false)
                    binding.etCost.setText(p.costPrice.toLong().toString())
                    binding.etPrice.setText(p.price.toLong().toString())
                    binding.etQuantity.setText(p.quantity.toString())
                    originalImagePath = p.imagePath
                    imagePath = p.imagePath
                    refreshPreview()
                }
            }
        }

        binding.btnPickImage.setOnClickListener {
            pickImage.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }
        binding.btnClearImage.setOnClickListener {
            discardTempImage()
            imagePath = ""
            refreshPreview()
        }
        binding.ivProduct.setOnClickListener { binding.btnPickImage.performClick() }
        binding.btnSave.setOnClickListener { save(andNew = false) }
        binding.btnSaveAndNew.setOnClickListener { save(andNew = true) }
        binding.btnDuplicate.setOnClickListener { duplicateAsNew() }
    }


    private fun updateModeUi() {
        val adding = productId == -1
        binding.toolbar.title = if (adding) "Thêm sản phẩm" else "Sửa sản phẩm"
        binding.btnSaveAndNew.visibility = if (adding) View.VISIBLE else View.GONE
        binding.btnDuplicate.visibility = if (adding) View.GONE else View.VISIBLE
    }


    private fun duplicateAsNew() {
        val copy = if (imagePath.isNotEmpty()) ImageStore.duplicate(this, imagePath) else null
        discardTempImage()              // ảnh vừa chọn mà chưa lưu (nếu có) đã được sao chép, bỏ bản tạm
        productId = -1
        originalImagePath = ""          // bản sao có file ảnh riêng, không đụng tới ảnh của bản gốc
        imagePath = copy ?: ""
        binding.etSize.setText("", false)
        binding.etQuantity.setText("")
        updateModeUi()
        binding.toolbar.title = "Thêm bản sao sản phẩm"
        refreshPreview()
        binding.etSize.requestFocus()
        toast("Đã tạo bản sao: hãy đổi size hoặc màu rồi lưu")
    }

    /** Lưu xong mà ở lại màn này để nhập tiếp: giữ lại "Loại", xóa các ô còn lại. */
    private fun resetForNext() {
        imagePath = ""
        originalImagePath = ""
        productId = -1
        binding.etName.setText("")
        binding.etSize.setText("", false)
        binding.etColor.setText("", false)
        binding.etCost.setText("")
        binding.etPrice.setText("")
        binding.etQuantity.setText("")
        updateModeUi()
        refreshPreview()
        binding.etName.requestFocus()
        setSaving(false)
        toast("Đã lưu. Nhập sản phẩm tiếp theo")
    }

    private fun setSaving(saving: Boolean) {
        binding.btnSave.isEnabled = !saving
        binding.btnSaveAndNew.isEnabled = !saving
    }

    private fun refreshPreview() {
        ImageStore.loadProduct(
            binding.ivProduct, imagePath,
            binding.etCategory.text.toString(),
            binding.etName.text.toString(),
            binding.etColor.text.toString(),
            512
        )
    }

    /** Xóa ảnh vừa chọn mà chưa lưu (không đụng tới ảnh đã lưu trong database). */
    private fun discardTempImage() {
        if (imagePath.isNotEmpty() && imagePath != originalImagePath) File(imagePath).delete()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("img", imagePath)
        outState.putString("orig", originalImagePath)
    }

    override fun onDestroy() {
        // Thoát mà không lưu thì dọn file ảnh tạm, tránh rác trong bộ nhớ app
        if (isFinishing && !saved) discardTempImage()
        super.onDestroy()
    }

    private fun save(andNew: Boolean) {
        binding.tilName.error = null
        binding.tilPrice.error = null
        binding.tilQuantity.error = null

        val name = binding.etName.text.toString().trim()
        val size = binding.etSize.text.toString().trim()
        val color = binding.etColor.text.toString().trim()
        val price = binding.etPrice.text.toString().toDoubleOrNull()
        val qty = binding.etQuantity.text.toString().toIntOrNull()
        val cost = binding.etCost.text.toString().toDoubleOrNull() ?: 0.0

        if (name.isEmpty()) {
            binding.tilName.error = "Vui lòng nhập tên sản phẩm"; return
        }
        if (price == null || price <= 0) {
            binding.tilPrice.error = "Giá bán phải lớn hơn 0"; return
        }
        if (qty == null || qty < 0) {
            binding.tilQuantity.error = "Nhập số lượng tồn (từ 0 trở lên)"; return
        }

        val product = Product(
            id = if (productId == -1) 0 else productId,
            name = name,
            category = binding.etCategory.text.toString().trim(),
            size = size,
            color = color,
            price = price,
            quantity = qty,
            costPrice = cost,
            imagePath = imagePath
        )

        setSaving(true)   // chặn bấm Lưu hai lần
        lifecycleScope.launch {
            if (viewModel.isDuplicate(name, size, color, productId)) {
                toast("Đã có sản phẩm cùng tên, size và màu này")
                setSaving(false)
                return@launch
            }
            if (cost > price) {
                AlertDialog.Builder(this@AddEditProductActivity)
                    .setTitle("Giá nhập cao hơn giá bán")
                    .setMessage("Mỗi cái sẽ lỗ ${Money.format(cost - price)}. Vẫn lưu?")
                    .setPositiveButton("Vẫn lưu") { _, _ -> lifecycleScope.launch { doSave(product, andNew) } }
                    .setNegativeButton("Quay lại sửa") { _, _ -> setSaving(false) }
                    .setOnCancelListener { setSaving(false) }
                    .show()
            } else {
                doSave(product, andNew)
            }
        }
    }

    private suspend fun doSave(product: Product, andNew: Boolean) {
        viewModel.save(product)
        // Đã thay ảnh khác thì xóa file ảnh cũ cho đỡ tốn dung lượng
        if (originalImagePath.isNotEmpty() && originalImagePath != imagePath) {
            File(originalImagePath).delete()
        }
        if (andNew) {
            resetForNext()
        } else {
            saved = true
            toast("Đã lưu")
            finish()
        }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
