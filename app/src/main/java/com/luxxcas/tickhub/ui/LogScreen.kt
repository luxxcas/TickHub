package com.luxxcas.tickhub.ui
/**
 * Debug log viewer: official Miuix glass collapsing top bar, capsule action
 * buttons, auto-wrapping selectable text and clean-up on outside tap.
 */

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.luxxcas.tickhub.util.AppLogger
import com.luxxcas.tickhub.util.L10n
import com.luxxcas.tickhub.util.t
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Back
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.PaddingValues

@Composable
fun LogScreen(onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    var logText by remember { androidx.compose.runtime.mutableStateOf("") }
    LaunchedEffect(Unit) {
        logText = withContext(Dispatchers.IO) { AppLogger.readAll() }
    }
    val scope = rememberCoroutineScope()
    fun reloadLogs() {
        scope.launch { logText = withContext(Dispatchers.IO) { AppLogger.readAll() } }
    }
    val visibleText = remember(logText) { logText.lines().takeLast(500).joinToString("\n") }
    val scrollBehavior = rememberCollapsingTopBar()
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val contentScrolled by androidx.compose.runtime.derivedStateOf { listState.canScrollBackward }

    // Own backdrop: never record into the main shell's shared backdrop during
    // NavDisplay transitions.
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
            val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection),
                state = listState,
                contentPadding = pad,
            ) {
                item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 4.dp, bottom = 24.dp),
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

                    // Four capsule buttons wrapped by FlowRow, keeping screen gutter.
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val capsuleColors = ButtonDefaults.buttonColors(
                            color = MiuixTheme.colorScheme.secondary,
                            contentColor = MiuixTheme.colorScheme.onSecondaryVariant,
                        )
                        val capsuleMargin = PaddingValues(horizontal = 14.dp, vertical = 0.dp)
                        AppButton(
                            onClick = { reloadLogs() },
                            colors = capsuleColors,
                            cornerRadius = 20.dp,
                            minHeight = 40.dp,
                            insideMargin = capsuleMargin,
                        ) { Text(t("刷新")) }
                        AppButton(
                            onClick = {
                                copyToClipboard(context, logText)
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    Toast.makeText(context, L10n.tNow("日志已复制，可粘贴发送"), Toast.LENGTH_SHORT).show()
                                }
                            },
                            colors = capsuleColors,
                            cornerRadius = 20.dp,
                            minHeight = 40.dp,
                            insideMargin = capsuleMargin,
                        ) { Text(t("复制全部")) }
                        AppButton(
                            onClick = { shareLogFile(context) },
                            colors = capsuleColors,
                            cornerRadius = 20.dp,
                            minHeight = 40.dp,
                            insideMargin = capsuleMargin,
                        ) { Text(t("分享日志")) }
                        AppButton(
                            onClick = {
                                AppLogger.clear()
                                reloadLogs()
                                Toast.makeText(context, L10n.tNow("已清空"), Toast.LENGTH_SHORT).show()
                            },
                            colors = capsuleColors,
                            cornerRadius = 20.dp,
                            minHeight = 40.dp,
                            insideMargin = capsuleMargin,
                        ) { Text(t("清空")) }
                    }
                    Spacer(Modifier.height(12.dp))

                    // Auto-wrapping log text with native long-press cursor
                    // selection; SelectionContainer cancels on outside tap.
                    androidx.compose.foundation.text.selection.SelectionContainer {
                        Text(
                            visibleText,
                            style = MiuixTheme.textStyles.footnote1.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
                            color = summaryColor,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
                }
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
