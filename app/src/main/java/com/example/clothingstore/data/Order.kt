package com.example.clothingstore.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "orders")
data class Order(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val total: Double,
    val customerName: String = "",
    val staff: String = "",
    val customerId: Long = 0,      // 0 = khách lẻ
    val discount: Double = 0.0,    // số tiền đã giảm (total là số tiền sau giảm)
    val paymentMethod: String = "Tiền mặt"
)

@Entity(tableName = "order_items", indices = [Index("orderId")])
data class OrderItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val orderId: Long,
    val productId: Int,
    val productName: String,
    val unitPrice: Double,
    val quantity: Int,
    val costPrice: Double = 0.0    // giá nhập lúc bán
)

data class TopProduct(val name: String, val qty: Int)