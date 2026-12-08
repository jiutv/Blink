package com.blinkbox.tv.crash

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Process
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 全局崩溃捕获：把堆栈写到 files/crash/last_crash.txt，
 * 主进程崩溃时拉起独立 :crash 进程的 [CrashActivity] 展示日志。
 */
object CrashHandler {

    private const val TAG = "CrashHandler"

    fun install(app: Application) {
        val process = processName(app)
        // 崩溃页本身运行在 :crash 进程，不需要再装一层
        if (process.endsWith(":crash")) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            val isSpider = process.endsWith(":spider")
            runCatching { save(app, process, thread, error) }
                .onFailure { Log.e(TAG, "保存崩溃日志失败", it) }
            if (isSpider) {
                // 解析进程崩溃不打扰用户，交给系统默认处理
                previous?.uncaughtException(thread, error)
            } else {
                runCatching { SafeMode.recordCrash(app) }
                    .onFailure { Log.e(TAG, "记录崩溃次数失败", it) }
                runCatching {
                    app.startActivity(
                        Intent(app, CrashActivity::class.java).addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
                        ),
                    )
                }.onFailure { Log.e(TAG, "启动崩溃页失败", it) }
                Process.killProcess(Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    fun read(app: Application): String = runCatching {
        File(crashDir(app), "last_crash.txt").readText()
    }.getOrDefault("没有找到崩溃日志")

    private fun save(app: Application, process: String, thread: Thread, error: Throwable) {
        val version = runCatching {
            app.packageManager.getPackageInfo(app.packageName, 0).versionName
        }.getOrDefault("?")
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(Date())
        val text = buildString {
            appendLine("时间：$time")
            appendLine("进程：$process")
            appendLine("线程：${thread.name}")
            appendLine("版本：$version")
            appendLine()
            appendLine(Log.getStackTraceString(error))
        }
        val dir = crashDir(app).apply { mkdirs() }
        File(dir, "last_crash.txt").writeText(text)
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
    }

    private fun crashDir(app: Application) = File(app.filesDir, "crash")

    private fun processName(app: Application): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return Application.getProcessName()
        }
        return runCatching {
            File("/proc/self/cmdline").readText().trim('\u0000', '\n')
        }.getOrDefault(app.packageName)
    }
}
