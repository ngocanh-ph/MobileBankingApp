plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(11) }
dependencies { api(project(":core:model")); api(libs.coroutines.test); implementation(project(":core:common")); implementation(libs.junit) }
