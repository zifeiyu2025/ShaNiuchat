package com.shaniuchat.android.feature.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.shaniuchat.android.core.AppGraph
import com.shaniuchat.android.core.i18n.LocalStrings
import com.shaniuchat.android.design.component.DsAlertDialog
import com.shaniuchat.android.design.component.DsSettingsGroup
import com.shaniuchat.android.design.component.DsSettingsRow
import com.shaniuchat.android.design.component.DsToastHost
import com.shaniuchat.android.design.component.DsTopBar
import com.shaniuchat.android.design.component.rememberDsToastState
import com.shaniuchat.android.design.theme.LocalChatColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 数据管理页。
 *
 * 官方 App 的同名页面（设置 → 数据管理）里是「我共享的链接 / 导出所有历史对话 /
 * 删除所有历史对话」。官方导出走服务端生成 7 天有效的下载链接，
 * 本应用没有服务端账号体系，改为**本地生成 deepseek_data-*.zip** 后交给系统分享，
 * 格式与官方 `export_format_version = 3` 一致，可被官方与 chat-demo 读取。
 */
@Composable
fun DataManagementScreen(
    onBack: () -> Unit,
    onDeleteAll: () -> Unit,
) {
    val strings = LocalStrings.current
    val colors = LocalChatColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val toast = rememberDsToastState()
    var confirmDeleteAll by remember { mutableStateOf(false) }

    val importPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        AppGraph.archiveRepository.import(input)
                    } ?: 0
                }
            }
            result.onSuccess { count ->
                if (count > 0) {
                    toast.show(strings.importSucceeded(count))
                } else {
                    toast.show(strings.importFailed)
                }
            }.onFailure {
                toast.show(strings.importFailed)
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgBase),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            DsTopBar(title = strings.dataManagement, onBack = onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                // 官方数据管理页：每行一张独立卡片、行内无图标；删除行为红字且无箭头
                DsSettingsGroup(title = null) {
                    DsSettingsRow(
                        title = strings.exportAllHistory,
                        icon = {},
                        onClick = {
                            scope.launch {
                                val count = withContext(Dispatchers.IO) {
                                    exportArchive(context)
                                }
                                if (count > 0) {
                                    toast.show(strings.exportSucceeded(count))
                                } else {
                                    toast.show(strings.importFailed)
                                }
                            }
                        },
                    )
                }
                Spacer(Modifier.height(14.dp))
                DsSettingsGroup(title = null) {
                    DsSettingsRow(
                        title = strings.importHistory,
                        icon = {},
                        onClick = {
                            importPicker.launch(
                                arrayOf("application/zip", "application/octet-stream", "*/*"),
                            )
                        },
                    )
                }
                Spacer(Modifier.height(14.dp))
                DsSettingsGroup(title = null) {
                    DsSettingsRow(
                        title = strings.deleteAllHistory,
                        icon = {},
                        destructive = true,
                        showArrow = false,
                        onClick = { confirmDeleteAll = true },
                    )
                }

                Spacer(Modifier.height(40.dp))
            }
        }

        DsToastHost(
            state = toast,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 48.dp),
        )
    }

    if (confirmDeleteAll) {
        DsAlertDialog(
            title = strings.deleteAllHistoryConfirm,
            message = strings.deleteAllHistoryDescription,
            confirmText = strings.deleteAllHistory,
            dismissText = strings.cancel,
            destructive = true,
            onConfirm = {
                confirmDeleteAll = false
                onDeleteAll()
            },
            onDismissRequest = { confirmDeleteAll = false },
        )
    }
}

/**
 * 生成本地归档并交给系统分享。
 *
 * @return 导出的会话数
 */
private suspend fun exportArchive(context: android.content.Context): Int {
    val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "deepseek_data-$stamp.zip")
    val count = file.outputStream().use { output ->
        AppGraph.archiveRepository.export(output)
    }
    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        file,
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, context.getString(
        com.shaniuchat.android.R.string.app_name,
    )))
    return count
}
