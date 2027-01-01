# Preserve runtime reflection metadata
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, Exceptions, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Shrink unused code & resources WITHOUT breaking reflection (SQLCipher, Tink, Room, Gson, WorkManager)
-dontobfuscate

# Keep app package models, ViewModels, Workers, Room DB & Billing DTOs
-keep class com.example.database.** { *; }
-keep class com.example.models.** { *; }
-keep class com.example.workers.** { *; }
-keep class com.example.billing.** { *; }
-keep class com.example.clinical.** { *; }
-keep class com.example.utils.** { *; }
-keep class com.example.ai.** { *; }
-keep class com.example.auth.** { *; }
-keep class com.example.util.** { *; }
-keep class com.example.ui.settings.** { *; }
-keep class androidx.health.connect.** { *; }
-dontwarn androidx.health.connect.**
-keep class * extends androidx.lifecycle.ViewModel { *; }
-keep class * extends androidx.lifecycle.AndroidViewModel { *; }
-keep class * extends androidx.work.ListenableWorker { *; }

# Room
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# SQLCipher (native JNI bindings MUST be kept)
-keep class net.sqlcipher.** { *; }
-keep class net.sqlcipher.database.** { *; }
-dontwarn net.sqlcipher.**

# EncryptedSharedPreferences & Google Tink Crypto
-keep class com.google.crypto.tink.** { *; }
-keep class androidx.security.crypto.** { *; }
-dontwarn com.google.crypto.tink.**

# Gson / Moshi / Retrofit / OkHttp
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keep class com.squareup.moshi.** { *; }
-keep interface com.squareup.moshi.** { *; }
-keepattributes Signature
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-dontwarn retrofit2.**
-dontwarn okhttp3.**
-dontwarn okio.**

# Compose & AndroidX Biometric
-keep class androidx.compose.ui.platform.** { *; }
-keep class androidx.biometric.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
