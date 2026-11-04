plugins { alias(libs.plugins.android.library); alias(libs.plugins.kotlin.compose) }
android { namespace = "com.mavbank.core.ui"; compileSdk { version = release(37) }; defaultConfig { minSdk = 26 }; buildFeatures { compose = true } }
dependencies { implementation(project(":core:model")); implementation(project(":core:common")); implementation(platform(libs.compose.bom)); implementation(libs.compose.ui); implementation(libs.compose.material3); implementation(libs.compose.ui.tooling.preview); debugImplementation(libs.compose.ui.tooling) }
