package com.hayat.subscribermanager.sas

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** يقرأ "yyyy-MM-dd HH:mm:ss" أو "yyyy-MM-dd" (ينتهي بآخر اليوم). */
fun parseExpiry(value: String?): Date? {
    val text = value?.trim().orEmpty()
    val pattern = when (text.length) {
        19 -> "yyyy-MM-dd HH:mm:ss"
        10 -> "yyyy-MM-dd"
        else -> return null
    }
    val format = SimpleDateFormat(pattern, Locale.US).apply { isLenient = false }
    val date = runCatching { format.parse(text) }.getOrNull() ?: return null
    return if (text.length == 10) Date(date.time + 24L * 60 * 60 * 1000) else date
}
