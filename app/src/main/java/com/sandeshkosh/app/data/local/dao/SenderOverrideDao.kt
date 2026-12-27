package com.sandeshkosh.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sandeshkosh.app.data.local.entity.SenderOverrideEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SenderOverrideDao {
    @Query("SELECT * FROM sender_overrides")
    fun observeAll(): Flow<List<SenderOverrideEntity>>

    @Query("SELECT * FROM sender_overrides")
    suspend fun getAllOnce(): List<SenderOverrideEntity>

    @Query("SELECT * FROM sender_overrides WHERE isBlocked = 1 ORDER BY updatedAt DESC")
    fun observeBlocked(): Flow<List<SenderOverrideEntity>>

    @Query("SELECT * FROM sender_overrides WHERE normalizedSender = :sender LIMIT 1")
    suspend fun getBySender(sender: String): SenderOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(overrideEntity: SenderOverrideEntity)
}
