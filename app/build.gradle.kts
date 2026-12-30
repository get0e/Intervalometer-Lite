plugins {
    alias(libs.plugins.android)
    alias(libs.plugins.kotlin)

}

android {
    namespace = "io.openinterval"
    compileSdk = 36
    defaultConfig {
        applicationId = "io.openinterval"
        minSdk = 28
        targetSdk = 36
        versionCode = 4
        versionName = "1.0.0-beta.3"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildTypes {
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }
}

dependencies {
    implementation(libs.coroutines)
    testImplementation(libs.junit)
    testImplementation(libs.virtualtime)
}
