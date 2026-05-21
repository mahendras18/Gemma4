package com.example.aiassistantapp.data.cache

import androidx.room.TypeConverter
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AiCacheTypeConverters {
    @TypeConverter
    fun floatArrayToBytes(value: FloatArray?): ByteArray? {
        if (value == null) return null
        val bb = ByteBuffer.allocate(value.size * 4).order(ByteOrder.LITTLE_ENDIAN)
        for (f in value) bb.putFloat(f)
        return bb.array()
    }

    @TypeConverter
    fun bytesToFloatArray(value: ByteArray?): FloatArray? {
        if (value == null) return null
        if (value.size % 4 != 0) return null
        val bb = ByteBuffer.wrap(value).order(ByteOrder.LITTLE_ENDIAN)
        val out = FloatArray(value.size / 4)
        for (i in out.indices) out[i] = bb.getFloat()
        return out
    }
}

