import org.gradle.internal.os.OperatingSystem
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val rustCrateDir = rootProject.file("rust/spektrafilm-jni")
val upstreamDataDir = rootProject.file("third_party/spektrafilm-rs/data")
val jniLibsOut = layout.projectDirectory.dir("src/main/jniLibs")
val generatedAssets = layout.buildDirectory.dir("generated/spektrafilm-assets")

android {
    namespace = "com.spektrafilm.app"
    compileSdk = 36
    ndkVersion = "28.2.13676358"

    defaultConfig {
        applicationId = "com.spektrafilm.app"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.2.0"
        ndk { abiFilters += listOf("arm64-v8a") }
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            // Personal-use build: sign release with the debug key so it installs directly.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    sourceSets["main"].assets.srcDir(generatedAssets)

    packaging {
        jniLibs.useLegacyPackaging = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2026.06.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.activity:activity-compose:1.13.1")
    implementation("androidx.exifinterface:exifinterface:1.4.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
}

/** Spectral data (profiles, LUTs, filters) shipped as assets/spektrafilm-data. */
val copySpektrafilmData by tasks.registering(Sync::class) {
    from(upstreamDataDir) {
        include("profiles/**", "luts/**", "filters/**")
    }
    into(generatedAssets.map { it.dir("spektrafilm-data") })
}

/** Cross-compile the Rust JNI bridge for arm64 with cargo-ndk. */
val cargoNdkBuild by tasks.registering(Exec::class) {
    workingDir = rustCrateDir
    val cargo = File(System.getProperty("user.home"), ".cargo/bin/cargo" + if (OperatingSystem.current().isWindows) ".exe" else "")
    executable = if (cargo.exists()) cargo.absolutePath else "cargo"
    args("ndk", "-t", "arm64-v8a", "--platform", "29", "-o", jniLibsOut.asFile.absolutePath, "build", "--release")
    // Windows gnu host toolchain needs a `dlltool` for build scripts; we ship the NDK's llvm-dlltool there.
    val hostBin = File(System.getProperty("user.home"), "Android/hostbin")
    if (hostBin.isDirectory) {
        environment("PATH", hostBin.absolutePath + File.pathSeparator + System.getenv("PATH"))
    }
    // Resolve NDK lazily at execution time so tasks run with `-x cargoNdkBuild` work when NDK is absent.
    doFirst {
        val ndkDir = android.ndkDirectory
        if (ndkDir.exists()) {
            environment("ANDROID_NDK_HOME", ndkDir.absolutePath)
        }
    }
    inputs.dir(rustCrateDir.resolve("src"))
    inputs.file(rustCrateDir.resolve("Cargo.toml"))
    inputs.dir(rootProject.file("third_party/spektrafilm-rs/crates"))
    outputs.dir(jniLibsOut)
}

tasks.named("preBuild") {
    dependsOn(copySpektrafilmData, cargoNdkBuild)
}
