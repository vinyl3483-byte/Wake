# Telefam Strict Release R8 Obfuscation, Shrinking & Security Rules
-optimizationpasses 5
-allowaccessmodification
-repackageclasses 'o'
-overloadaggressively
-renamesourcefileattribute T
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Strip all Android Log calls in Release builds to prevent info leakage
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
    public static int println(...);
}

# Preserve JNI native bridge methods invoked from libtelefam_core.so
-keepclasseswithmembernames,includedescriptorclasses class com.telefam.company.app.nativecore.TelefamNativeEngine {
    native <methods>;
}
-keep class com.telefam.company.app.nativecore.TelefamNativeEngine { *; }

# Preserve @Keep annotations
-keep class androidx.annotation.Keep
-keep @androidx.annotation.Keep class * { *; }
-keepclassmembers class * {
    @androidx.annotation.Keep *;
}

# Kotlinx Serialization runtime & generated serializers
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.telefam.company.app.network.**$$serializer { *; }
-keepclassmembers class com.telefam.company.app.network.** {
    *** Companion;
}
-keepclasseswithmembers class com.telefam.company.app.network.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor Client & OkHttp / Conscrypt / Credentials
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn java.lang.instrument.**
-keepclassmembers class * implements kotlinx.coroutines.CoroutineExceptionHandler { *; }

# Android Credential Manager & Google Identity Services
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }

# WorkManager Workers & Room Database
-keep class * extends androidx.work.CoroutineWorker { *; }
-keep class * extends androidx.room.RoomDatabase
-keep,includedescriptorclasses class com.telefam.company.app.data.local.**$$serializer { *; }
-keepclassmembers class com.telefam.company.app.data.local.** {
    *** Companion;
}
-keepclasseswithmembers class com.telefam.company.app.data.local.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve Signal Protocol native JNI methods & classes
-keep class org.signal.libsignal.** { *; }
-dontwarn org.signal.libsignal.**
-keepclasseswithmembernames,includedescriptorclasses class org.signal.libsignal.** {
    native <methods>;
}

-keep,includedescriptorclasses class com.telefam.company.app.e2ee.**$$serializer { *; }
-keepclassmembers class com.telefam.company.app.e2ee.** {
    *** Companion;
}
-keepclasseswithmembers class com.telefam.company.app.e2ee.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.telefam.company.app.stickers.**$$serializer { *; }
-keepclassmembers class com.telefam.company.app.stickers.** {
    *** Companion;
}
-keepclasseswithmembers class com.telefam.company.app.stickers.** {
    kotlinx.serialization.KSerializer serializer(...);
}


