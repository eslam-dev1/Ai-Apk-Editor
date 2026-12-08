# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.

# Keep REAndroid ARSCLib / APKEditor-ng classes and reflection targets
-keep class com.reandroid.** { *; }
-dontwarn com.reandroid.**

# Keep apksig classes
-keep class com.android.apksig.** { *; }
-keep class com.android.tools.build.apksig.** { *; }
-dontwarn com.android.apksig.**

# Keep Retrofit / Gson chat completion models and API interfaces
-keep class com.example.data.remote.** { *; }

# Keep MediaPipe GenAI LlmInference JNI classes
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**

# Preserve stack trace line numbers for Log screen error reporting
-keepattributes SourceFile,LineNumberTable
