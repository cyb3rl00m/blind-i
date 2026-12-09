# Shizuku instantiates the user service by class name in its own process.
-keep class io.github.cyb3rl00m.blindi.core.shizuku.PrivilegedService { <init>(...); }
-keep class io.github.cyb3rl00m.blindi.core.shizuku.IPrivilegedService** { *; }
