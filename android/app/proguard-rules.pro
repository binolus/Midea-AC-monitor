-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.binolus.mideaacmonitor.data.**$$serializer { *; }
-keepclassmembers class com.binolus.mideaacmonitor.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.binolus.mideaacmonitor.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
