plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.expenseless.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.expenseless.app"
        minSdk = 26
        targetSdk = 35
        versionCode = 56
        versionName = "5.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.mlkit.text.recognition)
    implementation(libs.mlkit.barcode.scanning)
    implementation(libs.zxing.core)

    testImplementation(libs.junit)
    debugImplementation(libs.androidx.ui.tooling)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

tasks.register("packageVersionedApk") {
    description = "Archives older Expenseless-v*.apk files to archive/ and copies the new APK to project root."
    group = "build"
    doLast {
        val versionName = android.defaultConfig.versionName ?: "unknown"
        val rootDir = rootProject.projectDir
        val archiveDir = File(rootDir, "archive")
        if (!archiveDir.exists()) {
            archiveDir.mkdirs()
        }

        val currentApkName = "Expenseless-v$versionName.apk"

        rootDir.listFiles { file ->
            file.isFile &&
                file.name.startsWith("Expenseless-v") &&
                file.name.endsWith(".apk") &&
                file.name != currentApkName
        }?.forEach { oldApk ->
            val archivedTarget = File(archiveDir, oldApk.name)
            oldApk.copyTo(archivedTarget, overwrite = true)
            oldApk.delete()
            println("Archived older APK: ${oldApk.name} -> archive/${oldApk.name}")
        }

        val builtApk = listOf(
            layout.buildDirectory.file("outputs/apk/debug/app-debug.apk").get().asFile,
            layout.buildDirectory.file("intermediates/apk/debug/app-debug.apk").get().asFile
        ).firstOrNull { it.exists() }
        if (builtApk != null) {
            val targetApk = File(rootDir, currentApkName)
            builtApk.copyTo(targetApk, overwrite = true)
            println("Packaged new APK: ${targetApk.name}")
        }
    }
}

tasks.matching { it.name == "assembleDebug" }.configureEach {
    finalizedBy("packageVersionedApk")
}
