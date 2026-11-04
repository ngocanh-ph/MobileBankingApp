plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(11) }
dependencies { api(project(":core:model")); implementation(project(":core:common")); api(libs.coroutines.core); testImplementation(libs.junit) }
