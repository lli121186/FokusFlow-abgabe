plugins {
    id("com.android.application") version "8.6.0"
    id("org.jetbrains.kotlin.android") version "2.0.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.0"
    id("com.google.gms.google-services")
}

android {
    namespace = "com.fokusflow.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.fokusflow.app"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    val propBaseUrl = (project.findProperty("API_BASE_URL") as String?)
    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            val releaseUrl = propBaseUrl ?: "https://fokusflow.example.com/"
            buildConfigField("String", "BASE_URL", "\"$releaseUrl\"")
        }
        debug {
            // Emulator points 10.0.2.2 to host localhost
            val debugUrl = propBaseUrl ?: "http://10.0.2.2:8080/"
            buildConfigField("String", "BASE_URL", "\"$debugUrl\"")
        }
    }
    
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    
    kotlinOptions {
        jvmTarget = "17"
    }
    
    buildFeatures {
        compose = true
        viewBinding = true
        buildConfig = true
    }
    
    composeOptions {
        kotlinCompilerExtensionVersion = "2.0.0"
    }
    
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
    buildToolsVersion = "36.1.0"
    dependenciesInfo {
        includeInApk = true
        includeInBundle = true
    }
}

dependencies {
    // Keep all Kotlin stdlib artifacts aligned to the compiler (2.0.0)
    implementation(platform("org.jetbrains.kotlin:kotlin-bom:2.0.0"))

    // Compose BOM for Kotlin 2.0.0
    implementation(platform("androidx.compose:compose-bom:2024.04.00"))
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.04.00"))

    // Hard pin Kotlin stdlib to avoid accidental 2.2.x pulls from transitive deps
    constraints {
        implementation("org.jetbrains.kotlin:kotlin-stdlib:2.0.0")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-common:2.0.0")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.0.0")
        implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.0")
    }

    // Android Core (versions compatible with Kotlin 2.0.0)
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.activity:activity-compose:1.9.0")
    
    // Jetpack Compose
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    
    // Navigation
    implementation("androidx.navigation:navigation-compose:2.7.7")
    
    // Networking (versions built with Kotlin <= 1.9, compatible with compiler 2.0)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.squareup.okio:okio:3.6.0")
    
    // Firebase
    implementation(platform("com.google.firebase:firebase-bom:34.7.0"))
    implementation("com.google.firebase:firebase-messaging:25.0.1")
    implementation("com.google.firebase:firebase-auth-ktx:23.2.1")
    
    // State Management
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.6.2")
    
    // Dependency Injection
    implementation("io.insert-koin:koin-android:3.5.3")
    implementation("io.insert-koin:koin-androidx-compose:3.5.3")
    
    // DataStore
    implementation("androidx.datastore:datastore-preferences:1.2.0")
    
    // Coroutines
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")
    
    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
