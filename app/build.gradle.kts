import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}


val releaseStoreFilePath = providers.gradleProperty("RANGKAIKATA_STORE_FILE").orNull
val releaseStorePassword = providers.gradleProperty("RANGKAIKATA_STORE_PASSWORD").orNull
val releaseKeyAlias = providers.gradleProperty("RANGKAIKATA_KEY_ALIAS").orNull
val releaseKeyPassword = providers.gradleProperty("RANGKAIKATA_KEY_PASSWORD").orNull

android {
    namespace = "com.contoh.kumpulanpantun"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.gplonly.rangkaikata"
        minSdk = 24
        targetSdk = 37
        versionCode = 3
        versionName = "1.0.2"
    }

    signingConfigs {
        create("release") {
            storeFile = file(requireNotNull(releaseStoreFilePath))
            storePassword = requireNotNull(releaseStorePassword)
            keyAlias = requireNotNull(releaseKeyAlias)
            keyPassword = requireNotNull(releaseKeyPassword)
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        create("releaseTest") {
            initWith(getByName("release"))
            applicationIdSuffix = ".test"
            versionNameSuffix = "-test"
            signingConfig = signingConfigs.getByName("release")
        }

        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        viewBinding = true
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.fragment)
    implementation(libs.androidx.recyclerview)
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)
}
