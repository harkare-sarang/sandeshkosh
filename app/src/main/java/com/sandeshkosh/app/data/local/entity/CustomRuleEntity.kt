package com.sandeshkosh.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.sandeshkosh.app.domain.model.SmsCategory

@Entity(tableName = "custom_rules")
data class CustomRuleEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val keyword: String,
    val targetCategory: SmsCategory,
    val createBillReminder: Boolean = false,
    val isEnabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)
