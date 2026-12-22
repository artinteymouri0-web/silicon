# Shizuku talks to hidden Android binder interfaces via reflection.
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Kotlin metadata is not needed at runtime.
-dontwarn kotlinx.coroutines.**
