package com.example.clothingstore.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.asLiveData
import androidx.room.withTransaction
import com.example.clothingstore.data.AppDatabase
import com.example.clothingstore.data.Customer
import com.example.clothingstore.data.Order
import com.example.clothingstore.data.OrderItem
import com.example.clothingstore.data.Product
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

data class CheckoutResult(
    val orderId: Long = 0,
    val total: Double = 0.0,
    val error: String? = null
)

class SalesViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.getInstance(app)
    private val productDao = db.productDao()
    private val orderDao = db.orderDao()

    private val keyword = MutableStateFlow("")
    private val category = MutableStateFlow<String?>(null)
    private val allProducts = productDao.getAll()

    val products = combine(allProducts, keyword, category) { list, kw, cat ->
        val key = kw.normalizeVi()
        list.filter { p ->
            (key.isEmpty() ||
                    p.name.normalizeVi().contains(key) ||
                    p.category.normalizeVi().contains(key) ||
                    p.color.normalizeVi().contains(key)) &&
                    (cat == null || p.category.trim() == cat)
        }.sortedWith(compareBy<Product>({ it.quantity <= 0 }, { it.name.normalizeVi() }))
    }.asLiveData()

    val categories = allProducts.map { list ->
        list.map { it.category.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }.asLiveData()

    private val _cart = MutableLiveData<List<CartLine>>(emptyList())
    val cart: LiveData<List<CartLine>> = _cart

    fun setKeyword(text: String) { keyword.value = text }
    fun setCategory(c: String?) { category.value = c }

    /** Thêm 1 sản phẩm vào giỏ. Trả về thông báo lỗi, hoặc null nếu thành công. */
    fun add(p: Product): String? {
        val list = _cart.value.orEmpty().toMutableList()
        val idx = list.indexOfFirst { it.product.id == p.id }
        val current = if (idx >= 0) list[idx].qty else 0
        if (current + 1 > p.quantity) return "Không đủ tồn kho (còn ${p.quantity})"
        if (idx >= 0) list[idx] = list[idx].copy(qty = current + 1) else list.add(CartLine(p, 1))
        _cart.value = list
        return null
    }

    fun decrease(productId: Int) {
        val list = _cart.value.orEmpty().toMutableList()
        val idx = list.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        if (list[idx].qty <= 1) list.removeAt(idx) else list[idx] = list[idx].copy(qty = list[idx].qty - 1)
        _cart.value = list
    }

    fun clear() { _cart.value = emptyList() }

    fun total(): Double = _cart.value.orEmpty().sumOf { it.product.price * it.qty }

    /** Thanh toán. customer = null nghĩa là khách lẻ. */
    suspend fun checkout(
        customer: Customer?,
        staff: String,
        discount: Double = 0.0,
        paymentMethod: String = "Tiền mặt"
    ): CheckoutResult {
        val lines = _cart.value.orEmpty()
        if (lines.isEmpty()) return CheckoutResult(error = "Giỏ hàng trống")
        return try {
            var newId = 0L
            var newTotal = 0.0
            db.withTransaction {
                val fresh = lines.map { l ->
                    val p = productDao.getById(l.product.id)
                        ?: error("Sản phẩm \"${l.product.name}\" không còn tồn tại")
                    if (p.quantity < l.qty) error("\"${p.name}\" chỉ còn ${p.quantity}")
                    p to l.qty
                }
                val subtotal = fresh.sumOf { (p, q) -> p.price * q }
                val appliedDiscount = discount.coerceIn(0.0, subtotal)
                val total = subtotal - appliedDiscount
                val orderId = orderDao.insertOrder(
                    Order(
                        createdAt = System.currentTimeMillis(),
                        total = total,
                        discount = appliedDiscount,
                        paymentMethod = paymentMethod,
                        customerName = customer?.name ?: "",
                        staff = staff,
                        customerId = customer?.id ?: 0
                    )
                )
                orderDao.insertItems(
                    fresh.map { (p, q) ->
                        OrderItem(
                            orderId = orderId, productId = p.id,
                            productName = p.name, unitPrice = p.price,
                            quantity = q, costPrice = p.costPrice
                        )
                    }
                )
                fresh.forEach { (p, q) -> orderDao.reduceStock(p.id, q) }
                newId = orderId
                newTotal = total
            }
            _cart.value = emptyList()
            CheckoutResult(orderId = newId, total = newTotal)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            CheckoutResult(error = e.message ?: "Có lỗi khi thanh toán")
        } catch (e: Exception) {
            CheckoutResult(error = "Không thể lưu hóa đơn, vui lòng thử lại")
        }
    }
}