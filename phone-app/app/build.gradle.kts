plugins {
    alias(libs.plugins.android.application)
}

android {
    namespace = "ru.pianolab.kid"
    compileSdk = 36

    defaultConfig {
        applicationId = "ru.pianolab.kid"
        minSdk = 28
        targetSdk = 36
        versionCode = 10
        versionName = "1.9"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}

dependencies {
    testImplementation(libs.junit)
}
