# ProGuard / R8 release rules for 家族お出かけ・旅行プランナー (v5.0.0)

-keepattributes SourceFile,LineNumberTable
-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Names stay readable in crash reports. What JSON, Firestore, AIDL, Room and Android look into by name stays
# whole; screens and components (com.example.core, com.example.ui) are only called by code, so R8 optimizes them.
-dontobfuscate
-keep class com.example.MainActivity { *; }
-keep class com.example.car.** { *; }
-keep class com.example.data.** { *; }
-keep class com.example.domain.** { *; }
-keep class com.example.optimize.** { *; }
-keep class com.example.receiver.** { *; }
-keep class com.example.service.** { *; }
-keep class com.example.shizuku.** { *; }
-keep class com.example.ui.viewmodel.** { *; }

# Moshi and Firestore read Kotlin classes through reflection.
-keep class kotlin.Metadata { *; }
-keep class kotlin.reflect.jvm.internal.** { *; }
-dontwarn org.jetbrains.annotations.**

# Keep Room entities, DAOs, and Database classes
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep Moshi models & generated adapters
-keep @com.squareup.moshi.JsonClass class * { *; }
-keep class * extends com.squareup.moshi.JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
}
-keepclassmembers class * {
    @com.squareup.moshi.Json <fields>;
}

# Keep app data models, catalogs, and Firestore/JSON payloads
-keep class com.example.data.models.** { *; }
-keep class com.example.data.catalog.** { *; }
-keep class com.example.data.sync.** { *; }
-keep class com.example.service.shiori.** { *; }

# Keep Android Auto CarAppService, Receivers, Shizuku UserService & Services
-keep class com.example.car.** { *; }
-keep class com.example.shizuku.** { *; }
-keep class rikka.shizuku.** { *; }
-keep class com.example.service.ShioriServerService { *; }
-keep class com.example.receiver.LiveUpdateDismissReceiver { *; }
-keep class * extends androidx.car.app.CarAppService { *; }
-keep class * extends androidx.car.app.Session { *; }

# OkHttp
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn okio.**

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# Firebase / Firestore / AI Logic / App Check / Credential Manager
-keep class com.google.firebase.ai.** { *; }
-keep class com.google.firebase.appcheck.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-dontwarn com.google.firebase.**
-dontwarn androidx.credentials.**
