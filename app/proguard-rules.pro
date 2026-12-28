# Keep Room & Serialization classes
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class * {
    @kotlinx.serialization.* <fields>;
}
-keep class com.thrux.watchstudio.core.model.** { *; }
