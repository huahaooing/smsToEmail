package com.huahao.smsmail.mail

import com.huahao.smsmail.data.SmsItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 离线单元测试：校验「模拟短信 → HTML 邮件」的渲染结果，不涉及网络。
 * 运行：./gradlew :app:testDebugUnitTest
 */
class EmailBuilderTest {

    @Test
    fun `subject contains count and latest time`() {
        val items = SimulatedSms.latest(10)
        val subject = EmailBuilder.buildSubject(items)

        assertTrue("主题应包含条数", subject.contains("最近 10 条短信"))
        assertTrue("主题应包含最新一条的时间", subject.contains(items.first().dateText))
    }

    @Test
    fun `html renders one card per sms`() {
        val items = SimulatedSms.latest(10)
        val html = EmailBuilder.buildHtml(items)

        // 每张卡片都有一个序号徽标
        assertEquals(10, Regex("min-width:20px").findAll(html).count())
        // 头部汇总
        assertTrue(html.contains("共 10 条短信"))
        // 每条短信的号码与正文都出现
        items.forEach { item ->
            assertTrue("缺少号码 ${item.address}", html.contains(item.address))
            assertTrue("缺少正文片段", html.contains(item.body.take(12)))
        }
    }

    @Test
    fun `html escapes dangerous characters`() {
        val evil = SmsItem(
            index = 1,
            address = "10086",
            body = "<script>alert(\"x\")</script> & 'quote'",
            timestamp = 1_700_000_000_000L
        )
        val html = EmailBuilder.buildHtml(listOf(evil))

        assertFalse("不应保留原始 script 标签", html.contains("<script>"))
        assertTrue(html.contains("&lt;script&gt;"))
        assertTrue(html.contains("&amp;"))
        assertTrue(html.contains("&quot;"))
    }

    @Test
    fun `html keeps line breaks`() {
        val multiLine = SmsItem(1, "10010", "第一行\n第二行", 1_700_000_000_000L)
        val html = EmailBuilder.buildHtml(listOf(multiLine))
        assertTrue(html.contains("第一行<br/>第二行"))
    }

    @Test
    fun `html shows placeholder when no sms`() {
        val html = EmailBuilder.buildHtml(emptyList())
        assertTrue(html.contains("未读取到短信内容"))
        assertTrue(html.contains("共 0 条短信"))
    }

    @Test
    fun `writes preview file for manual inspection`() {
        val items = SimulatedSms.latest(10)
        val html = EmailBuilder.buildHtml(items)

        val out = File("build/test-output/sample_email.html")
        out.parentFile?.mkdirs()
        out.writeText(html, Charsets.UTF_8)

        assertTrue("预览文件应已生成", out.exists() && out.length() > 5_000)
    }
}
