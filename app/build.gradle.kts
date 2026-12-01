import java.util.Properties
import java.util.zip.ZipFile

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val versionMajor = 1
val versionMinor = 0
val versionPatch = 0
val computedVersionName = "$versionMajor.$versionMinor.$versionPatch"
val computedVersionCode = versionMajor * 10000 + versionMinor * 100 + versionPatch

android {
    namespace = "com.kizakiworks.pixelguise"
    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.kizakiworks.pixelguise"
        minSdk = 29
        targetSdk = 37
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val keystorePath = System.getenv("PIXELGUISE_KEYSTORE_PATH")
        val storePasswordEnv = System.getenv("PIXELGUISE_KEYSTORE_PASSWORD")
        val keyAliasEnv = System.getenv("PIXELGUISE_KEY_ALIAS")
        val keyPasswordEnv = System.getenv("PIXELGUISE_KEY_PASSWORD")
        if (!keystorePath.isNullOrBlank() &&
            !storePasswordEnv.isNullOrBlank() &&
            !keyAliasEnv.isNullOrBlank() &&
            !keyPasswordEnv.isNullOrBlank()
        ) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = storePasswordEnv
                keyAlias = keyAliasEnv
                keyPassword = keyPasswordEnv
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let {
                signingConfig = it
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(project(":core"))
    implementation(project(":hook"))

    compileOnly(libs.libxposed.api)
    implementation(libs.libxposed.service)
    implementation(libs.kotlinx.serialization.json)

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.runner)
}

tasks.register("verifyXposedApkDebug") {
    dependsOn("assembleDebug")
    doLast {
        verifyXposedApk(layout.buildDirectory.dir("outputs/apk/debug").get().asFile)
    }
}

tasks.register("verifyXposedApkRelease") {
    dependsOn("assembleRelease")
    doLast {
        verifyXposedApk(layout.buildDirectory.dir("outputs/apk/release").get().asFile)
    }
}

fun verifyXposedApk(apkDir: File) {
    val apk = apkDir.walkTopDown().firstOrNull { it.isFile && it.extension == "apk" }
        ?: error("APK not found under ${apkDir.absolutePath}")
    ZipFile(apk).use { zip ->
        val required = listOf(
            "META-INF/xposed/java_init.list",
            "META-INF/xposed/scope.list",
            "META-INF/xposed/module.prop",
            "assets/profiles/catalog.json",
            "assets/profiles/profiles.json",
        )
        required.forEach { path ->
            val entry = zip.getEntry(path)
                ?: error("Missing required entry $path in ${apk.name}")
            val content = zip.getInputStream(entry).bufferedReader().readText().trim()
            if (content.isEmpty()) {
                error("Entry $path in ${apk.name} is empty")
            }
        }
        val props = Properties().apply {
            zip.getInputStream(zip.getEntry("META-INF/xposed/module.prop")).use { load(it) }
        }
        val minApi = props.getProperty("minApiVersion")?.toIntOrNull()
            ?: error("Invalid minApiVersion in module.prop")
        val targetApi = props.getProperty("targetApiVersion")?.toIntOrNull()
            ?: error("Invalid targetApiVersion in module.prop")
        require(minApi >= 101 && targetApi >= 102) {
            "Unexpected Xposed API range: min=$minApi target=$targetApi"
        }
        val initClass = zip.getInputStream(zip.getEntry("META-INF/xposed/java_init.list"))
            .bufferedReader().readLines().firstOrNull { it.isNotBlank() }
            ?: error("java_init.list has no entry class")
        val dexDescriptor = "L${initClass.replace('.', '/')};".toByteArray(Charsets.UTF_8)
        val dexEntries = zip.entries().asSequence().filter { it.name.endsWith(".dex") }.toList()
        val found = dexEntries.any { dex ->
            val bytes = zip.getInputStream(dex).readBytes()
            indexOfBytes(bytes, dexDescriptor) >= 0
        }
        require(found) {
            "Entry class $initClass not found in APK dex files"
        }
        logger.lifecycle("Verified Xposed metadata & entry class ($initClass) in ${apk.name}")
    }
}

fun indexOfBytes(haystack: ByteArray, needle: ByteArray): Int {
    if (needle.isEmpty() || haystack.size < needle.size) return -1
    outer@ for (i in 0..(haystack.size - needle.size)) {
        for (j in needle.indices) {
            if (haystack[i + j] != needle[j]) continue@outer
        }
        return i
    }
    return -1
}
