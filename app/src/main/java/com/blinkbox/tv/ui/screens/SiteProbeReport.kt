package com.blinkbox.tv.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.blinkbox.tv.data.ProbeExchange
import com.blinkbox.tv.data.ProbeReport
import com.blinkbox.tv.data.ProbeStatus
import com.blinkbox.tv.data.ProbeStep
import com.blinkbox.tv.ui.theme.BlinkTheme

private val OkGreen = Color(0xFF4ADE80)
private val WarnAmber = Color(0xFFFBBF24)
private val FailRed = Color(0xFFF87171)

/** 一次检测的完整报告：结论、失败定位、请求参数与逐步请求明细。 */
@Composable
internal fun ProbeReportCard(report: ProbeReport) {
    val colors = BlinkTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val tint = when {
        report.failedStep != null -> FailRed
        report.warnStep != null -> WarnAmber
        report.ok -> OkGreen
        else -> colors.muted
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.card)
            .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = report.title,
                    color = colors.text,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (report.subtitle.isNotBlank()) {
                    Text(report.subtitle, color = colors.muted, fontSize = 10.sp)
                }
            }
            Text(
                text = report.verdict,
                color = tint,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(tint.copy(alpha = 0.14f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        report.failedStep?.let { step ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(FailRed.copy(alpha = 0.12f))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = "${report.failureTitle}${step.note.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}",
                    color = FailRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                if (step.hint.isNotBlank()) {
                    Text("建议：${step.hint}", color = colors.text, fontSize = 10.sp)
                }
            }
        }

        if (report.api.isNotBlank()) ParamLine("请求地址", report.api)
        ParamLine("站点类型", "type ${report.siteType}" + if (report.timeoutSeconds > 0) " · 超时 ${report.timeoutSeconds}s" else "")
        report.requestHeaders.entries.take(4).forEach { (name, value) ->
            ParamLine(name, value)
        }

        report.steps.forEachIndexed { index, step ->
            if (index > 0) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.line.copy(alpha = 0.08f)),
                )
            }
            ProbeStepRow(step)
        }

        GhostButton(text = "复制报告") {
            val text = report.copyText
            runCatching {
                val sysClip = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                sysClip?.setPrimaryClip(ClipData.newPlainText("BlinkBox 站点检测", text))
            }
            clipboard.setText(AnnotatedString(text))
            Toast.makeText(context, "报告已复制", Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
private fun ParamLine(name: String, value: String) {
    val colors = BlinkTheme.colors
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = name,
            color = colors.muted,
            fontSize = 10.sp,
            modifier = Modifier.width(64.dp),
        )
        Text(
            text = value,
            color = colors.text,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ProbeStepRow(step: ProbeStep) {
    val colors = BlinkTheme.colors
    val tint = when (step.status) {
        ProbeStatus.OK -> OkGreen
        ProbeStatus.WARN -> WarnAmber
        ProbeStatus.FAIL -> FailRed
        ProbeStatus.SKIP -> colors.muted
    }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = step.title,
                color = colors.text,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = statusText(step.status) + if (step.costMs > 0) " · ${step.costMs}ms" else "",
                color = tint,
                fontSize = 10.sp,
            )
        }
        if (step.note.isNotBlank()) {
            Text(
                text = step.note,
                color = colors.muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 15.dp),
            )
        }
        step.exchanges.forEach { exchange -> ExchangeLines(exchange) }
        if (step.hint.isNotBlank() && step.status == ProbeStatus.WARN) {
            Text(
                text = "建议：${step.hint}",
                color = WarnAmber,
                fontSize = 10.sp,
                modifier = Modifier.padding(start = 15.dp),
            )
        }
    }
}

@Composable
private fun ExchangeLines(exchange: ProbeExchange) {
    val colors = BlinkTheme.colors
    val meta = buildString {
        if (exchange.code > 0) append("HTTP ${exchange.code} · ")
        append("${exchange.costMs}ms")
        if (exchange.bytes > 0) append(" · ${exchange.bytes} B")
    }
    Column(
        Modifier.padding(start = 15.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = "${exchange.method} ${exchange.url}",
            color = colors.text.copy(alpha = 0.86f),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = meta,
            color = if (exchange.ok) colors.muted else FailRed,
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
        )
        if (exchange.errorClass.isNotBlank() && exchange.errorClass != "HTTP") {
            Text(
                text = "${exchange.errorClass}: ${exchange.errorMessage}",
                color = FailRed,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (exchange.bodyPreview.isNotBlank()) {
            Text(
                text = "预览：${exchange.bodyPreview}",
                color = colors.muted,
                fontSize = 9.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun statusText(status: ProbeStatus): String = when (status) {
    ProbeStatus.OK -> "通过"
    ProbeStatus.WARN -> "警告"
    ProbeStatus.FAIL -> "失败"
    ProbeStatus.SKIP -> "跳过"
}
