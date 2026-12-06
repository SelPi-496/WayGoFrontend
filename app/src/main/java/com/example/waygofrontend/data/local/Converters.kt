package com.example.waygofrontend.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromStringList(list: List<String>?): String =
        list?.filter { it.isNotBlank() }?.joinToString(",") ?: ""

    @TypeConverter
    fun toStringList(data: String?): List<String> =
        if (data.isNullOrBlank()) emptyList() else data.split(",").filter { it.isNotBlank() }
}
