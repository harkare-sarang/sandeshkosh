package com.sandeshkosh.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.sandeshkosh.app.data.local.dao.CreditCardLimitDao
import com.sandeshkosh.app.data.local.dao.CustomRuleDao
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.OfferDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SenderOverrideDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import com.sandeshkosh.app.data.local.entity.CreditCardLimitEntity
import com.sandeshkosh.app.data.local.entity.CustomRuleEntity
import com.sandeshkosh.app.data.local.entity.FinancialTransactionEntity
import com.sandeshkosh.app.data.local.entity.OfferEntity
import com.sandeshkosh.app.data.local.entity.ReminderEntity
import com.sandeshkosh.app.data.local.entity.SenderOverrideEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageEntity
import com.sandeshkosh.app.data.local.entity.SmsMessageFtsEntity
import com.sandeshkosh.app.data.local.entity.SmsThreadEntity

@Database(
    entities = [
        SmsThreadEntity::class,
        SmsMessageEntity::class,
        SmsMessageFtsEntity::class,
        SenderOverrideEntity::class,
        FinancialTransactionEntity::class,
        ReminderEntity::class,
        OfferEntity::class,
        CustomRuleEntity::class,
        CreditCardLimitEntity::class,
    ],
    version = 8,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class SandeshKoshDatabase : RoomDatabase() {
    abstract fun smsThreadDao(): SmsThreadDao
    abstract fun smsMessageDao(): SmsMessageDao
    abstract fun senderOverrideDao(): SenderOverrideDao
    abstract fun financialTransactionDao(): FinancialTransactionDao
    abstract fun reminderDao(): ReminderDao
    abstract fun offerDao(): OfferDao
    abstract fun customRuleDao(): CustomRuleDao
    abstract fun creditCardLimitDao(): CreditCardLimitDao

    companion object {
        const val DATABASE_NAME = "sandeshkosh_db"
    }
}
