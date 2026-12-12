# RecMe Proguard & R8 Optimization Keep Rules

# Keep Jetpack Compose & ViewModel entry points
-keep class com.recme.recorder.** { *; }

# Keep MediaCodec & MediaProjection engine classes
-keep class android.media.** { *; }
-keep class android.hardware.display.** { *; }

# Keep Jetpack DataStore Preferences
-keep class androidx.datastore.** { *; }
