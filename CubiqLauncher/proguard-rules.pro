-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn com.github.luben.zstd.**
-dontwarn org.brotli.dec.**
-dontwarn java.lang.management.**
-dontwarn io.ktor.util.debug.**

-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room
-keepclassmembers class * {
    @androidx.room.* <fields>;
    @androidx.room.* <methods>;
}

# SDL
-keep class org.libsdl.app.** { *; }

# Launcher
-keep class org.lwjgl.glfw.CallbackBridge {
    *;
}
-keep class com.oracle.dalvik.VMLauncher {
    *;
}

#
## Hilt
#-keep class dagger.hilt.** { *; }
#-keep class javax.inject.** { *; }
#-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
#-keepclasseswithmembers class * {
#    @dagger.hilt.* <methods>;
#}

# Prevent R8 from over-optimizing constructors (causes StackOverflow with Hilt + proguard-android-optimize.txt)
-keepclassmembers,allowobfuscation class * {
    @dagger.hilt.internal.GeneratedEntryPoint <init>(...);
}
-keep,allowobfuscation @dagger.hilt.android.AndroidEntryPoint class *


-keep class com.movtery.zalithlauncher.bridge.** { *; }
-keep class com.movtery.zalithlauncher.utils.device.VulkanChecker {
    *;
}
-keep class com.movtery.zalithlauncher.utils.device.VulkanCapabilities {
    *;
}
-keep interface com.movtery.zalithlauncher.utils.device.VulkanLogCallback {
    *;
}
-keep class com.movtery.zalithlauncher.game.input.CriticalNativeTest {
    *;
}

# Libraries
-keep class com.github.steveice10.opennbt.** { *; }

# SoraEditor language-textmate
-keep class org.jcodings.** { *; }
# Gson / Data models
-keepattributes Signature
-keepattributes *Annotation*
-keepclassmembers enum * { *; }
-keep class com.google.gson.** { *; }
-keep class com.movtery.zalithlauncher.game.versioninfo.** { *; }
-keep class com.movtery.zalithlauncher.game.version.** { *; }
-keep class com.movtery.layer_controller.layout.** { *; }
-keep class com.movtery.layer_controller.data.** { *; }

# Horizon Rust Edition
-keep class dev.horizon.android.** { *; }
-keepclassmembers class dev.horizon.android.** { *; }
-keep class com.movtery.zalithlauncher.game.horizon.** { *; }
-keepclassmembers class com.movtery.zalithlauncher.game.horizon.** { *; }

# Starling (Sunrise Rust Edition 26.3)
-keep class io.github.juanluci.starling.** { *; }
-keepclassmembers class io.github.juanluci.starling.** { *; }
