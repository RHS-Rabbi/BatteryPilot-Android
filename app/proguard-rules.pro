# BatteryPilot ProGuard / R8 Rules
# Keep Room entities and DAOs intact
-keep class com.batterypilot.app.data.database.entity.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**

# Keep Widget providers referenced by AndroidManifest.xml
-keep class com.batterypilot.app.widget.** { *; }
