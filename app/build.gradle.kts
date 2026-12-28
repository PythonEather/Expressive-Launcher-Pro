import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.isFile) f.inputStream().use(::load)
}
val aiWorkerUrl = (localProps.getProperty("ai.worker.url")
    ?: System.getenv("EXPRESSIVE_AI_WORKER_URL")
    ?: "").trim().replace("\"", "\\\"")

android {
    namespace = "com.example.expressivelauncher"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }
    ndkVersion = "28.2.13676358"
    externalNativeBuild {
        ndkBuild {
            path = file("src/main/jni/Android.mk")
        }
    }

    defaultConfig {
        applicationId = "com.pythoneather.expressivelauncher"
        minSdk = 27
        targetSdk = 36
        // versionCode обязательно расти: иначе часть установщиков не ставит APK поверх уже
        // установленной версии и пишет «Приложение не установлено»
        versionCode = 72
        versionName = "1.0beta58"

        buildConfigField("String", "AI_WORKER_URL", "\"$aiWorkerUrl\"")

        ndk {
            abiFilters += listOf("armeabi-v7a", "arm64-v8a")
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        // V1 (JAR) нужен старым и сторонним установщикам, V3 — Android 9+. Подпись остаётся тем же
        // отладочным ключом, поэтому обновления ставятся поверх прошлых сборок без удаления
        getByName("debug") {
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        // The private release key: CI writes RELEASE_* into local.properties from GitHub secrets. It is never in the repo.
        val store = localProps.getProperty("RELEASE_STORE_FILE")
        if (store != null) {
            create("release") {
                storeFile = file(store)
                storeType = "pkcs12"
                storePassword = localProps.getProperty("RELEASE_STORE_PASSWORD")
                keyAlias = localProps.getProperty("RELEASE_KEY_ALIAS")
                keyPassword = localProps.getProperty("RELEASE_KEY_PASSWORD")
                enableV1Signing = true
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }
    buildTypes {
        release {
            // Ревизия git и путь к проекту не попадают в APK
            vcsInfo.include = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Подпись отладочным ключом: оптимизированную сборку ставится поверх релизов с тем же ключом без удаления данных
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
        // Отладочная сборка ставится рядом с обычной как отдельное приложение (как у Expressive Keyboard)
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            isDebuggable = true
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        localeFilters += listOf("en", "ru", "de", "es", "fr")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.material.kolor)
    implementation(libs.liquid)
    // Ставит профили Compose при установке: без них первые анимации идут через интерпретатор и заметно дёргаются
    implementation(libs.androidx.profileinstaller)
    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
