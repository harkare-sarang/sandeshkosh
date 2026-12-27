package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.Fts4

@Fts4(contentEntity = SmsMessageEntity::class)
@Entity(tableName = "sms_messages_fts")
data class SmsMessageFtsEntity(
    val body: String,
    val address: String,
)
