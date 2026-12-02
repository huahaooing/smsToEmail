import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// 邮件参数统一从 config/mail.properties 读取（该文件已被 .gitignore 忽略），
// 支持同名环境变量覆盖（优先级最高），避免把 SMTP 授权码提交到仓库。
val mailConfigFile = rootProject.file("config/mail.properties")
val mailConfig = Properties().apply {
    // 必须用 UTF-8 Reader，否则中文（如主题前缀）会被按 ISO-8859-1 解码成乱码
    if (mailConfigFile.exists()) mailConfigFile.reader(Charsets.UTF_8).use { load(it) }
}

fun mail(key: String, fallback: String): String =
    System.getenv(key) ?: mailConfig.getProperty(key) ?: fallback

if (!mailConfigFile.exists()) {
    logger.warn(
        "[smsToEmail] 未找到 config/mail.properties，邮件参数将使用默认值（发件箱为空）。" +
            "请复制 config/mail.properties.example 后填写。"
    )
}

// 签名配置从 keystore.properties 读取（同样被 .gitignore 忽略）
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}
val hasKeystore = keystoreProperties.getProperty("storeFile") != null

android {
    namespace = "com.huahao.smsmail"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.huahao.smsmail"
        minSdk = 30
        targetSdk = 34
        versionCode = 2
        versionName = "1.1"

        // ---- 邮件发送配置（来自 config/mail.properties，见 config/mail.properties.example） ----
        buildConfigField("String", "SMTP_HOST", "\"${mail("SMTP_HOST", "smtp.qq.com")}\"")
        buildConfigField("int", "SMTP_PORT", mail("SMTP_PORT", "465"))
        buildConfigField("String", "SMTP_USER", "\"${mail("SMTP_USER", "")}\"")
        buildConfigField("String", "SMTP_PASSWORD", "\"${mail("SMTP_PASSWORD", "")}\"")
        buildConfigField("String", "MAIL_TO", "\"${mail("MAIL_TO", mail("SMTP_USER", ""))}\"")
        buildConfigField("String", "MAIL_SUBJECT_PREFIX", "\"${mail("MAIL_SUBJECT_PREFIX", "【短信备份】")}\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        if (hasKeystore) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasKeystore) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    packaging {
        resources {
            excludes += setOf(
                "META-INF/LICENSE.txt",
                "META-INF/LICENSE.md",
                "META-INF/NOTICE.txt",
                "META-INF/NOTICE.md",
                "META-INF/LICENSE",
                "META-INF/NOTICE",
                "META-INF/DEPENDENCIES",
                "META-INF/INDEX.LIST"
            )
        }
    }

    testOptions {
        unitTests {
            // 让 android.util.Log 等桩方法返回默认值，便于在 JVM 上测试发信代码
            isReturnDefaultValues = true
        }
    }
}

// 把 -Dsmtp.verify=true 透传给测试 JVM，用于开启真实发信用例
tasks.withType<Test>().configureEach {
    systemProperty("smtp.verify", System.getProperty("smtp.verify") ?: "false")
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.06.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation("androidx.core:core-ktx:1.13.1")
    // 注意：lifecycle 2.8.x 的 collectAsStateWithLifecycle 依赖 Compose 1.7+ 的
    // LocalLifecycleOwner，与当前 Compose 1.6.8 不兼容，会抛
    // "CompositionLocal LocalLifecycleOwner not present" 崩溃，故锁定 2.7.0。
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")

    // JavaMail（Android 移植版），用于 SMTP over SSL 发信
    implementation("com.sun.mail:android-mail:1.6.7")
    implementation("com.sun.mail:android-activation:1.6.7")

    debugImplementation("androidx.compose.ui:ui-tooling")

    // 本地单元测试（JVM，无需设备）
    testImplementation("junit:junit:4.13.2")
}
