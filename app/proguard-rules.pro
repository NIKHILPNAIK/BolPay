# Keep Room entities and DAOs
-keep class com.bolpay.app.data.local.** { *; }

# Keep Android entry points (services, receivers, widgets, activity)
-keep class com.bolpay.app.service.** { *; }
-keep class com.bolpay.app.widget.** { *; }

# Keep DataStore protobuf runtime and Biometric prompt internals cleanly
-keep class androidx.datastore.** { *; }
-keep class androidx.biometric.** { *; }

# Keep Room-generated implementation classes
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }

# Keep org.json models & prevent stripping of line numbers for clean crash traces
-keepattributes SourceFile,LineNumberTable
-dontwarn java.lang.invoke.**
