buildscript {
    val agp_version by extra("8.6.0")
    dependencies {
        classpath("com.google.gms:google-services:4.4.4")
    }
}

plugins {
    id("com.android.application") version "8.6.0" apply false
    id("com.android.library") version "8.6.0" apply false
    id("org.jetbrains.kotlin.android") version "2.0.0" apply false
    id("com.google.gms.google-services") version "4.4.0" apply false
}

// Keep Kotlin stdlib aligned globally to the compiler (2.0.0)
allprojects {
    configurations.configureEach {
        resolutionStrategy {
            eachDependency {
                if (requested.group == "org.jetbrains.kotlin" && requested.name.startsWith("kotlin-stdlib")) {
                    useVersion("2.0.0")
                    because("Align Kotlin stdlib with compiler 2.0.0 and avoid 2.2.x from transitive deps")
                }
                if (requested.group == "com.squareup.okhttp3") {
                    useVersion("4.12.0")
                    because("OkHttp 5.x is built with Kotlin 2.2; stick to 4.12.0 for Kotlin 2.0 compiler compatibility")
                }
                if (requested.group == "com.squareup.okio") {
                    useVersion("3.6.0")
                    because("Okio 3.7+/5.x pulls Kotlin 2.2 metadata; use 3.6.0 to match Kotlin 2.0")
                }
            }
            force(
                "org.jetbrains.kotlin:kotlin-stdlib:2.0.0",
                "org.jetbrains.kotlin:kotlin-stdlib-common:2.0.0",
                "org.jetbrains.kotlin:kotlin-stdlib-jdk7:2.0.0",
                "org.jetbrains.kotlin:kotlin-stdlib-jdk8:2.0.0",
                "com.squareup.okhttp3:okhttp:4.12.0",
                "com.squareup.okhttp3:logging-interceptor:4.12.0",
                "com.squareup.okio:okio:3.6.0"
            )
        }
    }
}
