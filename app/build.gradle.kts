import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// 签名密钥：优先环境变量（CI Secrets），否则回退到仓库内 .key/（与 AVBox / FongMi 的本地密钥方式一致）。
val repoKeystoreFile = rootProject.file(".key/blinkbox-release.jks")
val repoKeystoreProps = Properties().apply {
    val propsFile = rootProject.file(".key/keystore.properties")
    if (propsFile.exists()) propsFile.inputStream().use { load(it) }
}
val envStoreFile = System.getenv("KEYSTORE_PATH")
    ?.takeIf { it.isNotBlank() }
    ?.let { file(it) }
    ?.takeIf { it.exists() }
val useRepoKeystore = repoKeystoreFile.exists() &&
    !repoKeystoreProps.getProperty("storePassword").isNullOrBlank()
val releaseStoreFile = envStoreFile ?: repoKeystoreFile.takeIf { useRepoKeystore }
val releaseStorePassword = System.getenv("KEYSTORE_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: repoKeystoreProps.getProperty("storePassword")?.takeIf { it.isNotBlank() }
val releaseKeyAlias = System.getenv("KEY_ALIAS")?.takeIf { it.isNotBlank() }
    ?: repoKeystoreProps.getProperty("keyAlias")?.takeIf { it.isNotBlank() }
val releaseKeyPassword = System.getenv("KEY_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: repoKeystoreProps.getProperty("keyPassword")?.takeIf { it.isNotBlank() }
    ?: releaseStorePassword
val hasReleaseSigning = releaseStoreFile != null && releaseStorePassword != null && releaseKeyAlias != null

// R8 默认开启；出现兼容问题时可用 -PdisableR8=true 临时关闭后定位
val r8Enabled = (project.findProperty("disableR8") as String?)?.toBoolean() != true

if (System.getenv("KEYSTORE_PATH") != null && envStoreFile == null) {
    logger.warn("KEYSTORE_PATH 已设置但文件不存在，尝试使用仓库内 .key 签名")
}

android {
    namespace = "com.blinkbox.tv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.blinkbox.tv"
        minSdk = 23
        targetSdk = 35
        versionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1
        versionName = (project.findProperty("versionName") as String?) ?: "1.0.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = releaseStoreFile
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = r8Enabled
            isShrinkResources = r8Enabled
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    // 显式不使用 toolchain，使用 JAVA_HOME 的 JDK
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        // FongMi 的 Download/NetStore 使用 java.nio.file 与 java.time，minSdk 23 需要脱糖
        isCoreLibraryDesugaringEnabled = true
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        // VideoParseRuler 等依赖 android.net.Uri / org.json 的规则用 Robolectric 跑真实现
        unitTests.isIncludeAndroidResources = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // okhttp 5 / guava 的 multi-release jar 都带这个清单，合并时冲突
            excludes += "/META-INF/versions/9/OSGI-INF/MANIFEST.MF"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":kernel"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation("androidx.compose.foundation:foundation-layout")
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.haze)
    implementation(libs.androidx.media3.exoplayer)
    implementation(libs.androidx.media3.exoplayer.hls)
    implementation(libs.androidx.media3.exoplayer.dash)
    implementation(libs.androidx.media3.exoplayer.rtsp)
    implementation(libs.androidx.media3.datasource.okhttp)
    implementation(libs.androidx.media3.datasource.rtmp)
    implementation(libs.androidx.media3.ui)
    implementation(libs.media3.ffmpeg.decoder)
    implementation(libs.coil.compose)
    implementation(libs.okhttp)
    implementation(libs.okhttp.dnsoverhttps)
    implementation("com.squareup.okhttp3:logging-interceptor:5.4.0")
    implementation(libs.quickjs.wrapper)
    implementation(libs.quickjs.wrapper.java)
    implementation(libs.jsoup)
    implementation(libs.gson)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.nanohttpd)
    // JAR 兼容层：OkHttp 的 ArrayMap 重载需要该类型参与方法签名
    implementation("androidx.collection:collection:1.4.5")
    // Spider.dialog() 的 qrcode 字段需要本地生成二维码位图
    implementation("com.google.zxing:core:3.5.3")
    // FongMi catvod 网络层的 Auth/Interceptor 依赖 Guava 的 HttpHeaders
    implementation("com.google.guava:guava:33.8.0-android")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs_nio:2.1.5")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")

    debugImplementation(libs.androidx.compose.ui.tooling)
}
