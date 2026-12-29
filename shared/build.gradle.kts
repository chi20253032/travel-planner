import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

abstract class GenerateAppBuildInfoTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appBuildFile: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun generate() {
        val buildFile = appBuildFile.get().asFile
        val text = buildFile.readText(Charsets.UTF_8)
        val versionName = Regex("""(?m)^\s*versionName\s*=\s*"([^"]+)"""")
            .find(text)?.groupValues?.get(1)?.trim()
            ?: error("Could not parse versionName from $buildFile")
        val versionCode = Regex("""(?m)^\s*versionCode\s*=\s*([0-9]+)""")
            .find(text)?.groupValues?.get(1)?.toIntOrNull()
            ?: error("Could not parse versionCode from $buildFile")
        val escapedVersionName = versionName
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")

        val outFile = outputDir.get().file("com/example/shared/AppBuildInfo.kt").asFile
        outFile.parentFile.mkdirs()
        outFile.writeText(
            """
            package com.example.shared

            object AppBuildInfo {
                const val APP_VERSION_NAME: String = "$escapedVersionName"
                const val APP_VERSION_CODE: Int = $versionCode
                const val ENGINE_LABEL: String = "Kotlin Multiplatform + Compose Multiplatform M3E ($escapedVersionName)"
                const val GITHUB_OWNER: String = "chi20253032"
                const val GITHUB_REPO: String = "travel-planner"
            }
            """.trimIndent() + "\n",
            Charsets.UTF_8
        )
    }
}

val generateAppBuildInfo = tasks.register<GenerateAppBuildInfoTask>("generateAppBuildInfo") {
    appBuildFile.set(rootProject.layout.projectDirectory.file("app/build.gradle.kts"))
    outputDir.set(layout.buildDirectory.dir("generated/source/buildInfo/commonMain/kotlin"))
}

kotlin {
    android {
        namespace = "com.example.shared"
        compileSdk { version = release(37) { minorApiLevel = 2 } }
        minSdk = 33
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        commonMain {
            kotlin.srcDir(generateAppBuildInfo.flatMap { it.outputDir })
            dependencies {
                api(libs.cmp.runtime)
                api(libs.cmp.foundation)
                api(libs.cmp.ui)
                api(libs.cmp.material3)
                api(libs.cmp.material.icons.extended)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)
                api(libs.androidx.room.common)
                implementation(libs.kyant.backdrop)
            }
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        // The phone and the computer both run Java, so what is written for it is shared as well.
        androidMain {
            kotlin.srcDir("src/javaMain/kotlin")
            dependencies { implementation(libs.zxing.core) }
        }
        val desktopMain by getting {
            kotlin.srcDir("src/javaMain/kotlin")
            dependencies {
                implementation(compose.desktop.common)
                implementation(libs.zxing.core)
            }
        }
        val desktopTest by getting {
            dependencies {
                implementation(libs.junit)
            }
        }
    }
}

tasks.matching { it.name == "desktopProcessResources" }.configureEach {
    if (this is org.gradle.api.tasks.Copy) {
        from(rootProject.file("app/src/main/res/drawable/img_travel_banner.jpg")) {
            into("drawable")
        }
        from(rootProject.file("data-patch")) {
            into("data-patch")
        }
    }
}
