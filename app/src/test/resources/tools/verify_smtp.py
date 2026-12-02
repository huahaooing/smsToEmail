#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
SMTP 配置验证脚本
------------------------------------------------------------------
用与 App 完全一致的配置（smtp.qq.com / SSL / 465 / 授权码）发送一封
由「模拟短信」渲染出的 HTML 邮件，用于在装 App 之前验证发信链路。

同时会把渲染结果落盘为 HTML 文件，可直接用浏览器打开预览。

配置来源：config/mail.properties（入库，敏感项留空），本机值从
config/mail.local.properties 叠加；也可用同名环境变量覆盖（优先级最高）。

用法（在工程根目录执行）：
    python app/src/test/resources/tools/verify_smtp.py
    python app/src/test/resources/tools/verify_smtp.py --out build/sample_email.html
"""

import html
import os
import smtplib
import ssl
import sys
from datetime import datetime, timedelta
from email.header import Header
from email.mime.multipart import MIMEMultipart
from email.mime.text import MIMEText
from email.utils import formataddr, formatdate, make_msgid
from pathlib import Path


def _read_properties(path):
    props = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        key, value = line.split("=", 1)
        props.setdefault(key.strip(), value.strip())
    return props


def load_mail_properties():
    """读取 config/mail.properties 并叠加 config/mail.local.properties（与 Gradle 同源）。"""
    for base in [Path.cwd(), *Path(__file__).resolve().parents]:
        base_cfg = base / "config" / "mail.properties"
        if not base_cfg.is_file():
            continue
        props = _read_properties(base_cfg)
        local_cfg = base / "config" / "mail.local.properties"
        if local_cfg.is_file():
            props.update(_read_properties(local_cfg))
        return props
    return {}


_PROPS = load_mail_properties()


def cfg(key, fallback=""):
    return os.environ.get(key) or _PROPS.get(key) or fallback


# ==== 与 App 的 buildConfigField 同源：config/mail.properties 或环境变量 ====
SMTP_HOST = cfg("SMTP_HOST", "smtp.qq.com")
SMTP_PORT = int(cfg("SMTP_PORT", "465"))
SMTP_USER = cfg("SMTP_USER")
SMTP_PASSWORD = cfg("SMTP_PASSWORD")
MAIL_TO = cfg("MAIL_TO", SMTP_USER)
SUBJECT_PREFIX = cfg("MAIL_SUBJECT_PREFIX", "【短信备份】")
# ==========================================================================

TIME_FMT = "%Y-%m-%d %H:%M:%S"

# 模拟最近 10 条短信（按时间倒序，index 从 1 开始）
RAW_SMS = [
    ("10690300", "【验证码】您的验证码是 482913，5分钟内有效。请勿泄露给他人。如非本人操作请忽略。"),
    ("95588", "【工商银行】您尾号 3721 的账户于 12月02日 14:32 转入人民币 3,500.00 元，余额 12,806.44 元。"),
    ("1065751801", "【顺丰速运】您的快件 SF1234567890 已放置于丰巢柜（阳光花园 3 栋），取件码 8821，请及时领取。"),
    ("13812345678", "晚上七点老地方吃饭，别迟到啊，我先去占位子。"),
    ("10086", "【中国移动】您本月已使用流量 8.6GB，剩余 11.4GB；话费余额 46.20 元。回复 TD 退订。"),
    ("106980095188", "【美团】您的外卖订单已送达，订单号 20261202001。祝您用餐愉快，期待您的评价。"),
    ("12123", "【交管12123】您的机动车粤B·12345 检验有效期至 2027年01月，请及时办理年检业务。"),
    ("1065502088", "【京东】您的订单 81234567890 已从广州分拣中心发出，预计明天 18:00 前送达。"),
    ("95533", "【建设银行】您尾号 8899 的信用卡于 12月02日 09:15 消费人民币 268.00 元。如有疑问请致电客服。"),
    ("10010", "【中国联通】尊敬的用户，您当前套餐内剩余国内流量 3.2GB，本月账单已出，点击查看详情。"),
]

MAX_LEN = 60


def build_items():
    """构造与 App 中 SmsItem 等价的数据：index / address / body / timestamp。"""
    now = datetime.now()
    items = []
    for i, (address, body) in enumerate(RAW_SMS):
        # 每条间隔 7 分钟，第 1 条为最新
        ts = now - timedelta(minutes=7 * i)
        items.append({
            "index": i + 1,
            "address": address,
            "body": body,
            "date": ts.strftime(TIME_FMT),
        })
    return items


def esc(text: str) -> str:
    """对应 Kotlin EmailBuilder.escape()"""
    return (text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace('"', "&quot;").replace("'", "&#39;"))


def build_subject(items):
    latest = items[0]["date"] if items else datetime.now().strftime(TIME_FMT)
    return f"{SUBJECT_PREFIX} 最近 {len(items)} 条短信 · {latest}"


def build_html(items, generated_at):
    """逐字对应 EmailBuilder.buildHtml() 的表格 + 内联样式模板。"""
    blocks = []
    for it in items:
        body = esc(it["body"]).replace("\n", "<br/>")
        blocks.append(f"""
            <tr>
              <td style="padding:0 0 14px 0;">
                <table width="100%" cellpadding="0" cellspacing="0" border="0"
                       style="background:#ffffff;border:1px solid #E6EAF0;border-radius:10px;">
                  <tr>
                    <td style="padding:14px 16px 4px 16px;">
                      <table width="100%" cellpadding="0" cellspacing="0" border="0">
                        <tr>
                          <td align="left" style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;">
                            <span style="display:inline-block;min-width:20px;height:20px;line-height:20px;text-align:center;background:#1E6FD9;color:#ffffff;border-radius:10px;font-size:12px;font-weight:600;">{it['index']}</span>
                            <span style="font-size:14px;color:#1A1C1E;font-weight:600;margin-left:8px;">{esc(it['address'])}</span>
                          </td>
                          <td align="right" style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:12px;color:#7A828C;white-space:nowrap;">
                            {it['date']}
                          </td>
                        </tr>
                      </table>
                    </td>
                  </tr>
                  <tr>
                    <td style="padding:6px 16px 16px 16px;font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:14px;line-height:22px;color:#31363B;word-break:break-all;">
                      {body}
                    </td>
                  </tr>
                </table>
              </td>
            </tr>""")

    blocks_html = "\n".join(blocks)
    return f"""<!DOCTYPE html>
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
          <tr>
            <td style="background:#1E6FD9;border-radius:12px 12px 0 0;padding:22px 24px;">
              <div style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:18px;font-weight:600;color:#ffffff;letter-spacing:0.3px;">
                短信备份
              </div>
              <div style="font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:13px;color:#D6E4FA;margin-top:6px;">
                共 {len(items)} 条短信 · 导出时间 {generated_at}
              </div>
            </td>
          </tr>
          <tr>
            <td style="background:#F2F5F9;padding:16px 0 0 0;">
              <table width="100%" cellpadding="0" cellspacing="0" border="0">
{blocks_html}
              </table>
            </td>
          </tr>
          <tr>
            <td style="padding:8px 4px 0 4px;font-family:-apple-system,'Segoe UI',Roboto,'Microsoft YaHei',sans-serif;font-size:12px;color:#9AA3AE;line-height:20px;">
              本邮件由「短信邮件备份」App 自动生成，内容仅包含本机最近 {len(items)} 条短信。
            </td>
          </tr>
        </table>
      </td>
    </tr>
  </table>
</body>
</html>"""


def main():
    import argparse
    parser = argparse.ArgumentParser(description="用模拟短信验证 SMTP 配置")
    parser.add_argument("--out", default="build/test-output/sample_email.html",
                        help="HTML 输出路径（默认 build/test-output/sample_email.html）")
    args = parser.parse_args()

    if not SMTP_USER or not SMTP_PASSWORD:
        print("[FAIL] 未找到 SMTP 账号或授权码。")
        print("       请在 config/mail.local.properties 中配置（参考 config/mail.properties.example）：")
        print("       SMTP_USER=you@qq.com")
        print("       SMTP_PASSWORD=<QQ邮箱授权码>")
        return 5

    items = build_items()
    now_text = datetime.now().strftime(TIME_FMT)
    subject = build_subject(items)
    html_body = build_html(items, now_text)

    out = Path(args.out)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html_body, encoding="utf-8")
    print(f"[1/5] 模拟短信 {len(items)} 条，HTML 已生成：{out.resolve()}")

    msg = MIMEMultipart("alternative")
    msg["From"] = formataddr((str(Header("短信备份助手", "utf-8")), SMTP_USER))
    msg["To"] = MAIL_TO
    msg["Subject"] = Header(subject, "utf-8")
    msg["Date"] = formatdate(localtime=True)
    msg["Message-ID"] = make_msgid(domain="qq.com")
    msg["X-Mailer"] = "SmsMail/1.0 (verify)"
    msg.attach(MIMEText(html_body, "html", "utf-8"))

    print(f"[2/5] 主题：{subject}")
    print(f"[3/5] 连接 {SMTP_HOST}:{SMTP_PORT} (SSL) ...")

    context = ssl.create_default_context()
    try:
        with smtplib.SMTP_SSL(SMTP_HOST, SMTP_PORT, timeout=30, context=context) as server:
            code, banner = server.ehlo()
            print(f"      EHLO -> {code} {banner.decode(errors='ignore')[:80]}")
            print(f"[4/5] 登录 {SMTP_USER} ...")
            server.login(SMTP_USER, SMTP_PASSWORD)
            print("      认证成功 (235)")
            refused = server.sendmail(SMTP_USER, [MAIL_TO], msg.as_string())
            if refused:
                print(f"[5/5] 部分收件人被拒：{refused}")
                return 1
            print(f"[5/5] 发送成功 -> {MAIL_TO}")
            return 0
    except smtplib.SMTPAuthenticationError as e:
        print(f"[FAIL] 认证失败 {e.smtp_code}: {e.smtp_error.decode(errors='ignore')}")
        print("       请到 QQ 邮箱「设置 → 账户」重新生成 SMTP 授权码")
        return 2
    except smtplib.SMTPException as e:
        print(f"[FAIL] SMTP 异常：{e}")
        return 3
    except (OSError, ssl.SSLError) as e:
        print(f"[FAIL] 网络/SSL 异常：{e}")
        return 4


if __name__ == "__main__":
    sys.exit(main())
