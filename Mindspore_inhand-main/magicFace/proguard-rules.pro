# Add project specific ProGuard rules here.
# By default, the flags in this file are appended to flags specified
# in the SDK tools.

# ARouter
-keep public class com.alibaba.android.arouter.routes.**{*;}

# ML Kit
-keep class com.google.mlkit.** { *; }
