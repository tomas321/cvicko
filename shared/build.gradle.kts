import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.android.kmp.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

// CHANGELOG.md sa pribalí do appky ako Kotlin konštanta pre popup „Čo je nové“ (domain/WhatsNew.kt).
val generateChangelog by tasks.registering {
    val src = rootProject.layout.projectDirectory.file("CHANGELOG.md").asFile
    val outDir = layout.buildDirectory.dir("generated/changelog/kotlin").get().asFile
    inputs.file(src)
    outputs.dir(outDir)
    doLast {
        fun literal(s: String) = buildString {
            append('"')
            for (c in s) when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '$' -> append("\\$")
                '\n' -> append("\\n")
                '\t' -> append("\\t")
                '\r' -> {}
                else -> append(c)
            }
            append('"')
        }
        // po kúskoch, aby sa nenarazilo na limit dĺžky reťazcovej konštanty v JVM
        val chunks = src.readText().chunked(4000).joinToString(",\n    ") { literal(it) }
        val file = outDir.resolve("sk/cvicko/generated/Changelog.kt")
        file.parentFile.mkdirs()
        file.writeText(
            "// Vygenerované z CHANGELOG.md úlohou generateChangelog – needitovať.\n" +
                "package sk.cvicko.generated\n\n" +
                "val CHANGELOG_MD: String = listOf(\n    $chunks,\n).joinToString(\"\")\n",
        )
    }
}

kotlin {
    android {
        namespace = "sk.cvicko.shared"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
        withHostTest {}
    }

    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    compilerOptions {
        optIn.add("kotlin.uuid.ExperimentalUuidApi")
        optIn.add("kotlin.time.ExperimentalTime")
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.configure { kotlin.srcDir(generateChangelog) }
        commonMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.foundation)
            implementation(libs.compose.ui)
            implementation(libs.compose.material3)
            implementation(libs.androidx.navigation.compose)
            implementation(libs.androidx.lifecycle.viewmodel.compose)
            implementation(libs.androidx.lifecycle.runtime.compose)
            implementation(libs.room.runtime)
            implementation(libs.sqlite.bundled)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.core)
            api(libs.kotlinx.datetime)
        }
        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.work.runtime)
        }
        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

dependencies {
    add("kspAndroid", libs.room.compiler)
    add("kspIosArm64", libs.room.compiler)
    add("kspIosSimulatorArm64", libs.room.compiler)
    "androidRuntimeClasspath"(libs.compose.ui.tooling)
}

room3 {
    schemaDirectory("$projectDir/schemas")
}
