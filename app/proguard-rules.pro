# Keep Room entities and backup DTOs (Room + kotlinx.serialization read their fields reflectively)
-keep class com.glass.timetable.data.entity.** { *; }
-keep class com.glass.timetable.data.BackupModel { *; }
-keep class com.glass.timetable.data.AcademicParser { *; }

# kotlinx.serialization: keep serializable companions and fields
-keepattributes *Annotation*, InnerClasses
-keepclassmembers @kotlinx.serialization.Serializable class ** {
    *** Companion;
    <fields>;
    <init>(...);
}
-keepclasseswithmembers class com.glass.timetable.data.** { *; }

# Glance widget receiver and reminder receiver are referenced from the manifest
-keep class com.glass.timetable.widget.** { *; }
-keep class com.glass.timetable.notify.** { *; }
