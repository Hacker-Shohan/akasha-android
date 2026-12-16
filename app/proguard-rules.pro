# Akasha release rules. Room/OkHttp/Compose ship consumer rules; keep our
# data classes (reflection-free code, but cheap insurance for Room entities).
-keep class app.akasha.data.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn com.google.errorprone.annotations.**
