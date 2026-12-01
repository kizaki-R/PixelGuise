-dontwarn io.github.libxposed.annotation.**
-adaptresourcefilecontents META-INF/xposed/java_init.list
-keep public class com.kizakiworks.pixelguise.hook.ModuleEntry {
    public <init>();
}
-keep,allowoptimization,allowobfuscation public class * extends io.github.libxposed.api.XposedModule {
    public <init>();
}
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
