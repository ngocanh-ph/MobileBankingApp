plugins { alias(libs.plugins.android.library); alias(libs.plugins.hilt) }
android { namespace = "com.mavbank.data"; compileSdk { version = release(37) }; defaultConfig { minSdk = 26 }; flavorDimensions += "backend"; productFlavors { create("demo") { dimension = "backend" }; create("prod") { dimension = "backend" } } }
dependencies {
    api(project(":domain"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.coroutines.core)
    implementation(libs.hilt.android)
    annotationProcessor(libs.hilt.compiler)
    add("prodImplementation", platform(libs.firebase.bom))
    add("prodImplementation", libs.firebase.auth)
    add("prodImplementation", libs.firebase.firestore)
    testImplementation(libs.junit)
}
