package com.sandeshkosh.app.data.local

import androidx.room.TypeConverter
import com.sandeshkosh.app.domain.model.SmsCategory

class Converters {
    @TypeConverter
    fun fromSmsCategory(value: SmsCategory): String = value.name

    @TypeConverter
    fun toSmsCategory(value: String): SmsCategory =
        runCatching { SmsCategory.valueOf(value) }.getOrDefault(SmsCategory.PERSONAL)
}
