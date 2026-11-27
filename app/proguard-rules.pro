# ============================================================
# AutoBooking ProGuard / R8 规则
# 启用于 release 构建 (isMinifyEnabled = true)
# ============================================================

# ---------- 通用规则 ----------
-keepattributes SourceFile,LineNumberTable,*Annotation*,Signature,InnerClasses,EnclosingMethod
-renamesourcefileattribute SourceFile
-dontwarn org.jetbrains.annotations.**
-dontwarn kotlinx.coroutines.**

# ---------- Kotlin ----------
-keepclassmembers class **$WhenMappings { <fields>; }
-keepclassmembers class kotlin.Metadata { public <methods>; }

# ---------- Coroutines ----------
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
-keepclassmembers class kotlin.coroutines.SafeContinuation { <fields>; }

# ---------- Room ----------
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# ---------- Hilt / Dagger ----------
-keep,allowobfuscation @interface dagger.hilt.**
-keep class dagger.hilt.internal.** { *; }
-keep class * extends dagger.hilt.android.lifecycle.HiltViewModel
-keep class * extends dagger.hilt.android.HiltAndroidApp
-keep class app.ledger.AutobookingApplication { *; }
-keep class app.ledger.packages.wiring.** { *; }

# ---------- Jetpack Compose ----------
-dontwarn androidx.compose.**
-keep class androidx.compose.runtime.** { *; }
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# ---------- Navigation ----------
-keep class * implements android.os.Parcelable {
    public static final android.os.Parcelable$Creator *;
}

# ---------- 无障碍服务 (Manifest 引用，不可混淆) ----------
-keep class app.ledger.packages.capture.AutoBookingService { *; }
-keep class app.ledger.MainActivity { *; }

# ---------- 模型类 (Room + 序列化) ----------
-keep class app.ledger.packages.model.** { *; }

# ---------- 枚举 ----------
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# ---------- 去除日志 (Release) ----------
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
# 保留 warning 和 error 级别日志
# public static int w(...);
# public static int e(...);