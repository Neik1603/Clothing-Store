package com.example.clothingstore.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CategoryRevenue(val catName: String, val amount: Double)

@Dao
interface OrderDao {
    @Insert
    suspend fun insertOrder(order: Order): Long

    @Insert
    suspend fun insertItems(items: List<OrderItem>)

    @Query("UPDATE products SET quantity = quantity - :qty WHERE id = :productId")
    suspend fun reduceStock(productId: Int, qty: Int)

    @Query("SELECT * FROM orders ORDER BY createdAt DESC")
    fun getAllOrders(): Flow<List<Order>>

    @Query("SELECT * FROM order_items WHERE orderId = :orderId")
    suspend fun itemsOf(orderId: Long): List<OrderItem>

    @Query("DELETE FROM order_items WHERE orderId = :orderId")
    suspend fun deleteItemsOf(orderId: Long)

    @Query("DELETE FROM orders WHERE id = :orderId")
    suspend fun deleteOrder(orderId: Long)

    @Query("SELECT * FROM orders WHERE customerId = :customerId ORDER BY createdAt DESC")
    suspend fun ordersOfCustomer(customerId: Long): List<Order>

    // ---- Thống kê dạng Flow (dùng cho Trang chủ) ----
    @Query("SELECT COALESCE(SUM(total), 0.0) FROM orders WHERE createdAt >= :from")
    fun revenueSince(from: Long): Flow<Double>

    @Query(
        """SELECT COALESCE(SUM((oi.unitPrice - oi.costPrice) * oi.quantity), 0.0)
                  - (SELECT COALESCE(SUM(discount), 0.0) FROM orders WHERE createdAt >= :from)
           FROM order_items oi INNER JOIN orders o ON o.id = oi.orderId
           WHERE o.createdAt >= :from"""
    )
    fun profitSince(from: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM orders WHERE createdAt >= :from")
    fun orderCountSince(from: Long): Flow<Int>

    @Query(
        """SELECT oi.productName AS name, SUM(oi.quantity) AS qty
           FROM order_items oi INNER JOIN orders o ON o.id = oi.orderId
           WHERE o.createdAt >= :from
           GROUP BY oi.productName
           ORDER BY qty DESC LIMIT 5"""
    )
    fun topProductsSince(from: Long): Flow<List<TopProduct>>

    // ---- Thống kê theo khoảng [from, to) (dùng cho màn Thống kê) ----
    @Query("SELECT COALESCE(SUM(total), 0.0) FROM orders WHERE createdAt >= :from AND createdAt < :to")
    suspend fun revenueBetween(from: Long, to: Long): Double

    @Query(
        """SELECT COALESCE(SUM((oi.unitPrice - oi.costPrice) * oi.quantity), 0.0)
                  - (SELECT COALESCE(SUM(discount), 0.0) FROM orders
                     WHERE createdAt >= :from AND createdAt < :to)
           FROM order_items oi INNER JOIN orders o ON o.id = oi.orderId
           WHERE o.createdAt >= :from AND o.createdAt < :to"""
    )
    suspend fun profitBetween(from: Long, to: Long): Double

    @Query("SELECT COUNT(*) FROM orders WHERE createdAt >= :from AND createdAt < :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM orders WHERE createdAt >= :from AND createdAt < :to")
    suspend fun ordersBetween(from: Long, to: Long): List<Order>

    @Query(
        """SELECT oi.productName AS name, SUM(oi.quantity) AS qty
           FROM order_items oi INNER JOIN orders o ON o.id = oi.orderId
           WHERE o.createdAt >= :from AND o.createdAt < :to
           GROUP BY oi.productName
           ORDER BY qty DESC LIMIT 5"""
    )
    suspend fun topProductsBetween(from: Long, to: Long): List<TopProduct>

    @Query(
        """SELECT COALESCE(NULLIF(TRIM(p.category), ''), 'Khác') AS catName,
                  SUM(oi.unitPrice * oi.quantity) AS amount
           FROM order_items oi
           INNER JOIN orders o ON o.id = oi.orderId
           LEFT JOIN products p ON p.id = oi.productId
           WHERE o.createdAt >= :from AND o.createdAt < :to
           GROUP BY catName
           ORDER BY amount DESC LIMIT 6"""
    )
    suspend fun revenueByCategory(from: Long, to: Long): List<CategoryRevenue>
}