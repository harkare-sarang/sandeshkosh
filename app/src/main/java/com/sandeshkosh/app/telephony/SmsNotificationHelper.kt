package com.sandeshkosh.app.telephony

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Build
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import androidx.core.content.ContextCompat
import com.sandeshkosh.app.MainActivity
import com.sandeshkosh.app.R
import com.sandeshkosh.app.data.preferences.UserPreferencesDataStore
import com.sandeshkosh.app.domain.model.MinimalNotificationContent
import com.sandeshkosh.app.domain.model.NotificationFormatter
import com.sandeshkosh.app.domain.model.NotificationRoute
import com.sandeshkosh.app.domain.model.SmsCategory
import com.sandeshkosh.app.domain.model.TransactionTone
import com.sandeshkosh.app.domain.parser.FinanceParser
import com.sandeshkosh.app.domain.parser.OtpParser
import com.sandeshkosh.app.domain.parser.ParsedTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

data class IncomingSmsNotificationPayload(
    val messageId: Long,
    val threadId: Long,
    val address: String,
    val displayName: String,
    val body: String,
    val category: SmsCategory,
    val detectedOtp: String?,
    val subscriptionId: Int,
    val parsedTransaction: ParsedTransaction? = null,
)

@Singleton
class SmsNotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context,
    private val otpParser: OtpParser,
    private val financeParser: FinanceParser,
    private val preferences: UserPreferencesDataStore,
) {
    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val channels = listOf(
            NotificationChannel(
                CHANNEL_PERSONAL,
                "Personal Messages",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Messages from friends, family, and personal contacts"
            },
            NotificationChannel(
                CHANNEL_TRANSACTIONS_OTP,
                "Transactions & OTPs",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Bank alerts, UPI updates, and one-tap OTP notifications"
            },
            NotificationChannel(
                CHANNEL_PROMOTIONS,
                "Promotions & Offers",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Promotional SMS and coupon alerts"
            },
        )
        manager.createNotificationChannels(channels)
    }

    @SuppressLint("MissingPermission")
    fun showIncomingSmsNotification(payload: IncomingSmsNotificationPayload) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannels()

        val presentation = NotificationFormatter.format(
            address = payload.address,
            displayName = payload.displayName,
            body = payload.body,
            category = payload.category,
            preExtractedOtp = payload.detectedOtp,
            preParsedTransaction = payload.parsedTransaction,
            otpParser = otpParser,
            financeParser = financeParser,
        )

        val isRouteEnabled = runBlocking {
            when (presentation.route) {
                NotificationRoute.OTP,
                NotificationRoute.TRANSACTION,
                NotificationRoute.BILL_PAID,
                NotificationRoute.BILL_DUE,
                NotificationRoute.PRE_DEBIT,
                NotificationRoute.FAILED -> preferences.notifTxEnabled.first()
                NotificationRoute.PERSONAL -> preferences.notifPersonalEnabled.first()
                NotificationRoute.PROMOTION -> preferences.notifPromoEnabled.first()
            }
        }
        if (!isRouteEnabled) return

        val channelId = when (presentation.route) {
            NotificationRoute.OTP,
            NotificationRoute.TRANSACTION,
            NotificationRoute.BILL_PAID,
            NotificationRoute.BILL_DUE,
            NotificationRoute.PRE_DEBIT,
            NotificationRoute.FAILED -> CHANNEL_TRANSACTIONS_OTP
            NotificationRoute.PERSONAL -> CHANNEL_PERSONAL
            NotificationRoute.PROMOTION -> CHANNEL_PROMOTIONS
        }

        val notificationId = payload.threadId.toInt()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_THREAD_ID, payload.threadId)
            putExtra(EXTRA_THREAD_ADDRESS, payload.address)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sandeshkosh)
            .setColor(ContextCompat.getColor(context, R.color.brand_orange))
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setPriority(
                if (channelId == CHANNEL_PROMOTIONS) NotificationCompat.PRIORITY_LOW
                else NotificationCompat.PRIORITY_HIGH
            )

        if (presentation.isSensitivePrivacy && presentation.lockScreenPublicText != null) {
            val publicNotification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_sandeshkosh)
                .setColor(ContextCompat.getColor(context, R.color.brand_orange))
                .setContentTitle(context.getString(R.string.app_name))
                .setContentText(presentation.lockScreenPublicText)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .build()
            builder
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(publicNotification)
        }

        when (presentation.route) {
            NotificationRoute.OTP -> applyMinimalOtpViews(builder, presentation)
            NotificationRoute.TRANSACTION -> applyMinimalTransactionViews(builder, presentation)
            NotificationRoute.BILL_PAID,
            NotificationRoute.BILL_DUE,
            NotificationRoute.PRE_DEBIT,
            NotificationRoute.FAILED -> {
                builder
                    .setContentTitle(presentation.senderName)
                    .setContentText(presentation.collapsedHeadline)
                    .apply {
                        presentation.reconciledSubtitle?.let { setSubText(it) }
                    }
                    .setStyle(NotificationCompat.BigTextStyle().bigText(presentation.expandedBody))
            }
            NotificationRoute.PERSONAL,
            NotificationRoute.PROMOTION -> {
                builder
                    .setContentTitle(presentation.senderName)
                    .setContentText(presentation.collapsedHeadline)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(presentation.expandedBody))
            }
        }

        if (presentation.hasCopyOtpAction && !presentation.otpCode.isNullOrBlank()) {
            val copyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_COPY_OTP
                putExtra(NotificationActionReceiver.EXTRA_OTP, presentation.otpCode)
                putExtra(NotificationActionReceiver.EXTRA_MESSAGE_ID, payload.messageId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val copyPending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 1,
                copyIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.notif_copy_otp), copyPending)
        }

        if (presentation.hasMarkReadAction) {
            val markReadIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_MARK_READ
                putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, payload.threadId)
                putExtra(NotificationActionReceiver.EXTRA_MESSAGE_ID, payload.messageId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val markReadPending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 3,
                markReadIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.notif_mark_read), markReadPending)
        }

        if (presentation.hasDeleteAction) {
            val deleteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DELETE_SMS
                putExtra(NotificationActionReceiver.EXTRA_MESSAGE_ID, payload.messageId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val deletePending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 2,
                deleteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            builder.addAction(0, context.getString(R.string.notif_delete), deletePending)
        }

        if (presentation.hasInlineReplyAction) {
            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_TEXT_REPLY)
                .setLabel(context.getString(R.string.notif_reply))
                .build()
            val replyIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_INLINE_REPLY
                putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, payload.threadId)
                putExtra(NotificationActionReceiver.EXTRA_ADDRESS, payload.address)
                putExtra(NotificationActionReceiver.EXTRA_SUBSCRIPTION_ID, payload.subscriptionId)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            }
            val replyFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val replyPending = PendingIntent.getBroadcast(
                context,
                notificationId * 10 + 4,
                replyIntent,
                replyFlag,
            )
            val replyAction = NotificationCompat.Action.Builder(0, context.getString(R.string.notif_reply), replyPending)
                .addRemoteInput(remoteInput)
                .build()
            builder.addAction(replyAction)
        }

        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
    }

    private fun applyMinimalOtpViews(
        builder: NotificationCompat.Builder,
        presentation: MinimalNotificationContent,
    ) {
        val otpColor = ContextCompat.getColor(context, R.color.notif_otp_code)
        val fallbackHeadline = buildBoldColoredSpannable(presentation.collapsedHeadline, otpColor)

        val collapsed = RemoteViews(context.packageName, R.layout.notification_otp_collapsed).apply {
            setTextViewText(R.id.tv_notif_sender, presentation.senderName)
            setTextViewText(R.id.tv_notif_otp, presentation.collapsedHeadline)
        }
        val expanded = RemoteViews(context.packageName, R.layout.notification_otp_expanded).apply {
            setTextViewText(R.id.tv_notif_sender, presentation.senderName)
            setTextViewText(R.id.tv_notif_otp, presentation.collapsedHeadline)
            setTextViewText(R.id.tv_notif_body, presentation.expandedBody)
        }

        builder
            .setContentTitle(presentation.senderName)
            .setContentText(fallbackHeadline)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
    }

    private fun applyMinimalTransactionViews(
        builder: NotificationCompat.Builder,
        presentation: MinimalNotificationContent,
    ) {
        val amountColorRes = if (presentation.transactionTone == TransactionTone.DEBIT) {
            R.color.notif_debit_amount
        } else {
            R.color.notif_credit_amount
        }
        val amountColor = ContextCompat.getColor(context, amountColorRes)
        val fallbackHeadline = buildBoldColoredSpannable(presentation.collapsedHeadline, amountColor)

        val collapsed = RemoteViews(context.packageName, R.layout.notification_txn_collapsed).apply {
            setTextViewText(R.id.tv_notif_sender, presentation.senderName)
            setTextViewText(R.id.tv_notif_amount, presentation.collapsedHeadline)
            setTextColor(R.id.tv_notif_amount, amountColor)
        }
        val expanded = RemoteViews(context.packageName, R.layout.notification_txn_expanded).apply {
            setTextViewText(R.id.tv_notif_sender, presentation.senderName)
            setTextViewText(R.id.tv_notif_amount, presentation.collapsedHeadline)
            setTextColor(R.id.tv_notif_amount, amountColor)
            setTextViewText(R.id.tv_notif_body, presentation.expandedBody)
        }

        builder
            .setContentTitle(presentation.senderName)
            .setContentText(fallbackHeadline)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
    }

    private fun buildBoldColoredSpannable(text: String, color: Int): SpannableString =
        SpannableString(text).apply {
            setSpan(StyleSpan(Typeface.BOLD), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            setSpan(ForegroundColorSpan(color), 0, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }

    fun cancelNotification(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    companion object {
        const val CHANNEL_PERSONAL = "sandesh_personal"
        const val CHANNEL_TRANSACTIONS_OTP = "sandesh_transactions_otp"
        const val CHANNEL_PROMOTIONS = "sandesh_promotions"

        const val EXTRA_THREAD_ID = "extra_open_thread_id"
        const val EXTRA_THREAD_ADDRESS = "extra_open_thread_address"
    }
}
