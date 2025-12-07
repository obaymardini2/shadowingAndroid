package com.example.shadowingandroid.data

import androidx.room.TypeConverter
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class Converters {
    private val gson = Gson()

    @TypeConverter
    fun fromVocabList(value: List<VocabItem>?): String? {
        return if (value == null) null else gson.toJson(value)
    }

    @TypeConverter
    fun toVocabList(value: String?): List<VocabItem>? {
        return if (value == null) null else {
            val type = object : TypeToken<List<VocabItem>>() {}.type
            gson.fromJson(value, type)
        }
    }
}


