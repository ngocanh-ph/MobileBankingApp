import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// google-services.json không được commit (xem google-services.json.example): thiếu file thì vẫn build được bản mock
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Khóa dịch vụ ngoài (VNPay mock, OpenRouteService) đọc từ local.properties, KHÔNG commit. Thiếu thì để rỗng và màn Nạp tiền báo chưa cấu hình.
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
        buildConfigField("String", "ORS_API_KEY", "\"${localProperty("ORS_API_KEY")}\"")
        // Base URL OpenRouteService: heigit.org là tên miền mới, openrouteservice.org là tên cũ (thử lại một lần khi
        // tên mới lỗi). Đổi ở đây hoặc đặt ORS_BASE_URL / ORS_LEGACY_BASE_URL trong local.properties; không đặt URL ở nơi khác.
        buildConfigField("String", "ORS_BASE_URL",
                "\"${localProperty("ORS_BASE_URL").ifEmpty { "https://api.heigit.org" }}\"")
        buildConfigField("String", "ORS_LEGACY_BASE_URL",
                "\"${localProperty("ORS_LEGACY_BASE_URL").ifEmpty { "https://api.openrouteservice.org" }}\"")
        // true: nạp tiền qua VNPay sandbox thật (cần khóa); false hoặc thiếu khóa hoặc mất mạng: dùng cổng mock
        buildConfigField("boolean", "USE_VNPAY_SANDBOX", localProperty("USE_VNPAY_SANDBOX").equals("true").toString())
        // true: dùng Firebase Spark (Auth + Firestore); false hoặc thiếu: dùng dữ liệu mock trong bộ nhớ (demo offline)
        buildConfigField("boolean", "USE_FIREBASE", localProperty("USE_FIREBASE").equals("true").toString())
    }

    buildTypes {
        debug {
            // Bản debug chỉ cần máy ảo x86_64 và máy thật arm64-v8a; bỏ armeabi-v7a và x86 để APK nhỏ hơn
            ndk {
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
        }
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
    implementation(libs.osmdroid)
    implementation(libs.biometric)
    // eKYC chạy hoàn toàn trên máy: CameraX, ML Kit Face Detection bản bundled (offline), TensorFlow Lite
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.face.detection)
    implementation(libs.mlkit.barcode)
    implementation(libs.tensorflow.lite)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    testImplementation(libs.junit)
    // org.json của Android chỉ là stub khi chạy JVM test: cần bản thật để test parser GeoJSON
    testImplementation(libs.org.json)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}