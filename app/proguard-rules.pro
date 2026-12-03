# Shrink dead classes & resources quickly without whole-program SSA optimization
-dontoptimize
-dontobfuscate

# --- NewPipeExtractor + Mozilla Rhino + Protobuf + Jsoup ---
-keep class org.schabi.newpipe.** { *; }
-keep class org.mozilla.javascript.** { *; }
-keep class org.mozilla.classfile.ClassFileWriter { *; }
-keep class com.grack.nanojson.** { *; }
-keep class com.google.protobuf.** { *; }
-keep class org.jsoup.** { *; }

-dontwarn org.mozilla.javascript.**
-dontwarn org.mozilla.classfile.**
-dontwarn org.schabi.newpipe.**
-dontwarn org.jsoup.**
-dontwarn javax.annotation.**
-dontwarn javax.script.**
-dontwarn java.lang.invoke.StringConcatFactory
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# --- Kotlinx Serialization models ---
-keepattributes *Annotation*, InnerClasses
-keep class com.lofifireplace.mobile.model.** { *; }
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.lofifireplace.mobile.model.**$$serializer { *; }
-keepclassmembers class com.lofifireplace.mobile.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.lofifireplace.mobile.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# --- Media3 ExoPlayer & MediaSessionService ---
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**
