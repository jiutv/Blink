package com.blinkbox.tv.crash

import android.content.Context
import android.util.Log
import java.io.File

/**
 * 连续启动崩溃保护（安全模式）：
 * - 主进程每次崩溃把计数 +1 并同步落盘
 * - 冷启动时计数达到阈值，判定为坏配置/坏蜘蛛导致的启动死循环，
 *   自动清空配置 DataStore 与 JAR 缓存后再启动
 * - 启动 8 秒未崩溃由 MainActivity 清零计数
 */
object SafeMode {

    private const val TAG = "SafeMode"
    private const val PREFS = "blinkbox_crash_prefs"
    private const val KEY_CRASHES = "consecutive_crashes"

    const val THRESHOLD = 3

    @Volatile
    var recovered: Boolean = false
        private set

    /** 读取并消费「本次启动刚执行过安全模式恢复」的标记。 */
    fun consumeRecovered(): Boolean {
        val value = recovered
        recovered = false
        return value
    }

    fun recordCrash(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = prefs.getInt(KEY_CRASHES, 0) + 1
        // 崩溃后进程马上被杀，必须用 commit 同步写入
        prefs.edit().putInt(KEY_CRASHES, next).commit()
        Log.w(TAG, "记录启动崩溃次数：$next")
    }

    fun crashCount(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_CRASHES, 0)

    fun markStartupOk(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getInt(KEY_CRASHES, 0) != 0) {
            prefs.edit().putInt(KEY_CRASHES, 0).apply()
        }
    }

    /** 在 Application.onCreate 里、任何仓库初始化之前调用。 */
    fun recoverIfNeeded(context: Context): Boolean {
        if (crashCount(context) < THRESHOLD) return false
        clearUserData(context)
        recovered = true
        Log.w(TAG, "连续崩溃达到 $THRESHOLD 次，已清空配置与 JAR 缓存")
        return true
    }

    /** 清空配置与动态源缓存，保留崩溃日志用于排查。 */
    fun clearUserData(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_CRASHES, 0).commit()
        }
        runCatching {
            File(context.filesDir, "datastore/blinkbox_prefs.preferences_pb").delete()
        }
        runCatching {
            File(context.filesDir, "spider").deleteRecursively()
        }
        runCatching {
            context.getSharedPreferences("spider_proxy_cache", Context.MODE_PRIVATE)
                .edit().clear().commit()
        }
    }
}
