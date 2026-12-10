package com.example.clothingstore.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY id DESC")
    fun getAll(): Flow<List<Product>>

    @Query(
        """SELECT * FROM products
           WHERE name LIKE '%' || :keyword || '%'
              OR category LIKE '%' || :keyword || '%'
           ORDER BY id DESC"""
    )
    fun search(keyword: String): Flow<List<Product>>

    @Query("SELECT * FROM products")
    suspend fun getAllOnce(): List<Product>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Int): Product?

    @Insert
    suspend fun insert(product: Product)

    @Insert
    suspend fun insertAll(products: List<Product>)

    @Update
    suspend fun update(product: Product)

    @Delete
    suspend fun delete(product: Product)

    @Query("UPDATE products SET quantity = quantity + :qty WHERE id = :id")
    suspend fun addStock(id: Int, qty: Int)

    @Query("UPDATE products SET costPrice = :cost WHERE id = :id")
    suspend fun updateCost(id: Int, cost: Double)
}