# TDLib JNI
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Gson & Retrofit DTOs / Models
-keepattributes Signature, *Annotation*, InnerClasses, EnclosingMethod
-keep class com.clientify.data.api.** { *; }
-keep class com.clientify.domain.model.** { *; }
-keep class com.clientify.ui.contacts.ContactsBackupPayload { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Retrofit / OkHttp
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
