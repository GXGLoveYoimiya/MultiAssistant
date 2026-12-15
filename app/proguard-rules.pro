# 本模块的类：挂钩入口由 LSPosed 按 assets/xposed_init 里的类名加载，全部保留、不改名
-keep class com.gxgloveyoimiya.multiassistant.** { *; }

# Xposed API 只参与编译（compileOnly），运行时由 LSPosed 提供
-dontwarn de.robv.android.xposed.**
