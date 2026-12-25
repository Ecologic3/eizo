# Eizo R8 / ProGuard rules

-keepattributes Signature,InnerClasses,EnclosingMethod,RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault,SourceFile,LineNumberTable,Exceptions

# Vendored MediaServiceCore + SharedModules (heavy Retrofit + Gson + JsonPath reflection)
-keep class com.liskovsoft.** { *; }
-dontwarn com.liskovsoft.**

# J2V8 native JNI bridge (called directly from libj2v8.so)
-keep class com.eclipsesource.v8.** { *; }
-dontwarn com.eclipsesource.v8.**

# Retrofit 2 (must keep Call, Response, generic signatures, and service interfaces intact)
-keep class retrofit2.** { *; }
-keep interface retrofit2.** { *; }
-keepclassmembers interface * {
    @retrofit2.http.* <methods>;
}
-keep,allowobfuscation,allowshrinking interface retrofit2.Call
-keep,allowobfuscation,allowshrinking class retrofit2.Response
-dontwarn retrofit2.**

# OkHttp & Okio
-keep class okhttp3.** { *; }
-keep interface okhttp3.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Gson & JsonPath models
-keep class com.google.gson.** { *; }
-keep class * extends com.google.gson.TypeAdapter
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keep class * extends com.google.gson.reflect.TypeToken
-dontwarn com.jayway.jsonpath.**
-keep class com.jayway.jsonpath.** { *; }

# RxJava2
-keep class io.reactivex.** { *; }
-dontwarn io.reactivex.**

# Kotlinx Serialization
-keepattributes *Annotation*
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class app.eizo.tv.**$$serializer { *; }
-keepclassmembers class app.eizo.tv.** {
    *** Companion;
}
-keepclasseswithmembers class app.eizo.tv.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Room entities
-keep class app.eizo.tv.data.db.** { *; }

# Media3 / ExoPlayer
-dontwarn androidx.media3.**

# Commons IO / Rhino / Otto / dnsjava desktop refs inside SharedModules
-dontwarn java.lang.invoke.**
-dontwarn javax.annotation.**
-dontwarn org.mozilla.javascript.**
-dontwarn org.apache.commons.**
-dontwarn org.slf4j.**
-dontwarn net.minidev.**
-dontwarn com.squareup.otto.**
-dontwarn sun.net.spi.nameservice.**
-dontwarn org.xbill.DNS.spi.**
-keep class org.mozilla.javascript.** { *; }
