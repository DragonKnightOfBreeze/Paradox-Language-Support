pluginManagement {
    val kotlinVersion = providers.gradleProperty("kotlinVersion").get()
    val intellijVersion = providers.gradleProperty("intellijVersion").get()
    val koverVersion = providers.gradleProperty("koverVersion").get()

    repositories {
        if (providers.environmentVariable("CI").orNull.toBoolean()) {
            maven("https://maven-central.storage-download.googleapis.com/maven2/")
        }
        mavenCentral()
        gradlePluginPortal()
    }

    resolutionStrategy {
        // Resolve the Kotlin Gradle plugins from their implementation modules directly,
        // so a transiently unavailable plugin marker artifact cannot break the build in CI.
        eachPlugin {
            val kotlinModule = when (requested.id.id) {
                "org.jetbrains.kotlin.jvm" -> "kotlin-gradle-plugin"
                "org.jetbrains.kotlin.plugin.allopen" -> "kotlin-allopen"
                "org.jetbrains.kotlin.plugin.serialization" -> "kotlin-serialization"
                else -> null
            }
            if (kotlinModule != null) useModule("org.jetbrains.kotlin:$kotlinModule:$kotlinVersion")
        }
    }

    plugins {
        id("org.jetbrains.kotlin.jvm") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.allopen") version kotlinVersion
        id("org.jetbrains.kotlin.plugin.serialization") version kotlinVersion
        id("org.jetbrains.intellij.platform") version intellijVersion
        id("org.jetbrains.intellij.platform.grammarkit") version intellijVersion
        id("org.jetbrains.kotlinx.kover") version koverVersion
    }
}
