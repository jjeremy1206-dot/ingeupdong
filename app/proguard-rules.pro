# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.ingeupdong.android.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.ingeupdong.android.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
