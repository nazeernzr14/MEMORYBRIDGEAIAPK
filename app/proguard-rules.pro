# MemoryBridge AI Release ProGuard / R8 Keep Rules

# Preserve Firestore data models annotated with @Keep and in com.example.data.model
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class com.example.data.model.** { *; }
-keep class com.example.data.model.** { *; }

# Preserve Firebase Firestore & Auth reflection metadata
-keepattributes SourceFile,LineNumberTable
-keep class com.google.firebase.firestore.** { *; }
-keep class com.google.firebase.auth.** { *; }
-keep class com.google.firebase.storage.** { *; }

# Preserve AndroidX Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# Strip verbose debug logs in minified release builds
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
