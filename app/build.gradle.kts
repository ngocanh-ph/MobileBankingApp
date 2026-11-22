import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// google-services.json không được commit (xem google-services.json.example): thiếu file thì vẫn build được bản mock
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
}

// Khóa dịch vụ ngoài (VNPay mock, Google Maps) đọc từ local.properties, KHÔNG commit. VNPay thiếu thì dùng giá trị mock mặc định (cổng giả lập chạy ngay).
// team.properties (KHÔNG có trong Git, gửi riêng cho cả nhóm) đọc trước; local.properties của từng máy ghi đè nếu trùng khóa.
val localProperties = Properties().apply {
    listOf("team.properties", "local.properties").forEach { name ->
        val file = rootProject.file(name)
        if (file.exists()) {
            file.inputStream().use { load(it) }
        }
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

        buildConfigField("String", "VNPAY_TMN_CODE", "\"${localProperty("VNPAY_TMN_CODE").ifEmpty { "MAVSBX01" }}\"")
        buildConfigField("String", "VNPAY_HASH_SECRET", "\"${localProperty("VNPAY_HASH_SECRET").ifEmpty { "mav-mock-secret" }}\"")
        // Google Maps: MAPS_API_KEY cho Maps SDK (vào AndroidManifest qua manifestPlaceholders), ROUTES_API_KEY cho Routes API
        // (gọi từ app, gửi trong header). Cả hai đọc từ local.properties, KHÔNG commit; thiếu thì bản đồ trống và chỉ đường dùng ước tính.
        manifestPlaceholders["MAPS_API_KEY"] = (localProperties.getProperty("MAPS_API_KEY") ?: "").trim()
        buildConfigField("String", "ROUTES_API_KEY", "\"${localProperty("ROUTES_API_KEY").trim()}\"")
        // Chatbot lớp 2 (Gemini API, gói miễn phí): GEMINI_API_KEY chỉ đặt ở local.properties của từng máy, KHÔNG đặt ở team.properties
        // (file dùng chung cả nhóm). Thiếu key thì chatbot chỉ dùng luật. GEMINI_MODEL mặc định là model nhẹ nhất, miễn phí.
        buildConfigField("String", "GEMINI_API_KEY", "\"${localProperty("GEMINI_API_KEY").trim()}\"")
        buildConfigField("String", "GEMINI_MODEL", "\"${localProperty("GEMINI_MODEL").ifEmpty { "gemini-3.5-flash-lite" }}\"")
        // true: nạp tiền qua VNPay sandbox thật (cần khóa); false hoặc thiếu khóa hoặc mất mạng: dùng cổng mock
        buildConfigField("boolean", "USE_VNPAY_SANDBOX", localProperty("USE_VNPAY_SANDBOX").equals("true").toString())
        // true: dùng Firebase Spark (Auth + Firestore); false hoặc thiếu: dùng dữ liệu mock trong bộ nhớ (demo offline)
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
    implementation(libs.play.services.maps)
    implementation(libs.biometric)
    // eKYC chạy hoàn toàn trên máy: CameraX, ML Kit Face Detection bản bundled (offline), TensorFlow Lite
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.mlkit.face.detection)
    implementation(libs.tensorflow.lite)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    testImplementation(libs.junit)
    // org.json của Android chỉ là stub khi chạy JVM test: cần bản thật để test parser GeoJSON
    testImplementation(libs.org.json)

}