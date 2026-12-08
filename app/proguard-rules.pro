# ─────────────────────────────────────────────────────────────
# BlinkBox R8 规则
# 原则：反射/JNI/序列化边界全部显式 keep，业务代码正常混淆。
# 若怀疑是 R8 引起的问题，可用 ./gradlew assembleRelease -PdisableR8=true 对照。
# ─────────────────────────────────────────────────────────────

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions
-renamesourcefileattribute SourceFile

# ── kotlinx.serialization ─────────────────────────────────────
# 数据模型的序列化器与字段名不能被裁剪/混淆
-keepclassmembers @kotlinx.serialization.Serializable class * {
    *** Companion;
    *** serializer(...);
    <fields>;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.blinkbox.tv.model.**$$serializer { *; }
-dontwarn kotlinx.serialization.**

# ── Gson（catvod 的 bean / 配置反射）──────────────────────────
-keep class com.github.catvod.bean.** { *; }
-dontwarn com.google.gson.**

# ── QuickJS（JNI 绑定，类名/方法名必须保留）────────────────────
-keep class com.whl.quickjs.** { *; }
-dontwarn com.whl.quickjs.**

# ── CatVod 运行时（外部 JAR/JS 通过反射调用这些类）─────────────
-keep class com.github.catvod.** { *; }
-dontwarn com.github.catvod.**

# ── 本项目的 Spider 桥接层（JAR 反射 + 独立进程）───────────────
-keep class com.blinkbox.tv.spider.** { *; }

# ── WebView JS 接口（@JavascriptInterface 方法不能被混淆）──────
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.blinkbox.tv.ui.screens.WebViewLiveScreen$* { *; }

# ── 内置 HTTP 服务 ───────────────────────────────────────────
-keep class fi.iki.elonen.** { *; }
-dontwarn fi.iki.elonen.**

# ── 外部 JAR（预编译 dex）按原始类名调用，必须整包 keep ──────────
# 之前只 keep 了 catvod/okhttp 的 -dontwarn，R8 仍会重命名这些类，
# 导致 JAR 里 Lokhttp3/Request$Builder;、Lcom/google/gson/JsonObject; 找不到。
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keep class com.google.gson.** { *; }
-keep class com.google.common.** { *; }
-keep class com.google.zxing.** { *; }
-keep class androidx.collection.** { *; }
-keep class org.jsoup.** { *; }
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }

# ── 三方库缺失的可选依赖 ─────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn org.jsoup.**
-dontwarn androidx.media3.**
