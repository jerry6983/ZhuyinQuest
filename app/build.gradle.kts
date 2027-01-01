plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 封測期間全部免費（開關在 gradle.properties）；true 時不含付款元件，也不要求網路和付款權限
val betaFree = providers.gradleProperty("betaFree").orNull == "true"

android {
    namespace = "com.xiaobenzhang.zhuyin"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.xiaobenzhang.zhuyin"
        minSdk = 26
        targetSdk = 36
        // 每次要上傳 Google Play 之前，versionCode 都要加一
        versionCode = 10
        versionName = "3.1" + if (betaFree) "-beta" else ""
        buildConfigField("boolean", "BETA_FREE", "$betaFree")
    }

    signingConfigs {
        // 固定的測試簽章：雲端和電腦編出來的 APK 才能互相覆蓋安裝
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    sourceSets["main"].java.srcDir(if (betaFree) "src/free/java" else "src/paid/java")
    buildFeatures { compose = true; buildConfig = true }
    androidResources { noCompress += "mp3" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui-tooling-preview")
    if (!betaFree) implementation("com.android.billingclient:billing:8.0.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
