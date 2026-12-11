# PlacePrep release rules
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes *Annotation*

# Preserve Data / API DTOs serialized by Gson
-keep class dev.placeprep.mobile.data.** { *; }
-keep class dev.placeprep.mobile.util.PkceSession { *; }
-keepclassmembers class dev.placeprep.mobile.ui.PlacePrepUiState { *; }

# Retrofit & OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-keep interface dev.placeprep.mobile.data.PlacePrepApi { *; }

# Gson
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}
