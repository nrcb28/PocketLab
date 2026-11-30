plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}
val pocketlabLocalAi = providers.gradleProperty("pocketlabLocalAi").orElse("true").map { it.toBooleanStrict() }
val pocketlabNativeMath = providers.gradleProperty("pocketlabNativeMath").orElse("false").map { it.toBooleanStrict() }
val pocketlabRustMath = providers.gradleProperty("pocketlabRustMath").orElse("false").map { it.toBooleanStrict() }
require(!pocketlabRustMath.get()||pocketlabNativeMath.get())
android {
    namespace = "com.pocketlab.android"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.pocketlab.android"
        minSdk = 29
        targetSdk = 35
        versionCode = 33
        versionName = "1.0.0-beta14"
        buildConfigField("boolean","LOCAL_AI_INCLUDED",pocketlabLocalAi.get().toString())
        buildConfigField("boolean","NATIVE_MATH_INCLUDED",pocketlabNativeMath.get().toString())
        buildConfigField("boolean","RUST_MATH_INCLUDED",pocketlabRustMath.get().toString())
        if(pocketlabNativeMath.get()) externalNativeBuild { cmake { arguments += "-DPOCKETLAB_RUST="+(if(pocketlabRustMath.get())"ON" else "OFF") } }
        if(pocketlabNativeMath.get()) ndk { abiFilters += listOf("arm64-v8a","armeabi-v7a","x86_64") }
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if(pocketlabNativeMath.get()) {
        ndkVersion = "27.2.12479018"
        externalNativeBuild { cmake { path = file("src/main/cpp/CMakeLists.txt"); version = "3.22.1" } }
    }
    sourceSets.getByName("main").java.srcDir(if (pocketlabLocalAi.get()) "src/localAi/kotlin" else "src/noLocalAi/kotlin")
    buildFeatures { compose = true; buildConfig = true; shaders = pocketlabNativeMath.get() }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    if (pocketlabLocalAi.get()) {
        implementation("com.google.mlkit:genai-prompt:1.0.0-beta4")
        implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    }
    // Bundled Latin OCR works independently of the optional generative model.
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation("androidx.camera:camera-view:1.4.1")
    implementation("com.google.zxing:core:3.5.4")
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.datastore)
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    implementation(project(":core:domain"))
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.material)
    implementation(libs.compose.ui)
    implementation(libs.compose.foundation)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.compose)
    implementation(libs.coroutines)
}
