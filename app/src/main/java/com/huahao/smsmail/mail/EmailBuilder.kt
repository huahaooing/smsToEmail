package com.huahao.smsmail.mail

import com.huahao.smsmail.BuildConfig
import com.huahao.smsmail.data.SmsItem
import com.huahao.smsmail.data.SmsItem.Companion.formatTime

/**
 * 把短信列表渲染为一封 HTML 邮件。
 * 使用表格 + 内联样式，保证在 QQ 邮箱等客户端中显示正常。
 */
object EmailBuilder {

    fun buildSubject(items: List<SmsItem>): String {
        val latest = items.firstOrNull()?.dateText ?: formatTime(System.currentTimeMillis())
        val prefix = BuildConfig.MAIL_SUBJECT_PREFIX.ifBlank { "【短信备份】" }
        return "$prefix 最近 ${items.size} 条短信 · $latest"
    }

    fun buildHtml(items: List<SmsItem>, generatedAt: Long = System.currentTimeMillis()): String {
        val blocks = items.joinToString(separator = "\n") { item ->
            """
            <tr>
              <td style="padding:0 0 14px 0;">
                <table width="100%" cellpadding="0" cellspacing="0" border="0"
                       style="background:#ffffff;border:1px solid #E6EAF0;border-radius:10px;">
                  <tr>
                    <td style="padding:14px 16px 4px 16px;">
                      <table width="100%" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td align="left" style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;">
                            <span style="display:inline-block;min-width:20px;height:20px;line-height:20px;text-align:center;background:#1E6FD9;color:#ffffff;border-radius:10px;font-size:12px;font-weight:600;">${item.index}</span>
                            <span style="font-size:14px;color:#1A1C1E;font-weight:600;margin-left:8px;">${escape(item.address)}</span>
                          </td>
                          <td align="right" style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:12px;color:#7A828C;white-space:nowrap;">
                            ${item.dateText}
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:6px 16px 16px 16px;font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:14px;line-height:22px;color:#31363B;word-break:break-all;">
                      ${escape(item.body).replace("\n", "<br/>")}
                    </td>
                  </tr>
                </table>
              </td>
            </tr>
            """.trimIndent()
        }

        val emptyRow = if (items.isEmpty()) {
            """
            <tr>
              <td style="padding:24px;text-align:center;color:#7A828C;font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:14px;">
                未读取到短信内容
              </td>
            </tr>
            """.trimIndent()
        } else {
            ""
        }

        return """
            <!DOCTYPE html>
            <html lang="zh-CN">
            <head>
              <meta charset="UTF-8"/>
              <meta name="viewport" content="width=device-width,initial-scale=1"/>
              <title>短信备份</title>
            </head>
            <body style="margin:0;padding:0;background:#F2F5F9;">
              <table width="100%" cellpadding="0" cellspacing="0" border="0" style="background:#F2F5F9;">
                <tr>
                  <td align="center" style="padding:24px 12px;">
                    <table width="100%" cellpadding="0" cellspacing="0" border="0" style="max-width:640px;">
                      <!-- 头部 -->
                      <tr>
                        <td style="background:#1E6FD9;border-radius:12px 12px 0 0;padding:22px 24px;">
                          <div style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:18px;font-weight:600;color:#ffffff;letter-spacing:0.3px;">
                            短信备份
                          </div>
                          <div style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:13px;color:#D6E4FA;margin-top:6px;">
                            共 ${items.size} 条短信 · 导出时间 ${formatTime(generatedAt)}
                          </div>
                        </td>
                      </tr>
                      <!-- 正文 -->
                      <tr>
                        <td style="background:#F2F5F9;padding:16px 0 0 0;">
                          <table width="100%" cellpadding="0" cellspacing="0" border="0">
                            $blocks
                            $emptyRow
                          </table>
                        </td>
                      </tr>
                      <!-- 页脚 -->
                      <tr>
                        <td style="padding:8px 4px 0 4px;font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:12px;color:#9AA3AE;line-height:20px;">
                          本邮件由「短信邮件备份」App 自动生成，内容仅包含本机最近 ${items.size} 条短信。
                        </td>
                      </tr>
                    </table>
                  </td>
                </tr>
              </table>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escape(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")
}
