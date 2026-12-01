plugins { alias(libs.plugins.android.application) }

android {
    namespace = "com.stillshelf.glasslab"
    compileSdk = 36
    defaultConfig {
        applicationId = "com.stillshelf.glasslab"
        minSdk = 24
        targetSdk = 36
        versionCode = 1
        versionName = "prototype"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    testImplementation(libs.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core.ktx)
    androidTestImplementation(libs.androidx.espresso.core)
}
