package com.sandeshkosh.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.sandeshkosh.app.data.local.SandeshKoshDatabase
import com.sandeshkosh.app.data.local.dao.CreditCardLimitDao
import com.sandeshkosh.app.data.local.dao.CustomRuleDao
import com.sandeshkosh.app.data.local.dao.FinancialTransactionDao
import com.sandeshkosh.app.data.local.dao.OfferDao
import com.sandeshkosh.app.data.local.dao.ReminderDao
import com.sandeshkosh.app.data.local.dao.SenderOverrideDao
import com.sandeshkosh.app.data.local.dao.SmsMessageDao
import com.sandeshkosh.app.data.local.dao.SmsThreadDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    private val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE reminders ADD COLUMN canonicalKey TEXT")
            db.execSQL("ALTER TABLE reminders ADD COLUMN billerCategory TEXT")
            db.execSQL("ALTER TABLE reminders ADD COLUMN actualBillerName TEXT")
            db.execSQL("ALTER TABLE reminders ADD COLUMN accountIdentifier TEXT")
            db.execSQL("ALTER TABLE reminders ADD COLUMN minimumDuePaise INTEGER")
            db.execSQL("ALTER TABLE reminders ADD COLUMN dueDateMillis INTEGER")
            db.execSQL("ALTER TABLE reminders ADD COLUMN status TEXT NOT NULL DEFAULT 'UPCOMING'")
            db.execSQL("ALTER TABLE reminders ADD COLUMN sourceSmsIds TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE reminders ADD COLUMN viaAggregators TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE reminders ADD COLUMN isDirectBillerSource INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE reminders ADD COLUMN paidTimestampMillis INTEGER")
            db.execSQL("ALTER TABLE reminders ADD COLUMN paymentConfirmationSmsId INTEGER")
            db.execSQL("UPDATE reminders SET status = 'PAID' WHERE isCompleted = 1")
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_reminders_canonicalKey ON reminders(canonicalKey)")
        }
    }

    private val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE reminders ADD COLUMN paidAmount REAL NOT NULL DEFAULT 0.0")
            db.execSQL("ALTER TABLE reminders ADD COLUMN paidAt INTEGER")
            db.execSQL("UPDATE reminders SET paidAt = paidTimestampMillis WHERE paidTimestampMillis IS NOT NULL")
            db.execSQL("ALTER TABLE financial_transactions ADD COLUMN isBillSettlement INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE financial_transactions ADD COLUMN isInternalTransfer INTEGER NOT NULL DEFAULT 0")
        }
    }

    private val MIGRATION_6_7 = object : Migration(6, 7) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE sms_messages ADD COLUMN partsTotal INTEGER NOT NULL DEFAULT 1")
            db.execSQL("ALTER TABLE sms_messages ADD COLUMN partsSucceeded INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE sms_messages ADD COLUMN partsFailed INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE sms_messages ADD COLUMN sendErrorCode INTEGER")
        }
    }

    private val MIGRATION_7_8 = object : Migration(7, 8) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `credit_card_limits` (
                    `accountKey` TEXT NOT NULL,
                    `manualTotalLimitPaise` INTEGER NOT NULL,
                    `updatedAtMillis` INTEGER NOT NULL,
                    PRIMARY KEY(`accountKey`)
                )
                """.trimIndent()
            )
        }
    }

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): SandeshKoshDatabase =
        Room.databaseBuilder(
            context,
            SandeshKoshDatabase::class.java,
            SandeshKoshDatabase.DATABASE_NAME,
        )
            .addMigrations(MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
            .build()

    @Provides
    fun provideSmsThreadDao(db: SandeshKoshDatabase): SmsThreadDao = db.smsThreadDao()

    @Provides
    fun provideSmsMessageDao(db: SandeshKoshDatabase): SmsMessageDao = db.smsMessageDao()

    @Provides
    fun provideSenderOverrideDao(db: SandeshKoshDatabase): SenderOverrideDao = db.senderOverrideDao()

    @Provides
    fun provideFinancialTransactionDao(db: SandeshKoshDatabase): FinancialTransactionDao = db.financialTransactionDao()

    @Provides
    fun provideReminderDao(db: SandeshKoshDatabase): ReminderDao = db.reminderDao()

    @Provides
    fun provideOfferDao(db: SandeshKoshDatabase): OfferDao = db.offerDao()

    @Provides
    fun provideCustomRuleDao(db: SandeshKoshDatabase): CustomRuleDao = db.customRuleDao()

    @Provides
    fun provideCreditCardLimitDao(db: SandeshKoshDatabase): CreditCardLimitDao = db.creditCardLimitDao()
}
