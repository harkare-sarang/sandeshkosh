package com.sandeshkosh.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY dueTimestamp DESC")
    fun observeUpcoming(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 1 ORDER BY dueTimestamp DESC")
    fun observePast(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE reminderType = 'BILL' AND status IN ('UPCOMING', 'OVERDUE', 'PARTIALLY_PAID')")
    suspend fun getUpcomingBillRemindersOnce(): List<ReminderEntity>

    @Query("SELECT * FROM reminders")
    suspend fun getAllOnce(): List<ReminderEntity>

    @Query("SELECT COUNT(*) FROM reminders")
    fun observeCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<ReminderEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnoreSingle(item: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSingle(item: ReminderEntity): Long

    @Update
    suspend fun updateReminder(item: ReminderEntity)

    @Query("UPDATE reminders SET isCompleted = :completed, status = :status, paidTimestampMillis = :paidTs WHERE id = :id")
    suspend fun setCompletedWithStatus(id: Long, completed: Boolean, status: String, paidTs: Long?)

    @Query("DELETE FROM reminders WHERE reminderType != 'CUSTOM'")
    suspend fun deleteAutoExtractedReminders()
}
