package com.example.clothingstore.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomerDao {
    @Insert
    suspend fun insert(customer: Customer): Long

    @Update
    suspend fun update(customer: Customer)

    @Delete
    suspend fun delete(customer: Customer)

    @Query("SELECT * FROM customers ORDER BY name")
    suspend fun getAllOnce(): List<Customer>

    @Query("SELECT * FROM customers WHERE phone = :phone AND phone != '' LIMIT 1")
    suspend fun findByPhone(phone: String): Customer?

    @Query("SELECT * FROM customers WHERE name = :name LIMIT 1")
    suspend fun findByName(name: String): Customer?

    @Query(
        """SELECT c.id AS id, c.name AS name, c.phone AS phone, c.address AS address,
                  COUNT(o.id) AS orderCount, COALESCE(SUM(o.total), 0.0) AS totalSpent
           FROM customers c LEFT JOIN orders o ON o.customerId = c.id
           GROUP BY c.id
           ORDER BY c.name"""
    )
    fun getSummaries(): Flow<List<CustomerSummary>>
}