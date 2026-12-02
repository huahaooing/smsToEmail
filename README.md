# 短信邮件备份（smsToEmail）

一个单页面 Android App：读取手机最近 10 条短信 → 渲染成 HTML 邮件 → 通过 SMTP（QQ 邮箱，SSL/465）发送到指定邮箱，并在首页表格中展示发送记录（序号 / 发送日期时间 / 发送状态）。

## 功能

| 项目 | 说明 |
|---|---|
| 页面 | 只有一个页面：顶部邮件信息卡 + 发送记录表格（序号、发送日期时间、发送状态） |
| 读取短信 | 通过 `Telephony.Sms.Inbox` 查询最近 10 条短信，按时间倒序，序号 1–10 |
| 邮件内容 | 每条短信渲染为一个 HTML 卡片（序号徽标 + 号码 + 时间 + 正文），拼装成一封 HTML 邮件 |
| 发送方式 | JavaMail（`com.sun.mail:android-mail`），SMTP over SSL，端口 465 |
| 服务器 | `smtp.qq.com`（可在 `local.properties` 中改） |
| 发件/收件 | 发件邮箱与收件邮箱均可配置，默认发给自己 |
| 记录存储 | SharedPreferences + JSON，重启后保留（最多 100 条），点击行可查看详情/失败原因 |
| 系统要求 | Android 11+（minSdk 30），targetSdk 34 |

## 权限

- `android.permission.READ_SMS`：读取短信（运行时申请）
- `android.permission.INTERNET`：SMTP 发信

## 配置（重要）

邮箱相关参数在入库的 `config/mail.properties` 中**全部留空**，不会有任何账号/授权码进入仓库。

- `config/mail.properties`：入库文件，只有服务器、端口、主题前缀等非敏感默认值，邮箱/授权码/收件人为空。
- `config/mail.local.properties`：**本机文件，已 gitignore**，用来填真实值。
- `config/mail.properties.example`：本机文件模板。

首次使用：

```bash
cp config/mail.properties.example config/mail.local.properties
```

然后编辑 `config/mail.local.properties`：

```properties
# 发件邮箱
SMTP_USER=your_account@qq.com

# QQ 邮箱 SMTP 授权码（不是登录密码）
SMTP_PASSWORD=your_smtp_auth_code

# 收件邮箱，留空则发给 SMTP_USER 自己
MAIL_TO=your_account@qq.com
```

配置的流转路径（优先级从高到低：环境变量 > `mail.local.properties` > `mail.properties` > 代码默认值）：

```
config/mail.properties        （入库，敏感项留空）
config/mail.local.properties  （本机，gitignore）
        │  （构建时按 UTF-8 读取并叠加，同名环境变量优先级最高）
        ▼
app/build.gradle.kts  →  buildConfigField  →  BuildConfig.SMTP_* / MAIL_TO / MAIL_SUBJECT_PREFIX
        │                                              │
        │                                              ├─ MailSender   发信
        │                                              └─ EmailBuilder 邮件主题
        ▼
app/src/test/resources/tools/verify_smtp.py（同源读取，可直接跑脚本验证）
```

账号或授权码为空时构建不会失败，只在日志中打印警告，发信会显示「认证失败」。可用环境变量 `SMTP_HOST` / `SMTP_USER` / `SMTP_PASSWORD` 等覆盖文件值，方便 CI。

> 授权码获取：QQ 邮箱 → 设置 → 账户 → POP3/IMAP/SMTP 服务 → 生成授权码。
>
> 修改配置后需要重新构建 APK（配置在编译期注入 `BuildConfig`）。

## 构建

```bash
# 需要 JDK 17、Android SDK 34
./gradlew assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk
```

安装：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 生成可安装的正式包（签名 Release APK）

```bash
# 1. 准备签名密钥（只需一次，务必妥善保存，丢了就无法覆盖升级）
keytool -genkeypair -v -keystore release-keystore.jks -alias smstoemail \
  -keyalg RSA -keysize 2048 -validity 10000

# 2. 在工程根目录新建 keystore.properties（已被 .gitignore 忽略）
#    storeFile=release-keystore.jks
#    storePassword=你的密码
#    keyAlias=smstoemail
#    keyPassword=你的密码

# 3. 构建
./gradlew assembleRelease
# 产物：app/build/outputs/apk/release/app-release.apk
```

缺少 `keystore.properties` 时会退化为未签名 APK（`app-release-unsigned.apk`），无法直接安装。

安装到手机：

```bash
adb install -r app/build/outputs/apk/release/app-release.apk
```

> debug 包与 release 包签名不同，若手机已装 debug 版，需先卸载：`adb uninstall com.huahao.smsmail`。

## 使用

1. 打开 App，首次会申请「短信」权限，允许后自动执行一次发送。
2. 表格出现一条记录：`01 | 2026-12-02 14:50:12 | 成功`。
3. 点击右上角刷新图标或底部按钮可再次发送。
4. 点击任意记录行查看详情（成功条数 / 失败原因）。

## 发信配置自检（装 App 前可先验证）

发信链路的验证代码放在测试目录 `app/src/test/` 下，三种方式任选：

**1. JVM 单元测试（推荐）**

```bash
# 离线用例：HTML 渲染、转义、配置完整性，不会发信
./gradlew :app:testDebugUnitTest

# 真实发信用例：用 10 条模拟短信走生产代码 MailSender 实际投递
./gradlew :app:testDebugUnitTest -Dsmtp.verify=true
```

渲染结果会写到 `app/build/test-output/sample_email.html`，可直接用浏览器打开预览。

**2. Python 脚本（不依赖 Gradle，最快验证账号）**

```bash
python app/src/test/resources/tools/verify_smtp.py
# [4/5] 登录 your_account@qq.com ... 认证成功 (235)
# [5/5] 发送成功 -> your_account@qq.com
```

测试相关文件：

```
app/src/test/
├── java/com/huahao/smsmail/mail/
│   ├── SimulatedSms.kt            # 10 条模拟短信（验证码/银行/快递/个人…）
│   ├── EmailBuilderTest.kt        # 离线：HTML 渲染、转义、换行、空态
│   └── SmtpVerificationTest.kt    # 配置检查 + 真实发信（默认跳过）
└── resources/tools/verify_smtp.py # 独立脚本，便于快速排障
```

> 真实发信用例默认被 `Assume` 跳过，避免日常跑测给邮箱刷信；只有显式加 `-Dsmtp.verify=true` 才会真正投递。

## 目录结构

```
app/src/main/java/com/huahao/smsmail/
├── MainActivity.kt              # 单 Activity，权限申请 + Compose 入口
├── data/
│   ├── SmsReader.kt             # 读取最近 N 条短信
│   └── SendRecordStore.kt       # 发送记录持久化
├── mail/
│   ├── EmailBuilder.kt          # 短信 → HTML 邮件
│   └── MailSender.kt            # SMTP over SSL 发信 + 错误翻译
└── ui/
    ├── SmsMailViewModel.kt      # 状态与业务流程
    ├── SmsMailScreen.kt         # 单页 UI（表格）
    └── theme/                   # Material 3 主题
```

## 已知限制

- 部分国产 ROM（MIUI / ColorOS 等）对 `READ_SMS` 有额外限制，需在系统「权限管理」中手动允许「短信」权限。
- QQ 邮箱对发信频率有限制，短时间连续多次发送可能被拒绝（记录会显示失败原因「发送过于频繁」）。
- `READ_SMS` 属于敏感权限，Google Play 上架需特殊声明；本 App 定位为个人侧载使用。
- 本仓库为公开仓库：**不要把 `local.properties` 提交上来**。若授权码曾经出现在提交历史里，请立刻到 QQ 邮箱重新生成授权码。
- 授权码以明文形式编译进 APK 的 `BuildConfig`，任何人反编译安装包都能拿到。若要分发 APK，建议改为运行时输入或走服务端中转。

## 版本记录

### 1.1（versionCode 2）

- **修复启动即崩溃**：`java.lang.IllegalStateException: CompositionLocal LocalLifecycleOwner not present`。
  原因是 `androidx.lifecycle:lifecycle-runtime-compose:2.8.0` 的 `collectAsStateWithLifecycle()`
  依赖 Compose 1.7+ 才提供的 `LocalLifecycleOwner`，而工程使用 Compose 1.6.8（受 Kotlin 1.9.24 限制），
  导致该 CompositionLocal 无人提供。已将 lifecycle 相关依赖锁定到 **2.7.0**。
- 最低系统版本提升至 **Android 11（API 30）**。
- 短信读取与发送流程增加异常兜底：查询被系统拒绝、JavaMail 初始化失败等情况不再导致进程崩溃，转为在记录中显示失败原因。

### 1.0（versionCode 1）

- 首个版本：读取最近 10 条短信 → HTML 邮件 → QQ SMTP(SSL/465) 发送，单页展示发送记录。
