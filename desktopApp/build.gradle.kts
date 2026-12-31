import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

val appBuildGradleFile = rootProject.layout.projectDirectory.file("app/build.gradle.kts")
val appBuildGradleText = providers.fileContents(appBuildGradleFile).asText.get()
val parsedAppVersionName = Regex("""(?m)^\s*versionName\s*=\s*"([^"]+)"""")
    .find(appBuildGradleText)?.groupValues?.get(1)?.trim()
    ?: error("Could not parse versionName from app/build.gradle.kts")

tasks.test {
    // The screens are drawn by the processor, one core for each class of tests.
    maxParallelForks = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4)
    maxHeapSize = "2g"
    // What went wrong stands in the log, and not only where.
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
}

compose.desktop {
    application {
        mainClass = "com.example.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "FamilyTravelPlanner"
            packageVersion = parsedAppVersionName
            description = "Family Outing Travel Planner — Compose Multiplatform M3E"
            vendor = "chi20253032"
            windows {
                iconFile.set(project.file("../desktop/assets/app.ico"))
            }
        }
    }
}
