# The release build is intentionally not minified (see app/build.gradle.kts):
# the APK is a few hundred kilobytes and the reading position is stored as JSON, which R8
# could silently strip. These keeps are still useful if minification is turned on later.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

-keepclassmembers class com.raspi.watch.data.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.raspi.watch.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
