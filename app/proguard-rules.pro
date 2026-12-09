# LafdaDrive ProGuard rules.
# Room entities and Hilt entry points must be kept when minification is on.

-keep class io.github.avinashverse6.lafdadrive.data.local.** { *; }
-keep class io.github.avinashverse6.lafdadrive.di.** { *; }
-dontwarn net.sqlcipher.**
