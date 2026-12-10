package com.example.clothingstore.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.asLiveData
import androidx.lifecycle.viewModelScope
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.Product
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.File
import java.text.Normalizer

const val LOW_STOCK = 5   // tồn từ 5 trở xuống là "sắp hết"

enum class StockFilter { ALL, LOW, OUT }

enum class SortMode(val label: String) {
    NEWEST("Mới nhất"),
    NAME("Tên A → Z"),
    PRICE_ASC("Giá bán tăng dần"),
    PRICE_DESC("Giá bán giảm dần"),
    STOCK_ASC("Tồn kho ít nhất")
}

data class InventorySummary(
    val count: Int,
    val totalQty: Int,
    val costValue: Double,    // vốn tồn kho (theo giá nhập)
    val retailValue: Double   // giá trị nếu bán hết (theo giá bán)
)

private val MARKS = "\\p{Mn}+".toRegex()

/** Bỏ dấu tiếng Việt và đưa về chữ thường: "Áo Đẹp" -> "ao dep". */
fun String.normalizeVi(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(MARKS, "")
        .lowercase()
        .replace('đ', 'd')
        .trim()

class ProductViewModel(app: Application) : AndroidViewModel(app) {

    private val dao = AppDatabase.getInstance(app).productDao()

    private val keyword = MutableStateFlow("")
    private val stockFilter = MutableStateFlow(StockFilter.ALL)
    private val category = MutableStateFlow<String?>(null)
    private val sort = MutableStateFlow(SortMode.NEWEST)

    private val allProducts = dao.getAll()

    val products = combine(allProducts, keyword, stockFilter, category, sort) { list, kw, sf, cat, so ->
        val key = kw.normalizeVi()
        val filtered = list.filter { p ->
            (key.isEmpty() ||
                    p.name.normalizeVi().contains(key) ||
                    p.category.normalizeVi().contains(key) ||
                    p.color.normalizeVi().contains(key)) &&
                    (cat == null || p.category.trim() == cat) &&
                    when (sf) {
                        StockFilter.ALL -> true
                        StockFilter.LOW -> p.quantity in 1..LOW_STOCK
                        StockFilter.OUT -> p.quantity <= 0
                    }
        }
        when (so) {
            SortMode.NEWEST -> filtered.sortedByDescending { it.id }
            SortMode.NAME -> filtered.sortedBy { it.name.normalizeVi() }
            SortMode.PRICE_ASC -> filtered.sortedBy { it.price }
            SortMode.PRICE_DESC -> filtered.sortedByDescending { it.price }
            SortMode.STOCK_ASC -> filtered.sortedBy { it.quantity }
        }
    }.asLiveData()

    val categories = allProducts.map { list ->
        list.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }.asLiveData()

    val summary = allProducts.map { list ->
        InventorySummary(
            count = list.size,
            totalQty = list.sumOf { it.quantity.coerceAtLeast(0) },
            costValue = list.sumOf { it.costPrice * it.quantity.coerceAtLeast(0) },
            retailValue = list.sumOf { it.price * it.quantity.coerceAtLeast(0) }
        )
    }.asLiveData()

    fun setKeyword(text: String) { keyword.value = text }
    fun setStockFilter(f: StockFilter) { stockFilter.value = f }
    fun setCategory(c: String?) { category.value = c }
    fun setSort(s: SortMode) { sort.value = s }
    fun currentSort(): SortMode = sort.value

    suspend fun getById(id: Int) = dao.getById(id)

    /** Lưu và đợi ghi xong (gọi trong coroutine của Activity). */
    suspend fun save(p: Product) {
        if (p.id == 0) dao.insert(p) else dao.update(p)
    }

    /** Có sản phẩm khác trùng tên + size + màu không (không phân biệt hoa thường và dấu). */
    suspend fun isDuplicate(name: String, size: String, color: String, excludeId: Int): Boolean {
        fun key(a: String, b: String, c: String) =
            listOf(a, b, c).map { it.trim().normalizeVi() }
        val target = key(name, size, color)
        return dao.getAllOnce().any { it.id != excludeId && key(it.name, it.size, it.color) == target }
    }

    /** Nạp bộ sản phẩm mẫu để dùng thử ứng dụng (ảnh minh họa tự hiện theo loại và màu). */
    fun seedDemo() = viewModelScope.launch {
        dao.insertAll(
            listOf(
                Product(name = "Áo thun cotton basic", category = "Áo thun", size = "M", color = "Trắng",
                    price = 180_000.0, quantity = 24, costPrice = 85_000.0),
                Product(name = "Áo len cardigan mỏng", category = "Áo khoác", size = "Freesize", color = "Nâu sữa",
                    price = 360_000.0, quantity = 0, costPrice = 195_000.0),
                Product(name = "Quần tây âu ống đứng", category = "Quần tây", size = "30", color = "Xám tro",
                    price = 410_000.0, quantity = 12, costPrice = 220_000.0),
                Product(name = "Áo polo pique phối cổ", category = "Áo thun", size = "L", color = "Xanh rêu",
                    price = 260_000.0, quantity = 18, costPrice = 135_000.0),
                Product(name = "Áo khoác bomber kaki", category = "Áo khoác", size = "XL", color = "Đen",
                    price = 550_000.0, quantity = 2, costPrice = 300_000.0),
                Product(name = "Váy midi hoa nhí dáng xòe", category = "Váy", size = "S", color = "Hồng",
                    price = 390_000.0, quantity = 3, costPrice = 210_000.0),
                Product(name = "Quần jean slim-fit co giãn", category = "Quần jean", size = "31", color = "Xanh đậm",
                    price = 450_000.0, quantity = 15, costPrice = 250_000.0),
                Product(name = "Áo sơ mi Oxford dài tay", category = "Sơ mi", size = "L", color = "Xanh dương",
                    price = 320_000.0, quantity = 4, costPrice = 170_000.0)
            )
        )
    }

    fun delete(p: Product) = viewModelScope.launch {
        dao.delete(p)
        if (p.imagePath.isNotEmpty()) File(p.imagePath).delete()
    }

    fun restock(id: Int, qty: Int, newCost: Double?) = viewModelScope.launch {
        dao.addStock(id, qty)
        if (newCost != null) dao.updateCost(id, newCost)
    }
}