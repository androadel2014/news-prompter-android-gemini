# Keep Kotlinx Serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.andrewmetry.newspromptergemini.data.**$$serializer { *; }
-keepclassmembers class com.andrewmetry.newspromptergemini.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.andrewmetry.newspromptergemini.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
