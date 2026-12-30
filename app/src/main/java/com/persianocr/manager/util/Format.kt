package com.persianocr.manager.util

/** ابزارهای قالب‌بندی اعداد فارسی */
object Format {

    private val digits = mapOf(
        '0' to '۰', '1' to '۱', '2' to '۲', '3' to '۳', '4' to '۴',
        '5' to '۵', '6' to '۶', '7' to '۷', '8' to '۸', '9' to '۹'
    )

    /** تبدیل ارقام لاتین به فارسی */
    fun faDigits(value: String): String = value.map { digits[it] ?: it }.joinToString("")

    fun faDigits(value: Int): String = faDigits(value.toString())

    /** قالب‌بندی حجم فایل */
    fun bytes(value: Long): String {
        val kb = value / 1024.0
        return if (kb < 1024) {
            "${faDigits(kb.toInt().toString())} کیلوبایت"
        } else {
            val mb = (kb / 1024.0 * 10).toInt() / 10.0
            "${faDigits(mb.toString())} مگابایت"
        }
    }
}
