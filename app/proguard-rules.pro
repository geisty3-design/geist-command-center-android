# Keep Room, data entities, Wear OS sync models, and network updater models intact under R8
-keepattributes *Annotation*
-keep class com.geist.commandcenter.data.** { *; }
-keep class com.geist.commandcenter.network.** { *; }
-keep class com.geist.commandcenter.wear.** { *; }
-dontwarn com.google.android.gms.**
