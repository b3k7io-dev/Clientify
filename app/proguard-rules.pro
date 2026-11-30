# TDLib JNI
-keep class org.drinkless.tdlib.** { *; }
-keepclassmembers class org.drinkless.tdlib.** { *; }
-dontwarn org.drinkless.tdlib.**

# Reflection / Generics / Coroutines (fixes Class cannot be cast to ParameterizedType in Release R8)
-keepattributes Signature, InnerClasses, EnclosingMethod, RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations, AnnotationDefault
-keep class kotlin.Metadata { *; }
-keep class kotlin.coroutines.Continuation { *; }
-keep,allowobfuscation class * implements java.lang.reflect.ParameterizedType { *; }

# Retrofit & YouTube API service interfaces
-keep interface com.clientify.data.api.YouTubeService { *; }
-keepclassmembers interface * {
    @retrofit2.http.* <methods>;
}
-keep class retrofit2.** { *; }
-dontwarn retrofit2.**
-dontnote org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontnote javax.annotation.**

# Gson & App Models / DTOs
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers class * extends com.google.gson.TypeAdapter { <init>(...); }
-keep class com.clientify.data.api.** { *; }
-keep class com.clientify.domain.model.** { *; }
-keep class com.clientify.ui.contacts.ContactsBackupPayload { *; }
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
