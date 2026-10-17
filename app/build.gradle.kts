import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Khóa cổng thanh toán mock (VNPay) đọc từ local.properties, KHÔNG commit. Thiếu thì để rỗng và màn Nạp tiền báo chưa cấu hình.
val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun localProperty(name: String): String =
    (localProperties.getProperty(name) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")

android {
    namespace = "com.example.mobilebanking"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.mobilebanking"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "VNPAY_TMN_CODE", "\"${localProperty("VNPAY_TMN_CODE")}\"")
        buildConfigField("String", "VNPAY_HASH_SECRET", "\"${localProperty("VNPAY_HASH_SECRET")}\"")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.navigation.fragment)
    implementation(libs.navigation.ui)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}