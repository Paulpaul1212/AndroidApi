

plugins {
    alias(libs.plugins.android.application)


}

android {
    namespace = "arch.emip.ong"
    compileSdk = 35

    defaultConfig {
        applicationId = "arch.emip.ong"
        minSdk = 26
        targetSdk = 35
        versionCode = 7
        versionName = "1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"https://arch.emip.ro/\"")
            buildConfigField("String", "DEMO_EMAIL", "\"demo1@arch.emip.ro\"")
            buildConfigField("String", "DEMO_PASSWORD", "\"DemoAccess2026!\"")
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "API_BASE_URL", "\"https://arch.emip.ro/\"")
            buildConfigField("String", "DEMO_EMAIL", "\"demo1@arch.emip.ro\"")
            buildConfigField("String", "DEMO_PASSWORD", "\"DemoAccess2026!\"")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }


}

dependencies {
    // Test
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    // Android Core
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")

    // Kotlin Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Lifecycle (for lifecycleScope)
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")

    // DataStore (for TokenManager — replaces SharedPreferences)
    implementation("androidx.datastore:datastore-preferences:1.0.0")

    // Retrofit + Gson (HTTP client)
    implementation("com.squareup.retrofit2:retrofit:2.9.0")
    implementation("com.squareup.retrofit2:converter-gson:2.9.0")
    // Security (EncryptedSharedPreferences)
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0-beta1")

    implementation("androidx.biometric:biometric:1.1.0")
    implementation("androidx.lifecycle:lifecycle-process:2.8.7")

    // OkHttp (for cookie jar + interceptor)
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")

    // Gson (JSON serialization)
    implementation("com.google.code.gson:gson:2.10.1")

    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.android.material:material:1.12.0")


}