package com.huahao.smsmail.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

enum class SendStatus { SUCCESS, FAILED }

/**
 * 一条发送记录：序号、发送时间、状态。
 */
data class SendRecord(
    val seq: Int,
    val sentAt: Long,
    val status: SendStatus,
    val detail: String
) {
    val timeText: String get() = SmsItem.formatTime(sentAt)
}

/**
 * 用 SharedPreferences + JSON 持久化发送记录，重启后仍然保留。
 */
class SendRecordStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)

    fun load(): List<SendRecord> {
        val raw = prefs.getString(KEY_RECORDS, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        SendRecord(
                            seq = obj.optInt("seq", i + 1),
                            sentAt = obj.optLong("sentAt", 0L),
                            status = if (obj.optString("status") == "SUCCESS") {
                                SendStatus.SUCCESS
                            } else {
                                SendStatus.FAILED
                            },
                            detail = obj.optString("detail", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    /** 追加一条记录（新的在最前面），返回最新列表。 */
    fun append(record: SendRecord): List<SendRecord> {
        val current = load()
        val updated = (listOf(record) + current).take(MAX_RECORDS)
        save(updated)
        return updated
    }

    fun nextSeq(): Int = (load().maxOfOrNull { it.seq } ?: 0) + 1

    private fun save(records: List<SendRecord>) {
        val array = JSONArray()
        records.forEach { record ->
            array.put(
                JSONObject().apply {
                    put("seq", record.seq)
                    put("sentAt", record.sentAt)
                    put("status", record.status.name)
                    put("detail", record.detail)
                }
            )
        }
        prefs.edit().putString(KEY_RECORDS, array.toString()).apply()
    }

    private companion object {
        const val PREF_NAME = "sms_mail_records"
        const val KEY_RECORDS = "records"
        const val MAX_RECORDS = 100
    }
}
