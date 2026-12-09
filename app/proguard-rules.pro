# Preserve annotations, generics, and Kotlin metadata for reflection/serialization
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Kotlinx Serialization (keeps all @Serializable models & generated $serializer classes intact)
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.mk.music.data.model.**$$serializer { *; }
-keepclassmembers class com.mk.music.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.mk.music.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.mk.music.data.model.** { *; }

# QuickJS JNI & native bridge (MUST keep all classes/methods invoked across JNI)
-keep class com.dokar.quickjs.** { *; }
-keepclassmembers class * {
    @com.dokar.quickjs.binding.* <methods>;
}

# Media3 / ExoPlayer & PlaybackService
-keep class com.mk.music.player.PlaybackService { *; }
-keep class androidx.media3.** { *; }

# OkHttp / Okio / Coil / Haze
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn dev.chrisbanes.haze.**
