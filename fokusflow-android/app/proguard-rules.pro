# Proguard rules for FokusFlow App

# Retrofit
-keep class retrofit2.** { *; }
-keepattributes Signature
-keepattributes Exceptions

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Gson
-keep class com.google.gson.** { *; }
-keepclassmembers,allowobfuscation class * {
  @com.google.gson.annotations.SerializedName <fields>;
}

# Firebase
-keep class com.google.firebase.** { *; }
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.firebase.**
-dontwarn com.google.android.gms.**

# Coroutines
-keep class kotlinx.coroutines.** { *; }

# Koin
-keep class org.koin.** { *; }
-dontwarn org.koin.**

# App Models
-keep class com.fokusflow.app.domain.models.** { *; }
-keep class com.fokusflow.app.data.remote.** { *; }
-keep class com.fokusflow.app.data.repository.** { *; }

# Keep names of classes with Compose annotations
-keep @androidx.compose.runtime.Composable class * { *; }

# Enum support
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
