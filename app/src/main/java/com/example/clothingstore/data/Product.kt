package com.example.clothingstore.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: String,
    val size: String,
    val color: String,
    val price: Double,
    val quantity: Int,
    val costPrice: Double = 0.0,   // giá nhập
    val imagePath: String = ""     // đường dẫn ảnh trong bộ nhớ app
)