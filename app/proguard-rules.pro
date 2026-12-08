# Keep SQLCipher and Room classes
-keep class net.sqlcipher.** { *; }
-keep class net.zetetic.** { *; }
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>();
}
