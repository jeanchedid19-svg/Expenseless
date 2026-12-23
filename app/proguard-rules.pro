# Add project specific ProGuard rules here.
# Expenseless v2.5.0 release hardening rules

# Room Entities, DAOs, and Database
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keep class com.expenseless.app.data.** { *; }
-dontwarn androidx.room.paging.**

# Domain models & calculators (including JSON backup snapshot serialization)
-keep class com.expenseless.app.domain.** { *; }

# Keep AndroidManifest components (Widgets, BroadcastReceivers, Services, Application)
-keep public class com.expenseless.app.ExpenselessApplication
-keep public class com.expenseless.app.MainActivity
-keep public class com.expenseless.app.widget.** { *; }
-keep public class com.expenseless.app.receiver.** { *; }
-keep public class com.expenseless.app.service.** { *; }

# Kotlin Serialization / Reflection / org.json safety
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# Kotlin Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-dontwarn kotlinx.coroutines.**

# Jetpack Compose
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# v5.0.0 R8 Release Hardening: ML Kit (OCR & Barcode), CameraX & ZXing Core
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-keep class com.google.android.gms.** { *; }
-dontwarn com.google.android.gms.**
-keep class androidx.camera.** { *; }
-dontwarn androidx.camera.**
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# E2EE Sync & Typed Sheet Navigation
-keep class com.expenseless.app.ui.navigation.** { *; }
