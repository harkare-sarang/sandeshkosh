package com.sandeshkosh.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sandeshkosh.app.data.local.entity.CreditCardLimitEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CreditCardLimitDao {
    @Query("SELECT * FROM credit_card_limits")
    fun observeAll(): Flow<List<CreditCardLimitEntity>>

    @Query("SELECT * FROM credit_card_limits WHERE accountKey = :accountKey LIMIT 1")
    fun observeForAccount(accountKey: String): Flow<CreditCardLimitEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CreditCardLimitEntity)

    @Query("DELETE FROM credit_card_limits WHERE accountKey = :accountKey")
    suspend fun deleteForAccount(accountKey: String)
}
