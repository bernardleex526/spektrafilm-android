# Keep JNI bridge class and native methods (matched by exact symbol name in libspektrafilm_jni.so)
-keep class com.spektrafilm.app.NativeBridge {
    native <methods>;
}
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

# Keep ZoomImageView hosted via Compose AndroidView
-keep class com.spektrafilm.app.ZoomImageView {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}

# Keep core state & metadata models clean for serialization and crash diagnostics
-keep class com.spektrafilm.app.EditState { *; }
-keep class com.spektrafilm.app.ProfileInfo { *; }
-keep class com.spektrafilm.app.StyleFilter { *; }
-keep class com.spektrafilm.app.ExifSnapshot { *; }

# Preserve source file and line numbers in stack traces
-keepattributes SourceFile,LineNumberTable

# Silence harmless annotation warnings from Kotlin / AndroidX dependencies
-dontwarn kotlin.annotations.jvm.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.**
