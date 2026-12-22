import java.io.OutputStream
import java.net.URI
import java.security.DigestInputStream
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Version comes from CI (run number) so every release on main updates in place.
val buildNumber = (System.getenv("BUILD_NUMBER") ?: "1").toInt()

android {
    namespace = "io.github.adamstottdev.eufytv"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.adamstottdev.eufytv"
        minSdk = 26
        targetSdk = 35
        versionCode = buildNumber
        versionName = "0.1.$buildNumber"
        // One APK for 64-bit ARM (SHIELD) and 32-bit ARM (many cheaper boxes, Chromecast with Google TV).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        // Starts Node.js on 32-bit ARM; the node-bridge library does it on 64-bit.
        externalNativeBuild {
            cmake {
                abiFilters += "armeabi-v7a"
                arguments += "-DANDROID_STL=c++_shared"
            }
        }
    }

    externalNativeBuild {
        cmake {
            path = file("src/main/cpp/CMakeLists.txt")
            version = "3.22.1"
        }
    }

    // The Node runtime is loaded from the app's native library folder, so keep libraries as real files.
    packaging {
        jniLibs { useLegacyPackaging = true }
    }

    sourceSets["main"].assets.srcDir(layout.buildDirectory.dir("generated/bridge"))
    sourceSets["main"].jniLibs.srcDir(layout.buildDirectory.dir("generated/node32"))

    signingConfigs {
        create("release") {
            val ks = System.getenv("SIGNING_KEYSTORE_PATH")
            if (ks != null) {
                storeFile = file(ks)
                storePassword = System.getenv("SIGNING_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("SIGNING_KEY_ALIAS")
                keyPassword = System.getenv("SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (System.getenv("SIGNING_KEYSTORE_PATH") != null) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Bundles bridge/ (the Eufy connection, run by the embedded Node.js) into the app's assets.
val bundleBridge by tasks.registering(Exec::class) {
    val bridgeDir = rootProject.file("bridge")
    val outDir = layout.buildDirectory.dir("generated/bridge/eufy-bridge")
    inputs.dir(bridgeDir.resolve("src"))
    inputs.files(bridgeDir.resolve("package.json"), bridgeDir.resolve("package-lock.json"), bridgeDir.resolve("build.mjs"))
    outputs.dir(outDir)
    workingDir = bridgeDir
    val windows = System.getProperty("os.name").lowercase().contains("windows")
    val shell = if (windows) listOf("cmd", "/c") else listOf("sh", "-c")
    commandLine(shell + "npm ci --no-audit --no-fund && node build.mjs \"${outDir.get().asFile.absolutePath}\"")
}
tasks.named("preBuild") { dependsOn(bundleBridge) }

// Node.js for 32-bit ARM, from the nodejs-mobile project's npm package. MIT licensed.
// Its last release is Node 18; no newer Node has been published for 32-bit Android.
val fetchNode32 by tasks.registering {
    val url = "https://registry.npmjs.org/nodejs-mobile-react-native/-/nodejs-mobile-react-native-18.20.4.tgz"
    val sha256 = "abd4b954dc69ddedb57c1e44906e84ffe7cbb21674faf43c85fa60257122bd12"
    val archive = layout.buildDirectory.file("downloads/nodejs-mobile-18.20.4.tgz")
    val outDir = layout.buildDirectory.dir("generated/node32")
    inputs.property("sha256", sha256)
    outputs.dir(outDir)
    doLast {
        val file = archive.get().asFile
        fun checksum() = MessageDigest.getInstance("SHA-256").let { md ->
            file.inputStream().use { DigestInputStream(it, md).copyTo(OutputStream.nullOutputStream()) }
            md.digest().joinToString("") { "%02x".format(it) }
        }
        if (!file.exists() || checksum() != sha256) {
            file.parentFile.mkdirs()
            URI(url).toURL().openStream().use { input -> file.outputStream().use { input.copyTo(it) } }
            check(checksum() == sha256) { "The Node.js download doesn't match its checksum: $url" }
        }
        copy {
            from(tarTree(file)) { include("package/android/libnode/bin/armeabi-v7a/libnode.so") }
            into(outDir)
            eachFile { path = "armeabi-v7a/$name" }
            includeEmptyDirs = false
        }
    }
}
tasks.named("preBuild") { dependsOn(fetchNode32) }

dependencies {
    // Node.js for Android (in-process, arm64) and its loader. MIT licensed.
    implementation("io.github.fellow99:node-bridge:0.2.0")
    runtimeOnly("io.github.fellow99:node-runtime:24.22.1")
    // QR code for signing in from a phone.
    implementation("com.google.zxing:core:3.5.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("androidx.preference:preference-ktx:1.2.1")
    // Checks GitHub releases for a new version and installs it. MIT licensed.
    implementation("io.github.adam-stott-dev:android-app-auto-update:1.1.1")
}
