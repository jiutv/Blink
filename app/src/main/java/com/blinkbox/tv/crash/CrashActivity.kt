package com.blinkbox.tv.crash

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blinkbox.tv.MainActivity

/**
 * 独立 :crash 进程中的崩溃日志页，主进程被系统回收后仍可正常展示。
 */
class CrashActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val log = CrashHandler.read(application)
        val crashes = SafeMode.crashCount(application)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF1B1512)) {
                    CrashContent(
                        log = log,
                        crashCount = crashes,
                        onCopy = { copy(log) },
                        onRestart = { restart() },
                        onClearConfig = {
                            SafeMode.clearUserData(application)
                            restart()
                        },
                        onExit = { finishAffinity() },
                    )
                }
            }
        }
    }

    @Composable
    private fun CrashContent(
        log: String,
        crashCount: Int,
        onCopy: () -> Unit,
        onRestart: () -> Unit,
        onClearConfig: () -> Unit,
        onExit: () -> Unit,
    ) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text(
                text = "应用崩溃了",
                color = Color(0xFFFFC9A8),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "日志已保存，复制后可直接反馈",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(14.dp))
            SelectionContainer(Modifier.weight(1f)) {
                Text(
                    text = log,
                    color = Color.White.copy(alpha = 0.88f),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                )
            }
            Spacer(Modifier.height(14.dp))
            if (crashCount >= 2) {
                Text(
                    text = "已连续崩溃 $crashCount 次，可能是配置或动态源导致。\n可清除配置与 JAR 缓存后重启。",
                    color = Color(0xFFFFB74D),
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(10.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onCopy) { Text("复制日志") }
                Button(onClick = onRestart) { Text("重启应用") }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = onClearConfig) { Text("清除配置并重启") }
                OutlinedButton(onClick = onExit) { Text("退出") }
            }
        }
    }

    private fun copy(text: String) {
        val manager = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("崩溃日志", text))
        Toast.makeText(this, "已复制", Toast.LENGTH_SHORT).show()
    }

    private fun restart() {
        startActivity(
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK,
            ),
        )
        finish()
    }
}
