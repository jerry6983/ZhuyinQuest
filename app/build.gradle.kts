plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// 封測期間全部免費（開關在 gradle.properties）
val betaFree = providers.gradleProperty("betaFree").orNull == "true"

android {
    namespace = "com.jerry.zhuyinquest"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.jerry.zhuyinquest"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()
        versionName = "3.0.$versionCode" + if (betaFree) "-beta" else ""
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
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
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
    implementation("com.android.billingclient:billing:8.0.0")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
