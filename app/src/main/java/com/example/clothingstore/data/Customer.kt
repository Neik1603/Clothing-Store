package com.example.clothingstore.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "customers")
data class Customer(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String = "",
    val address: String = ""
)

data class CustomerSummary(
    val id: Long,
    val name: String,
    val phone: String,
    val address: String,
    val orderCount: Int,
    val totalSpent: Double
)