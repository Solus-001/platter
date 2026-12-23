# Keep Room entities, DAOs, and generated implementations
-keep class dev.platter.vinyl.data.** { *; }

# Keep Media3 session service entry point
-keep class dev.platter.vinyl.player.PlatterPlaybackService { *; }

# Keep Compose immutable models
-keep class dev.platter.vinyl.model.** { *; }

# Allow Palette / audiofx reflection gracefully
-dontwarn android.media.audiofx.**
