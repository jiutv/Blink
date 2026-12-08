package com.blinkbox.tv

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.blinkbox.tv.crash.SafeMode
import com.blinkbox.tv.data.WebParse
import com.blinkbox.tv.spider.SpiderClient
import com.blinkbox.tv.ui.BlinkBoxRoot
import com.blinkbox.tv.ui.SpiderDialogHost
import com.blinkbox.tv.ui.SpiderDialogLayer
import com.blinkbox.tv.ui.theme.BlinkBoxTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        // :spider 不再常驻启动：SpiderClient 首次绑定（配置/搜索/播放）时会自动拉起，
        // 服务本身改成 START_NOT_STICKY，退出任务即停。
        if (SafeMode.consumeRecovered()) {
            Toast.makeText(this, "检测到连续崩溃，已重置配置并启动安全模式", Toast.LENGTH_LONG).show()
        }
        // 冷启动 8 秒未再崩溃，认为启动成功，清零崩溃计数
        Handler(Looper.getMainLooper()).postDelayed(
            { SafeMode.markStartupOk(applicationContext) },
            8_000L,
        )

        val app = application as BlinkBoxApp
        WebParse.attach(this)
        SpiderClient.dialogListener = SpiderDialogHost
        setContent {
            val settings by app.repository.settings.collectAsState(initial = com.blinkbox.tv.model.AppSettings())
            BlinkBoxTheme(settings = settings) {
                Box {
                    BlinkBoxRoot(
                        repository = app.repository,
                        api = app.api,
                        searchRepository = app.searchRepository,
                        configRepository = app.configRepository,
                        health = app.healthStore,
                        liveRepository = app.liveRepository,
                        playbackResolver = app.playbackResolver,
                        backupRepository = app.backupRepository,
                        spiderRepository = app.spiderRepository,
                    )
                    SpiderDialogLayer()
                }
            }
        }
    }

    override fun onDestroy() {
        WebParse.detach(this)
        if (SpiderClient.dialogListener === SpiderDialogHost) {
            SpiderClient.dialogListener = null
        }
        super.onDestroy()
    }
}
