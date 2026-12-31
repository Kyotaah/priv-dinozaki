# Настройки хранятся через kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class com.kyotaah.dinozaki.data.**$$serializer { *; }
-keepclassmembers class com.kyotaah.dinozaki.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.kyotaah.dinozaki.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep class com.kyotaah.dinozaki.xposed.** { *; }
-dontwarn de.robv.android.xposed.**
