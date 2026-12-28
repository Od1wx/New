package com.hayat.subscribermanager.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * يمثل مشترك واحد في النظام.
 *
 * name        : اسم المشترك (الاسم الكامل)
 * username    : اسم المستخدم (اليوزر) الخاص به
 * password    : كلمة سر اليوزر
 * isActive    : هل الاشتراك مفعل حاليًا أو منتهي
 * expiryDate  : تاريخ انتهاء الاشتراك (نص بصيغة yyyy-MM-dd)، اختياري
 * isOnline    : هل المشترك متصل الآن (أونلاين) أو غير متصل (أوفلاين)
 * notes       : ملاحظات إضافية اختيارية
 */
@Entity(tableName = "subscribers")
data class Subscriber(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val username: String,
    val password: String,
    val isActive: Boolean = true,
    val expiryDate: String? = null,
    val isOnline: Boolean = false,
    val notes: String? = null
)
