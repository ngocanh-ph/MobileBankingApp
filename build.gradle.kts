// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.hilt) apply false
    alias(libs.plugins.google.services) apply false
}

tasks.register("verifyModuleDependencies") {
    group = "verification"
    doLast {
        val allowed = mapOf(
            ":app" to setOf(":feature", ":data", ":platform", ":core:navigation", ":core:ui"),
            ":feature" to setOf(":domain", ":core:ui", ":core:navigation", ":core:model", ":core:common"),
            ":domain" to setOf(":core:model", ":core:common"),
            ":data" to setOf(":domain", ":core:model", ":core:common"),
            ":platform" to setOf(":domain", ":core:model", ":core:common"),
            ":core:ui" to setOf(":core:model", ":core:common"),
            ":core:navigation" to setOf(":core:model", ":core:common"),
            ":core:testing" to setOf(":core:model", ":core:common"),
            ":core:model" to setOf(":core:common"),
            ":core:common" to emptySet()
        )
        allowed.forEach { (path, permitted) ->
            val module = project(path)
            module.configurations.forEach { configuration ->
                configuration.dependencies.withType(org.gradle.api.artifacts.ProjectDependency::class.java).forEach { dependency ->
                    check(dependency.path == path || dependency.path in permitted) {
                        "Forbidden dependency: $path -> ${dependency.path} (${configuration.name})"
                    }
                }
            }
        }
    }
}
