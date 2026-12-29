import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Read straight from the file Firebase gives you, so the app still builds (unpaired only) without it.
val firebase: Map<String, String> = file("google-services.json").takeIf { it.exists() }?.let { f ->
    val json = JsonSlurper().parse(f) as Map<*, *>
    val project = json["project_info"] as Map<*, *>
    val client = (json["client"] as List<*>).map { it as Map<*, *> }.firstOrNull {
        val info = (it["client_info"] as Map<*, *>)["android_client_info"] as Map<*, *>
        info["package_name"] == "com.namepair.app"
    } ?: error("google-services.json has no Android app named com.namepair.app")
    mapOf(
        "project" to project["project_id"].toString(),
        "app" to (client["client_info"] as Map<*, *>)["mobilesdk_app_id"].toString(),
        "key" to ((client["api_key"] as List<*>).first() as Map<*, *>)["current_key"].toString(),
    )
} ?: emptyMap()

android {
    namespace = "com.namepair.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.namepair.app"
        minSdk = 26
        targetSdk = 35
        // CI sets GITHUB_RUN_NUMBER, so every cloud build gets a higher version than the last.
        val build = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionCode = build
        versionName = "1.$build"
        buildConfigField("String", "GITHUB_REPO", "\"bt1002/NamePair\"")
        buildConfigField("String", "FIREBASE_PROJECT", "\"${firebase["project"].orEmpty()}\"")
        buildConfigField("String", "FIREBASE_APP", "\"${firebase["app"].orEmpty()}\"")
        buildConfigField("String", "FIREBASE_KEY", "\"${firebase["key"].orEmpty()}\"")
    }

    // Fixed key (committed) so every cloud build can update the installed app in place.
    signingConfigs {
        getByName("debug") {
            storeFile = file("debug.keystore")
            storePassword = "android"
            keyAlias = "androiddebugkey"
            keyPassword = "android"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += listOf(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.ExperimentalFoundationApi",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
        )
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    testImplementation("junit:junit:4.13.2")
}
