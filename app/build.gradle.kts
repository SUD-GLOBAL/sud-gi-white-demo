plugins { id("com.android.application") }

android {
    compileSdk = 37
    useLibrary("org.apache.http.legacy", false)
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
    implementation(files("libs/sud-gi-white-game-only-release-v1.2.1.23.aar"))

    // 穿山甲与 GroMore C2S
    implementation(files("libs/taku-c2s/anythink_network_csj_mix_7.8.1.4.1.1.aar"))
    implementation(files("libs/taku-c2s/anythink_network_mobrain_mix_plus_7.8.1.4.1.2.aar"))
    implementation(files("libs/taku-c2s/open_ad_sdk_7.8.1.4.aar"))

    // AndroidX
    implementation("androidx.annotation:annotation:1.9.1")
    implementation("androidx.appcompat:appcompat:1.7.1")
    implementation("androidx.browser:browser:1.4.0")
    implementation("androidx.constraintlayout:constraintlayout:2.2.2")
    implementation("androidx.core:core:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.exifinterface:exifinterface:1.3.6")
    implementation("androidx.legacy:legacy-support-v4:1.0.0")
    implementation("androidx.lifecycle:lifecycle-livedata:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel:2.9.4")
    implementation("androidx.localbroadcastmanager:localbroadcastmanager:1.1.0")
    implementation("androidx.recyclerview:recyclerview:1.4.0")
    implementation("androidx.startup:startup-runtime:1.1.1")

    // DataBinding
    implementation("androidx.databinding:databinding-adapters:9.2.1")
    implementation("androidx.databinding:databinding-common:9.2.1")
    implementation("androidx.databinding:databinding-ktx:9.2.1")
    implementation("androidx.databinding:databinding-runtime:9.2.1")

    // 其他第三方依赖
    implementation("com.airbnb.android:lottie:3.7.0")
    implementation("com.github.bumptech.glide:glide:4.16.0")
    implementation("com.google.android.material:material:1.13.0")
    implementation("com.squareup.okhttp3:okhttp:4.9.2")

    // 优量汇
    implementation("com.anythink.sdk:adapter-taku-gdt:4.710.1580.1.0")
    implementation("com.qq.e.union:union:4.710.1580")

    // 酷盈 ADX
    implementation("com.anythink.sdk:adapter-taku-sdm:6.5.90.1.0")
    implementation("com.smartdigimkttech.sdk:sdm-sdk-cn:6.5.90")

    // Taku Core
    implementation("com.anythink.sdk:core-taku:6.6.40")

    // Java API 反糖化
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.5")
}
