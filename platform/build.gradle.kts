plugins { alias(libs.plugins.android.library); alias(libs.plugins.hilt) }
android { namespace = "com.mavbank.platform"; compileSdk { version = release(37) }; defaultConfig { minSdk = 26 } }
dependencies { implementation(project(":domain")); implementation(project(":core:model")); implementation(project(":core:common")); implementation(libs.hilt.android); annotationProcessor(libs.hilt.compiler) }
