
package com.example.mypdfapplication

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.input.KeyboardType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SplitSettingsDialog(
    onDismiss: () -> Unit,
    onConfirm: (SplitSettings) -> Unit
) {
    var selectedMode by remember { mutableStateOf(SplitMode.RANGE) }
    var startPage by remember { mutableStateOf("1") }
    var endPage by remember { mutableStateOf("") }
    var pagesPerFile by remember { mutableStateOf("1") }

    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF分割设置") },
        text = {
            Column {
                // 分割模式选择
                Text("分割模式", style = MaterialTheme.typography.titleMedium)

                SplitMode.values().forEach { mode ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = selectedMode == mode,
                            onClick = { selectedMode = mode }
                        )
                        Text(
                            when (mode) {
                                SplitMode.RANGE -> "按页码范围分割"
                                SplitMode.EVERY_N -> "按指定页数分割"
                                SplitMode.SINGLE_PAGES -> "提取单个页面"
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // 根据选择的模式显示不同的输入字段
                when (selectedMode) {
                    SplitMode.RANGE -> {
                        OutlinedTextField(
                            value = startPage,
                            onValueChange = { startPage = it },
                            label = { Text("起始页码") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = endPage,
                            onValueChange = { endPage = it },
                            label = { Text("结束页码 (留空表示到最后)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SplitMode.EVERY_N -> {
                        OutlinedTextField(
                            value = pagesPerFile,
                            onValueChange = { pagesPerFile = it },
                            label = { Text("每个文件的页数") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    SplitMode.SINGLE_PAGES -> {
                        Text("将PDF的每一页保存为单独的文件")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val settings: SplitSettings = when (selectedMode) {
                            SplitMode.RANGE -> {
                                val start = startPage.toIntOrNull() ?: 1
                                val end = endPage.takeIf { it.isNotBlank() }?.toIntOrNull()
                                SplitSettings(mode = selectedMode, startPage = start, endPage = end)
                            }

                            SplitMode.EVERY_N -> {
                                val pages = pagesPerFile.toIntOrNull() ?: 1
                                SplitSettings(mode = selectedMode, startPage = 1, pagesPerFile = pages)
                            }

                            SplitMode.SINGLE_PAGES -> {
                                SplitSettings(mode = selectedMode, startPage = 1)
                            }
                        }
                        onConfirm(settings)
                    } catch (e: Exception) {
                        Toast.makeText(context, "输入格式错误", Toast.LENGTH_SHORT).show()
                    }
                }
            ) {
                Text("确认")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
