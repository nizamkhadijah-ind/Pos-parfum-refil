# ProGuard / R8 baseline keep rules for POS Parfum Refill (T23 Production Readiness).
# Note: Release minification (isMinifyEnabled) remains false until R8-shrunk release APKs
# are smoke-tested on a physical Android device (especially SQLCipher JNI & Room migrations).

# SQLCipher native bridge
-keep class net.zetetic.database.** { *; }
-keepclassmembers class net.zetetic.database.** { *; }

# Room database & generated implementations
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }
-dontwarn androidx.room.paging.**

# Retain line numbers for actionable crash reports without leaking secrets
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Preserve Kotlin metadata & annotations used by Room / reflection
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep class kotlin.Metadata { *; }

# Preserve ViewModel constructors invoked by ViewModelProvider.Factory
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}

# Strip verbose debug logs if R8 optimization is enabled in release
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
