package com.huahao.smsmail.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.huahao.smsmail.data.SendRecord
import com.huahao.smsmail.data.SendRecordStore
import com.huahao.smsmail.data.SendStatus
import com.huahao.smsmail.data.SmsReader
import com.huahao.smsmail.mail.EmailBuilder
import com.huahao.smsmail.mail.MailSender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SmsMailUiState(
    val hasPermission: Boolean = false,
    val sending: Boolean = false,
    val smsCount: Int = 0,
    val records: List<SendRecord> = emptyList(),
    val message: String? = null,
    val messageId: Long = 0L
)

class SmsMailViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val TAG = "SmsMailViewModel"
    }

    private val store = SendRecordStore(application)

    private val _state = MutableStateFlow(
        SmsMailUiState(
            hasPermission = SmsReader.hasReadSmsPermission(application),
            records = store.load()
        )
    )
    val state: StateFlow<SmsMailUiState> = _state.asStateFlow()

    private var autoSendTriggered = false

    /** 首屏：已授权则自动执行一次「读取短信 → 发送邮件」。 */
    fun start() {
        if (_state.value.hasPermission) {
            triggerAutoSend()
        }
    }

    fun onPermissionResult(granted: Boolean) {
        _state.update { it.copy(hasPermission = granted) }
        if (granted) {
            triggerAutoSend()
        } else {
            showMessage("未获得短信读取权限，无法整理短信内容")
        }
    }

    fun onSendClick() {
        if (!_state.value.hasPermission) {
            showMessage("请先授予短信读取权限")
            return
        }
        sendNow()
    }

    fun consumeMessage() {
        _state.update { it.copy(message = null) }
    }

    private fun triggerAutoSend() {
        if (autoSendTriggered) return
        autoSendTriggered = true
        sendNow()
    }

    private fun sendNow() {
        if (_state.value.sending) return

        viewModelScope.launch {
            _state.update { it.copy(sending = true) }

            try {
                val context = getApplication<Application>()
                val items = withContext(Dispatchers.IO) { SmsReader.readLatest(context) }

                if (items.isEmpty()) {
                    _state.update { it.copy(sending = false, smsCount = 0) }
                    showMessage("未读取到短信，请确认手机中有短信记录")
                    return@launch
                }

                val html = EmailBuilder.buildHtml(items)
                val subject = EmailBuilder.buildSubject(items)
                val result = MailSender.sendHtmlEmail(subject, html)

                val record = result.fold(
                    onSuccess = {
                        SendRecord(
                            seq = store.nextSeq(),
                            sentAt = System.currentTimeMillis(),
                            status = SendStatus.SUCCESS,
                            detail = "已发送 ${items.size} 条短信至 ${MailSender.mailTo}"
                        )
                    },
                    onFailure = { error ->
                        SendRecord(
                            seq = store.nextSeq(),
                            sentAt = System.currentTimeMillis(),
                            status = SendStatus.FAILED,
                            detail = MailSender.describeError(error)
                        )
                    }
                )

                val records = withContext(Dispatchers.IO) { store.append(record) }

                _state.update {
                    it.copy(
                        sending = false,
                        smsCount = items.size,
                        records = records
                    )
                }

                showMessage(
                    result.fold(
                        onSuccess = { "已发送 ${items.size} 条短信至 ${MailSender.mailTo}" },
                        onFailure = { MailSender.describeError(it) }
                    )
                )
            } catch (error: Throwable) {
                // 任何未预期异常都不允许冒泡到主线程导致崩溃
                Log.e(TAG, "sendNow failed", error)
                _state.update { it.copy(sending = false) }
                showMessage("发送流程异常：${error.javaClass.simpleName}")
            }
        }
    }

    private fun showMessage(text: String) {
        _state.update { it.copy(message = text, messageId = System.currentTimeMillis()) }
    }
}
