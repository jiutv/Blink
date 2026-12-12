package com.blinkbox.tv.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blinkbox.tv.ui.theme.BlinkTheme

/**
 * 设置页「数据」分组：备份、诊断日志与站点检测入口。
 * 单独成文件是为了控制 [SettingsScreen] 体积（仓库规则：单文件 500 行内）。
 */
@Composable
internal fun SettingsDataSection(
    diagnostics: List<String>,
    onClearDiagnostics: () -> Unit,
    onOpenSiteProbe: () -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri -> uri?.let(onExportBackup) }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> uri?.let(onImportBackup) }

    SectionTitle("数据")
    Spacer(Modifier.height(8.dp))

    SettingCardExpandable(
        icon = Icons.Rounded.Backup,
        iconTint = Color(0xFF4ADE80),
        title = "备份与恢复",
        subtitle = "导出收藏、历史与设置",
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "导出备份") {
                exportLauncher.launch("blinkbox-backup.json")
            }
            GhostButton(text = "导入备份") {
                importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        }
    }

    Spacer(Modifier.height(8.dp))

    SettingNavCard(
        icon = Icons.Rounded.Language,
        iconTint = Color(0xFF38BDF8),
        title = "站点检测",
        subtitle = "看请求参数、请求去向与失败原因",
        status = "进入",
        onClick = onOpenSiteProbe,
    )

    Spacer(Modifier.height(8.dp))

    SettingCardExpandable(
        icon = Icons.Rounded.BugReport,
        iconTint = Color(0xFFF87171),
        title = "诊断日志",
        subtitle = "最近 8 条网络与加载记录",
    ) {
        if (diagnostics.isEmpty()) {
            Text("暂无日志", color = BlinkTheme.colors.muted, fontSize = 11.sp)
        } else {
            diagnostics.takeLast(8).forEach { line ->
                Text(
                    text = line,
                    color = BlinkTheme.colors.muted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(vertical = 1.dp),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "复制日志") {
                val text = diagnostics.joinToString("\n")
                if (text.isBlank()) {
                    Toast.makeText(context, "没有可复制的日志", Toast.LENGTH_SHORT).show()
                    return@GhostButton
                }
                // 优先用系统 ClipboardManager —— Compose LocalClipboardManager 在某些 TV 设备模拟器上
                // 可能不真正写入系统剪贴板，导致"复制了但粘贴不出来"。系统 ClipboardManager 是硬兜底。
                runCatching {
                    val sysClip = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    sysClip?.setPrimaryClip(ClipData.newPlainText("BlinkBox 诊断日志", text))
                }
                clipboard.setText(AnnotatedString(text))
                Toast.makeText(context, "已复制 ${diagnostics.size} 条日志", Toast.LENGTH_SHORT).show()
            }
            GhostButton(text = "清空日志") { onClearDiagnostics() }
        }
    }
}
