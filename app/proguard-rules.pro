# SandeshKosh ProGuard / R8 Rules
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod

# Room entities and DAOs
-keep class com.sandeshkosh.app.data.local.entity.** { *; }
-keep class com.sandeshkosh.app.data.local.dao.** { *; }

# Hilt Workers
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters, ...);
}

# Kotlinx Serialization (rules JSON configs, Nav routes, .skvault backup DTOs)
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.sandeshkosh.app.**$$serializer { *; }
-keepclassmembers class com.sandeshkosh.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.sandeshkosh.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Telephony manifest entry points
-keep class com.sandeshkosh.app.telephony.** { *; }

# Keep Material3 DatePicker overloads from R8 stripping
-keep class androidx.compose.material3.DatePickerKt { *; }

# ML Kit On-Device Translation & Play Services Tasks (prevent R8 stripping JNI/reflection classes)
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.tasks.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.**
