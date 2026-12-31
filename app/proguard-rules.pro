# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in /Users/.../build/tools/proguard/proguard-android.txt
# You can edit the include path and order by changing the proguardFiles
# directive in build.gradle.kts.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep Room entities and DAOs
-keep class com.bolpay.app.data.local.** { *; }

# Keep TTS and service classes
-keep class com.bolpay.app.service.** { *; }
