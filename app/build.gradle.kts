plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val rahaApiBaseUrl = providers.gradleProperty("RAHA_API_BASE_URL").orElse("").get()
val firebaseApiKey = providers.gradleProperty("FIREBASE_API_KEY").orElse("").get()
val firebaseAppId = providers.gradleProperty("FIREBASE_APP_ID").orElse("").get()
val firebaseProjectId = providers.gradleProperty("FIREBASE_PROJECT_ID").orElse("").get()

android {
    namespace = "com.hamed.raha"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.hamed.raha"
        minSdk = 24
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "RAHA_API_BASE_URL", "\"$rahaApiBaseUrl\"")
        buildConfigField("String", "FIREBASE_API_KEY", "\"$firebaseApiKey\"")
        buildConfigField("String", "FIREBASE_APP_ID", "\"$firebaseAppId\"")
        buildConfigField("String", "FIREBASE_PROJECT_ID", "\"$firebaseProjectId\"")
    }

    buildTypes { release { isMinifyEnabled = false } }
    buildFeatures { buildConfig = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation(platform("com.google.firebase:firebase-bom:34.0.0"))
    implementation("com.google.firebase:firebase-auth")
}
