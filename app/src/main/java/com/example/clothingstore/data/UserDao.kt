package com.example.clothingstore.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun findByUsername(username: String): User?

    @Insert
    suspend fun insert(user: User): Long

    @Query("UPDATE users SET passwordHash = :hash WHERE id = :id")
    suspend fun updatePassword(id: Long, hash: String)
}