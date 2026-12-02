package com.huahao.smsmail.mail

import com.huahao.smsmail.BuildConfig
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * 发信链路验证。
 *
 * - 配置检查：离线运行，任何 `test` 任务都会执行。
 * - 真实发信：默认跳过，需显式开启，避免 CI/日常跑测时给邮箱刷信：
 *
 *     ./gradlew :app:testDebugUnitTest -Dsmtp.verify=true
 *
 * 打开后会用 [SimulatedSms] 的 10 条模拟短信，走生产代码
 * [MailSender.sendHtmlEmail] 真实投递到 BuildConfig.MAIL_TO。
 */
class SmtpVerificationTest {

    @Test
    fun `smtp settings are complete`() {
        assertEquals("smtp.qq.com", BuildConfig.SMTP_HOST)
        assertEquals(465, BuildConfig.SMTP_PORT)
        assertTrue("发件邮箱格式异常", BuildConfig.SMTP_USER.contains("@"))
        assertTrue("授权码长度异常", BuildConfig.SMTP_PASSWORD.length >= 8)
        assertTrue("收件邮箱格式异常", BuildConfig.MAIL_TO.contains("@"))
    }

    @Test
    fun `send simulated sms email`() {
        assumeTrue(
            "已跳过真实发信，如需验证请加 -Dsmtp.verify=true",
            System.getProperty("smtp.verify") == "true"
        )

        val items = SimulatedSms.latest(10)
        val subject = EmailBuilder.buildSubject(items)
        val html = EmailBuilder.buildHtml(items)

        val result = runBlocking { MailSender.sendHtmlEmail(subject, html) }

        assertTrue(
            "发信失败：" + MailSender.describeError(
                result.exceptionOrNull() ?: IllegalStateException("unknown")
            ),
            result.isSuccess
        )
    }
}
