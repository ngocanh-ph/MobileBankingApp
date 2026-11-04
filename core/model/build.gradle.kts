plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(11) }
dependencies { api(project(":core:common")); testImplementation(libs.junit) }
