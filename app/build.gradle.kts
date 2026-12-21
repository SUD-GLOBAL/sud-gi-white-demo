plugins { id("com.android.application") }

android {
    compileSdk = 37
    enableKotlin = false
    defaultConfig {
        minSdk = 26
        targetSdk = 37
        ndk.abiFilters.addAll(setOf("arm64-v8a", "armeabi-v7a"))
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
        isCoreLibraryDesugaringEnabled = true
    }
    buildTypes.named("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
}

apply(from = "demo.gradle")

dependencies {
    implementation(files("libs/sud-gi-white-game-only-release.aar"))
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.databinding:databinding-adapters:9.2.1")
    implementation("androidx.databinding:databinding-common:9.2.1")
    implementation("androidx.databinding:databinding-ktx:9.2.1")
    implementation("androidx.databinding:databinding-runtime:9.2.1")
    implementation("androidx.exifinterface:exifinterface:1.3.6")
    implementation("androidx.lifecycle:lifecycle-livedata:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.9.4")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.startup:startup-runtime:1.1.1")
    implementation("com.airbnb.android:lottie:3.7.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.squareup.okhttp3:okhttp:4.9.2")
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
