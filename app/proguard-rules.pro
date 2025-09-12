# Keep SMS Spam Blocker classes
-keep class com.spamblocker.sms.** { *; }

# Room database
-keep class androidx.room.** { *; }
-keep class androidx.sqlite.** { *; }

# Keep database entities
-keep @androidx.room.Entity class *
-keep @androidx.room.Dao class *

# Keep essential Room components
-keepclassmembers class * {
    @androidx.room.* *;
}

# General Android optimizations
-dontwarn java.lang.invoke.*
-dontwarn **$$serializer
-keepattributes *Annotation*
