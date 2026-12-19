import java.util.Properties

/** The cloud AI's address, model and key, from local.properties (never committed). Empty means: no cloud AI. */
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun aiProp(name: String): String = (localProps.getProperty(name) ?: "").replace("\\", "\\\\").replace("\"", "\\\"")

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "app.sparsh.graph"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }   // Compose 1.13 needs API 37.1 or later
    }

    defaultConfig {
        applicationId = "app.sparsh.graph"
        minSdk = 31
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "AI_BASE_URL", "\"${aiProp("ai.baseUrl")}\"")
        buildConfigField("String", "AI_MODEL", "\"${aiProp("ai.model")}\"")
        // A fast, cheap vision model for live description; the main model is used when this is not set.
        buildConfigField("String", "AI_FAST_MODEL", "\"${aiProp("ai.fastModel")}\"")
        buildConfigField("String", "AI_API_KEY", "\"${aiProp("ai.apiKey")}\"")
        ndk {
            abiFilters += "arm64-v8a"   // one copy of OpenCV, not four
            // An emulator on a laptop is x86_64. Add it only when asked: ./gradlew -Pemulator ...
            if (providers.gradleProperty("emulator").isPresent) abiFilters += "x86_64"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("debug")   // prototype round: debug-signed release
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
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.coroutines.android)
    implementation(libs.opencv)
    implementation(libs.mlkit.text)
    implementation(libs.mlkit.text.devanagari)
    implementation(libs.mlkit.labeling)
    implementation(libs.mlkit.objects)
    implementation(libs.camerax.camera2)
    implementation(libs.camerax.lifecycle)
    implementation(libs.camerax.view)
    implementation(libs.mlkit.genai.prompt)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
