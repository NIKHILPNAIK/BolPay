package com.bolpay.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PaymentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Query("SELECT * FROM payments ORDER BY timestamp DESC")
    fun getAll(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<PaymentEntity>>

    @Query("SELECT COUNT(*) FROM payments")
    fun observeCount(): Flow<Int>

    @Query(
        """
        SELECT * FROM payments
        WHERE COALESCE(sender_name, '') LIKE '%' || :query || '%'
           OR amount LIKE '%' || :query || '%'
           OR app_name LIKE '%' || :query || '%'
           OR raw_message LIKE '%' || :query || '%'
        ORDER BY timestamp DESC
        LIMIT :limit
        """
    )
    fun searchRecent(query: String, limit: Int): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC")
    suspend fun getAllOnce(): List<PaymentEntity>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecent(limit: Int): List<PaymentEntity>

    @Query("SELECT * FROM payments ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatest(): PaymentEntity?

    @Query(
        """
        SELECT COALESCE(SUM(
            CAST(
                REPLACE(
                    REPLACE(
                        REPLACE(amount, '₹', ''),
                        ',', ''
                    ),
                    ' ', ''
                ) AS REAL
            )
        ), 0)
        FROM payments
        WHERE date(timestamp / 1000, 'unixepoch', 'localtime') = date('now', 'localtime')
        """
    )
    suspend fun getTodayTotal(): Double

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM payments WHERE timestamp < :cutoffMillis")
    suspend fun deleteOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM payments")
    suspend fun deleteAll()
}
