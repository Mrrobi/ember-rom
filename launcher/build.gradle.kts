import com.android.build.api.variant.AndroidComponentsExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "org.ember.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.ember.launcher"
        minSdk = 31
        targetSdk = 36
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures {
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.activity:activity-compose:1.10.1")
}

// design/tokens.json is the one source for colours: turn it into Kotlin.
abstract class GenerateTokens : DefaultTask() {
    @get:InputFile
    abstract val tokens: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDir: DirectoryProperty

    @TaskAction
    fun run() {
        @Suppress("UNCHECKED_CAST")
        val json = groovy.json.JsonSlurper().parse(tokens.get().asFile) as Map<String, Any>
        @Suppress("UNCHECKED_CAST")
        val colors = json["color"] as Map<String, Any>
        val out = StringBuilder()
        out.append("// Generated from design/tokens.json. Do not edit.\n")
        out.append("package org.ember.launcher.theme\n\n")
        out.append("import androidx.compose.ui.graphics.Color\n\n")
        for (mode in listOf("dark", "light")) {
            @Suppress("UNCHECKED_CAST")
            val m = colors[mode] as Map<String, String>
            val name = mode.replaceFirstChar { it.uppercase() }
            out.append("object Ember$name {\n")
            for ((k, v) in m) {
                out.append("    val $k = Color(0xFF${v.removePrefix("#").uppercase()})\n")
            }
            out.append("}\n\n")
        }
        val dir = outputDir.get().asFile.resolve("org/ember/launcher/theme")
        dir.mkdirs()
        dir.resolve("EmberColors.kt").writeText(out.toString())
    }
}

val generateTokens = tasks.register<GenerateTokens>("generateTokens") {
    tokens.set(rootProject.layout.projectDirectory.file("design/tokens.json"))
    outputDir.set(layout.buildDirectory.dir("generated/tokens"))
}

extensions.getByType(AndroidComponentsExtension::class.java).onVariants { variant ->
    variant.sources.java?.addGeneratedSourceDirectory(generateTokens, GenerateTokens::outputDir)
}
