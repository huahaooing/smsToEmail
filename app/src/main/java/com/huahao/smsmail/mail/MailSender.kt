package com.huahao.smsmail.mail

import android.util.Log
import com.huahao.smsmail.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import java.util.Properties
import javax.mail.AuthenticationFailedException
import javax.mail.Authenticator
import javax.mail.Message
import javax.mail.MessagingException
import javax.mail.PasswordAuthentication
import javax.mail.Session
import javax.mail.Transport
import javax.mail.internet.InternetAddress
import javax.mail.internet.MimeMessage

/**
 * SMTP 发信（SSL / 465 端口）。
 * 服务器、账号、授权码统一来自 BuildConfig，见 app/build.gradle.kts。
 */
object MailSender {

    private const val TAG = "MailSender"

    val smtpHost: String get() = BuildConfig.SMTP_HOST
    val smtpUser: String get() = BuildConfig.SMTP_USER
    val mailTo: String get() = BuildConfig.MAIL_TO

    suspend fun sendHtmlEmail(subject: String, html: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val props = Properties().apply {
                    put("mail.transport.protocol", "smtp")
                    put("mail.smtp.host", BuildConfig.SMTP_HOST)
                    put("mail.smtp.port", BuildConfig.SMTP_PORT.toString())
                    put("mail.smtp.auth", "true")
                    // SSL（SMTPS，465 端口）
                    put("mail.smtp.ssl.enable", "true")
                    put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory")
                    put("mail.smtp.socketFactory.port", BuildConfig.SMTP_PORT.toString())
                    put("mail.smtp.socketFactory.fallback", "false")
                    put("mail.smtp.ssl.trust", BuildConfig.SMTP_HOST)
                    put("mail.mime.charset", "UTF-8")
                    put("mail.smtp.connectiontimeout", "20000")
                    put("mail.smtp.timeout", "30000")
                    put("mail.smtp.writetimeout", "30000")
                }

                val session = Session.getInstance(props, object : Authenticator() {
                    override fun getPasswordAuthentication(): PasswordAuthentication =
                        PasswordAuthentication(BuildConfig.SMTP_USER, BuildConfig.SMTP_PASSWORD)
                })

                val message = MimeMessage(session).apply {
                    setFrom(InternetAddress(BuildConfig.SMTP_USER, "短信备份助手", "UTF-8"))
                    setRecipients(
                        Message.RecipientType.TO,
                        InternetAddress.parse(BuildConfig.MAIL_TO)
                    )
                    setSubject(subject, "UTF-8")
                    setSentDate(Date())
                    setHeader("X-Mailer", "SmsMail/1.0")
                    setContent(html, "text/html; charset=UTF-8")
                }

                Transport.send(message)
                Log.i(TAG, "sendHtmlEmail: success -> ${BuildConfig.MAIL_TO}")
                Unit
            }.onFailure { error ->
                Log.e(TAG, "sendHtmlEmail failed: ${error.message}", error)
            }
        }

    /** 把底层异常翻译成用户看得懂的中文提示。 */
    fun describeError(error: Throwable): String {
        val raw = error.message.orEmpty()
        return when {
            error is AuthenticationFailedException ->
                "SMTP 认证失败，请检查邮箱地址与授权码"

            raw.contains("535", true) || raw.contains("authentication", true) ->
                "SMTP 认证失败（535），请确认授权码是否有效"

            raw.contains("UnknownHost", true) || raw.contains("Unable to resolve host", true) ->
                "无法连接 smtp.qq.com，请检查网络"

            raw.contains("timeout", true) || raw.contains("timed out", true) ->
                "连接超时，请检查网络后重试"

            raw.contains("SSL", true) || raw.contains("handshake", true) ->
                "SSL 握手失败，请检查系统时间或网络环境"

            raw.contains("550", true) || raw.contains("too frequent", true) ->
                "发送过于频繁，QQ 邮箱限制了本次发送，请稍后再试"

            error is MessagingException && !raw.isNullOrBlank() -> "发送失败：$raw"
            raw.isNotBlank() -> "发送失败：$raw"
            else -> "发送失败：${error.javaClass.simpleName}"
        }
    }
}
