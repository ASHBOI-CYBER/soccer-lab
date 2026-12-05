# kotlinx.serialization keeps its generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.skillerai.soccerlab.**$$serializer { *; }
-keepclassmembers class com.skillerai.soccerlab.** { *** Companion; }
-keepclasseswithmembers class com.skillerai.soccerlab.** { kotlinx.serialization.KSerializer serializer(...); }
# Ktor / OkHttp warnings
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
# The paywall checks Offering's getPaywall* getters by name (onboarding/Paywall.kt): keep them unrenamed
-keepnames class com.revenuecat.purchases.Offering
-keepclassmembernames class com.revenuecat.purchases.Offering { public *** getPaywall*(); }
