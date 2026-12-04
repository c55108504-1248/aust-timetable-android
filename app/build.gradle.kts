plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "cn.aust.mytimetable"
    compileSdk = 37
    buildToolsVersion = "36.0.0"

    defaultConfig {
        applicationId = "cn.aust.mytimetable"
        minSdk = 26
        targetSdk = 37
        versionCode = 29
        versionName = "2.1.0-beta.5"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("localRelease") {
            val signingFile = providers.environmentVariable("SHIKE_KEYSTORE_FILE").orNull
            if (signingFile != null) {
                storeFile = file(signingFile)
                storePassword = providers.environmentVariable("SHIKE_STORE_PASSWORD").orNull
                keyAlias = "shike"
                keyPassword = providers.environmentVariable("SHIKE_STORE_PASSWORD").orNull
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            ndk {
                abiFilters += listOf("arm64-v8a")
            }
            signingConfig = signingConfigs.getByName("localRelease")
        }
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
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    // Material 3 Expressive（流光实验版）需要 1.5.0 才有的 HorizontalFloatingToolbar /
    // LinearWavyProgressIndicator / MaterialExpressiveTheme，因此显式钉 material3:1.5.0。
    // 不升 BOM：BOM 2026.11.01 会把 foundation/ui 顶到 1.13.0，而 1.13.0 的 AAR 元数据要求
    // compileSdk >= 37.1（当前工程与设备只装到 android-37.0），会直接中断 checkDebugAarMetadata。
    // 因此保留 BOM 2025.08.01 提供其余 compose 坐标，只用这一行把 material3 及其传递的
    // compose 1.12.0（material3:1.5.0 的 POM 最低要求）解出来，版本自洽且不动 compileSdk。
    // haze 仍锁死 1.7.1（第三方坐标，不在 compose BOM 约束表内）。
    implementation(platform("androidx.compose:compose-bom:2025.08.01"))
    implementation("androidx.compose.material3:material3:1.5.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.ui:ui")
    implementation("dev.chrisbanes.haze:haze:1.7.1")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("androidx.room:room-runtime:2.8.5")
    implementation("androidx.work:work-runtime:2.10.5")
    implementation("androidx.camera:camera-core:1.4.2")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.mlkit:barcode-scanning:17.3.0")
    ksp("androidx.room:room-compiler:2.8.5")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
}
