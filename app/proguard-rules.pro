# Keep kotlinx.serialization serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.kulykp47.rgbbledom.**$$serializer { *; }
-keepclassmembers class com.kulykp47.rgbbledom.** {
    *** Companion;
}
-keepclasseswithmembers class com.kulykp47.rgbbledom.** {
    kotlinx.serialization.KSerializer serializer(...);
}
