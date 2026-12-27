package com.sandeshkosh.app.di

import android.content.Context
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.OtpParser
import com.sandeshkosh.app.domain.parser.ReminderParser
import com.sandeshkosh.app.domain.parser.SmsClassifier
import com.sandeshkosh.app.domain.parser.bill.BillReminderPipeline
import com.sandeshkosh.app.domain.parser.bill.BillerResolver
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ParserModule {

    @Provides
    @Singleton
    fun provideSmsClassifier(@ApplicationContext context: Context): SmsClassifier =
        context.assets.open("rules/dlt_senders.json").use { stream ->
            SmsClassifier.fromStream(stream)
        }

    @Provides
    @Singleton
    fun provideOtpParser(@ApplicationContext context: Context): OtpParser =
        context.assets.open("rules/otp_patterns.json").use { stream ->
            OtpParser.fromStream(stream)
        }

    @Provides
    @Singleton
    fun provideFinanceParser(@ApplicationContext context: Context): FinanceParser =
        context.assets.open("rules/bank_patterns.json").use { stream ->
            FinanceParser.fromStream(stream)
        }

    @Provides
    @Singleton
    fun provideReminderParser(@ApplicationContext context: Context): ReminderParser =
        context.assets.open("rules/reminder_patterns.json").use { stream ->
            ReminderParser.fromStream(stream)
        }

    @Provides
    @Singleton
    fun provideBillerResolver(@ApplicationContext context: Context): BillerResolver =
        context.assets.open("rules/biller_registry.json").use { stream ->
            BillerResolver.fromStream(stream)
        }

    @Provides
    @Singleton
    fun provideBillReminderPipeline(billerResolver: BillerResolver): BillReminderPipeline =
        BillReminderPipeline(billerResolver)
}
