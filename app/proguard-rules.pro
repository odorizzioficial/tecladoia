# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.odorizzioficial.tecladoia.** {
    *** Companion;
}
-keepclasseswithmembers class com.odorizzioficial.tecladoia.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**

# AccessibilityService entry point
-keep class com.odorizzioficial.tecladoia.service.** { *; }

# Shizuku (opcional): servico executado em outro processo.
-keep class com.odorizzioficial.tecladoia.shizuku.** { *; }
-keep interface com.odorizzioficial.tecladoia.shizuku.IUserService { *; }
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**
