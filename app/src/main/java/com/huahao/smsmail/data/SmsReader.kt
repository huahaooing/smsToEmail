package com.huahao.smsmail.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 一条短信。index 为 1 起始的序号，用于邮件正文与列表展示。
 */
data class SmsItem(
    val index: Int,
    val address: String,
    val body: String,
    val timestamp: Long
) {
    val dateText: String
        get() = formatTime(timestamp)

    companion object {
        private val TIME_FORMAT = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA)

        fun formatTime(millis: Long): String = synchronized(TIME_FORMAT) {
            TIME_FORMAT.format(Date(millis))
        }
    }
}

/**
 * 通过系统短信收件箱（Telephony.Sms.Inbox）读取最近的短信。
 */
object SmsReader {

    private const val TAG = "SmsReader"

    const val DEFAULT_LIMIT = 10

    fun hasReadSmsPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED

    /**
     * 读取最近 [limit] 条短信，按时间倒序，序号从 1 开始。
     * 无权限、查询被系统拒绝或数据异常时返回空列表，绝不向上抛异常。
     */
    fun readLatest(context: Context, limit: Int = DEFAULT_LIMIT): List<SmsItem> {
        if (!hasReadSmsPermission(context)) return emptyList()

        return runCatching { queryLatest(context, limit) }
            .onFailure { Log.w(TAG, "readLatest failed: ${it.javaClass.simpleName} ${it.message}") }
            .getOrDefault(emptyList())
    }

    private fun queryLatest(context: Context, limit: Int): List<SmsItem> {
        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        val items = mutableListOf<SmsItem>()
        val cursor = context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        )

        cursor?.use { c ->
            val addressIndex = c.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIndex = c.getColumnIndex(Telephony.Sms.BODY)
            val dateIndex = c.getColumnIndex(Telephony.Sms.DATE)

            var position = 0
            while (position < limit && c.moveToNext()) {
                val address = if (addressIndex >= 0) c.getString(addressIndex) else null
                val body = if (bodyIndex >= 0) c.getString(bodyIndex) else null
                val date = if (dateIndex >= 0) c.getLong(dateIndex) else 0L

                items += SmsItem(
                    index = position + 1,
                    address = address?.takeIf { it.isNotBlank() } ?: "未知号码",
                    body = body ?: "",
                    timestamp = date
                )
                position++
            }
        }

        return items
    }
}
