package com.qingjian.checkin.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** 日期工具：统一用 yyyy-MM-dd 作为 key，字典序即可比较 */
object Dates {
    private val iso = SimpleDateFormat("yyyy-MM-dd", Locale.CHINA)
    private val stamp = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
    private val weekNames = arrayOf("周日", "周一", "周二", "周三", "周四", "周五", "周六")

    @Synchronized
    fun today(): String = iso.format(Date())

    @Synchronized
    fun addDays(date: String, delta: Int): String {
        val c = Calendar.getInstance()
        c.time = try {
            iso.parse(date)
        } catch (e: Exception) {
            Date()
        } ?: Date()
        c.add(Calendar.DAY_OF_YEAR, delta)
        return iso.format(c.time)
    }

    @Synchronized
    fun prettyToday(): String {
        val c = Calendar.getInstance()
        return "${c.get(Calendar.MONTH) + 1}月${c.get(Calendar.DAY_OF_MONTH)}日 ${weekNames[c.get(Calendar.DAY_OF_WEEK) - 1]}"
    }

    @Synchronized
    fun weekday(date: String): String {
        val c = Calendar.getInstance()
        c.time = try {
            iso.parse(date)
        } catch (e: Exception) {
            return ""
        } ?: return ""
        return weekNames[c.get(Calendar.DAY_OF_WEEK) - 1]
    }

    @Synchronized
    fun shortTime(ms: Long): String = stamp.format(Date(ms))
}
