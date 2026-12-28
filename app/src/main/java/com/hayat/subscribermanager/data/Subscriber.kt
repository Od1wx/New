package com.hayat.subscribermanager.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.hayat.subscribermanager.sas.parseExpiry
import java.util.Date

/**
 * مشترك واحد. الاسم والانتهاء وحالة الاتصال تنجلب من بوابة حياة باليوزر والباسورد.
 */
@Entity(tableName = "subscribers")
data class Subscriber(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val username: String,
    val password: String,
    val isActive: Boolean = false,
    val expiryDate: String? = null,
    val isOnline: Boolean = false,
    val notes: String? = null,
    @ColumnInfo(defaultValue = "0")
    val onlineKnown: Boolean = false,
    val lastSync: String? = null,
    val syncError: String? = null
) {
    /** مفعل أو مخلص حسب تاريخ الانتهاء، و null إذا التاريخ غير معروف. */
    fun activeNow(now: Date = Date()): Boolean? = parseExpiry(expiryDate)?.after(now)

    fun onlineNow(): Boolean? = if (onlineKnown) isOnline else null
}
