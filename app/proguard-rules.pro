# Keep Room, data entities, and network updater models intact under R8
-keepattributes *Annotation*
-keep class com.geist.commandcenter.data.** { *; }
-keep class com.geist.commandcenter.network.** { *; }
