package com.luxxcas.tickhub.ui
/**
 * Read-only debug log viewer with refresh/copy/share actions and an official Miuix back icon.
 */

import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.luxxcas.tickhub.util.t

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.luxxcas.tickhub.util.AppLogger
import com.luxxcas.tickhub.util.L10n
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun LogScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var logText by remember { mutableStateOf("") }
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { logText = withContext(Dispatchers.IO) { AppLogger.readAll() } }
    val scope = rememberCoroutineScope()
    fun reloadLogs() {
        scope.launch { logText = withContext(Dispatchers.IO) { AppLogger.readAll() } }
    }
    val visibleText = remember(logText) { logText.lines().takeLast(500).joinToString("\n") }
    val scrollBehavior = rememberCollapsingTopBar()
    val contentScrolled by androidx.compose.runtime.derivedStateOf { scroll.value > 0 }

    // Sub-page glass: one backdrop, one opaque sibling layer; the glass top bar
    // samples only that layer, never itself.
    // Own backdrop: never record into the main shell's shared backdrop.
    val logBackdrop = rememberAppGlassBackdrop()
    androidx.compose.runtime.CompositionLocalProvider(LocalGlassBackdrop provides logBackdrop) {
    Scaffold(
        containerColor = pageSurface(),
        topBar = {
            SubPageTopBar(
                title = t("调试日志"),
                scrollBehavior = scrollBehavior,
                isContentScrolled = contentScrolled,
                navigationIcon = {
                    if (onBack != null) {
                        GlassIconButton(onClick = onBack) {
                            Icon(
                                imageVector = MiuixIcons.Symbol.Back.toImageVector(),
                                contentDescription = L10n.tNow("返回"),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                },
            )
        },
    ) { pad ->
        PageCanvas(logBackdrop) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(scroll)
                .padding(pad)
                .padding(horizontal = 12.dp)
                .padding(top = 4.dp),
        ) {
            Text(
                t("记录闹钟注册/触发、网络等待、dispatch 全过程，可导出分析故障"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Text(
                t("日志可能包含用户名和私有仓库名，分享前请检查"),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(12.dp))

            Row {
                AppButton(
                    onClick = { reloadLogs() },
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                    colors = ButtonDefaults.buttonColorsPrimary(),
                ) { Text(t("刷新")) }
                AppButton(
                    onClick = {
                        copyToClipboard(context, logText)
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                            Toast.makeText(context, L10n.tNow("日志已复制，可粘贴发送"), Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                ) { Text(t("复制全部")) }
            }
            Spacer(Modifier.height(8.dp))
            Row {
                AppButton(
                    onClick = { shareLogFile(context) },
                    modifier = Modifier.weight(1f).padding(end = 4.dp),
                ) { Text(t("分享日志文件")) }
                AppButton(
                    onClick = {
                        AppLogger.clear()
                        reloadLogs()
                        Toast.makeText(context, L10n.tNow("已清空"), Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                ) { Text(t("清空")) }
            }
            Spacer(Modifier.height(12.dp))

            Text(
                visibleText,
                style = MiuixTheme.textStyles.footnote1.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            )
        }
        }
    }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("TickHub debug log", text))
}

private fun shareLogFile(context: Context) {
    val file = AppLogger.getFile()
    if (file == null || !file.exists()) {
        Toast.makeText(context, L10n.tNow("暂无日志文件"), Toast.LENGTH_SHORT).show()
        return
    }
    try {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, L10n.tNow("TickHub 调试日志"))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, L10n.tNow("分享日志")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: Exception) {
        Toast.makeText(context, L10n.tNow("分享失败：") + e.message, Toast.LENGTH_SHORT).show()
    }
}
