# Настройки хранятся через kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.kyotaah.drizaki.data.**$$serializer { *; }
-keepclassmembers class com.kyotaah.drizaki.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.kyotaah.drizaki.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class com.kyotaah.drizaki.xposed.** { *; }
-dontwarn de.robv.android.xposed.**
