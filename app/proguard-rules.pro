# ProGuard / R8 rules for torn-efficient (release builds).

# --- kotlinx.serialization --------------------------------------------------
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.torn.efficient.**$$serializer { *; }
-keepclassmembers class com.torn.efficient.** {
    *** Companion;
}
-keepclasseswithmembers class com.torn.efficient.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Ktor (OkHttp engine) ---------------------------------------------------
-keep class org.slf4j.** { *; }
-dontwarn org.slf4j.**
-keepclassmembers class io.ktor.** { volatile <fields>; }
-keep,includedescriptorclasses class io.ktor.** { *; }
-dontwarn io.ktor.**
-keep class okio.** { *; }
-dontwarn okio.**
-keep class okhttp3.** { *; }
-dontwarn okhttp3.**
-keep class com.squareup.** { *; }
-dontwarn com.squareup.**
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**

# --- Room -------------------------------------------------------------------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# --- Security / WorkManager -------------------------------------------------
-keep class androidx.security.crypto.** { *; }
-keep class androidx.work.** { *; }
-dontwarn androidx.work.**