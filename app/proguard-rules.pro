# Stardusty Android TV R8 / ProGuard Rules

# Preserve domain models & Serializable classes passed via intents/bundles
-keep class com.awsomeone.just_in_time_stream.model.** { *; }
-keepclassmembers class * implements java.io.Serializable {
    static final long serialVersionUID;
    private static final java.io.ObjectStreamField[] serialPersistentFields;
    !static !transient <fields>;
    private void writeObject(java.io.ObjectOutputStream);
    private void readObject(java.io.ObjectInputStream);
    java.lang.Object writeReplace();
    java.lang.Object readResolve();
}

# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.awsomeone.just_in_time_stream.core.network.api.**$$serializer { *; }
-keepclassmembers class com.awsomeone.just_in_time_stream.core.network.api.** {
    *** Companion;
}

# Media3 / ExoPlayer
-dontwarn androidx.media3.**
-keep class androidx.media3.** { *; }

# Coil 3 & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn coil3.**
