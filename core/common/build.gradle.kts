plugins { alias(libs.plugins.kotlin.jvm) }
kotlin { jvmToolchain(11) }
dependencies { implementation(libs.coroutines.core); testImplementation(libs.junit) }
