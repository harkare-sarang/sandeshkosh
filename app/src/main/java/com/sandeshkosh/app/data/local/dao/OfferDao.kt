package com.sandeshkosh.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.sandeshkosh.app.data.local.entity.OfferEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface OfferDao {
    @Query(
        """
        SELECT * FROM offers
        WHERE (:category IS NULL OR category = :category)
        ORDER BY timestamp DESC
        """
    )
    fun observeOffers(category: String?): Flow<List<OfferEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<OfferEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreSingle(item: OfferEntity)
}
