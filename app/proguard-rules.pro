# ProGuard / R8 keep rules for M.G STREAMING
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations

# Retrofit & OkHttp
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes Exceptions

# Moshi DTOs
-keepclassmembers class com.example.data.remote.** { *; }
-keepclassmembers class com.example.domain.model.** { *; }

# Media3 ExoPlayer
-keep class androidx.media3.** { *; }
