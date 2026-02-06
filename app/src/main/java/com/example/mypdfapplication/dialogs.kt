package com.example.mypdfapplication

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Done
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImageToPdfSettingsDialog(
    onDismiss: () -> Unit,
    onConfirm: (ImageToPdfSettings) -> Unit
) {
    var orientation by remember { mutableStateOf(PageOrientation.PORTRAIT) }
    var marginLeft by remember { mutableStateOf("10") }
    var marginRight by remember { mutableStateOf("10") }
    var marginTop by remember { mutableStateOf("10") }
    var marginBottom by remember { mutableStateOf("10") }
    
    val context = LocalContext.current
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("图片转PDF设置") },
        text = {
            Column {
                // 方向选择
                Text("页面方向", style = MaterialTheme.typography.titleMedium)
                Row {
                    RadioButton(
                        selected = orientation == PageOrientation.PORTRAIT,
                        onClick = { orientation = PageOrientation.PORTRAIT }
                    )
                    Text("纵向")
                    
                    RadioButton(
                        selected = orientation == PageOrientation.LANDSCAPE,
                        onClick = { orientation = PageOrientation.LANDSCAPE }
                    )
                    Text("横向")
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // 边距设置
                Text("边距设置 (毫米)", style = MaterialTheme.typography.titleMedium)
                
                OutlinedTextField(
                    value = marginLeft,
                    onValueChange = { marginLeft = it },
                    label = { Text("左边距") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedTextField(
                    value = marginRight,
                    onValueChange = { marginRight = it },
                    label = { Text("右边距") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = marginTop,
                    onValueChange = { marginTop = it },
                    label = { Text("上边距") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                OutlinedTextField(
                    value = marginBottom,
                    onValueChange = { marginBottom = it },
                    label = { Text("下边距") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val ml = marginLeft.toFloatOrNull() ?: 10f
                        val mr = marginRight.toFloatOrNull() ?: 10f
                        val mt = marginTop.toFloatOrNull() ?: 10f
                        val mb = marginBottom.toFloatOrNull() ?: 10f
                        onConfirm(
                            ImageToPdfSettings(
                                orientation = orientation,
                                margins = ImageMargins(ml, mr, mt, mb)
                            )
                        )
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OldSplitSettingsDialog(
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
        },
        confirmButton = {
            TextButton(
                onClick = {
                    try {
                        val start = startPage.toIntOrNull() ?: 1
                        val end = endPage.takeIf { it.isNotBlank() }?.toIntOrNull()
                        onConfirm(SplitSettings(mode = SplitMode.RANGE, startPage = start, endPage = end))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecuritySettingsDialog(
    onDismiss: () -> Unit,
    onConfirm: (SecuritySettings) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var action by remember { mutableStateOf(SecurityAction.Encrypt) }
    
    val context = LocalContext.current
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PDF安全设置") },
        text = {
            Column {
                // 操作选择
                Text("操作类型", style = MaterialTheme.typography.titleMedium)
                SecurityAction.values().forEach { secAction ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = action == secAction,
                            onClick = { action = secAction }
                        )
                        Text(secAction.name)
                    }
                }
                
                Spacer(modifier = Modifier.height(16.dp))
                
                // 密码输入（仅在加密/解密时显示）
                if (action == SecurityAction.Encrypt || action == SecurityAction.Decrypt) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("密码") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(SecuritySettings(password, action))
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EbookSettingsDialog(
    onDismiss: () -> Unit,
    onConfirm: (List<String>?) -> Unit
) {
    var useCustomTitles by remember { mutableStateOf(false) }
    var titlesText by remember { mutableStateOf("") }
    
    val context = LocalContext.current
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("电子书制作设置") },
        text = {
            Column {
                Text("设置章节标题", style = MaterialTheme.typography.titleMedium)
                
                Switch(
                    checked = useCustomTitles,
                    onCheckedChange = { useCustomTitles = it }
                )
                Text("使用自定义章节标题")
                
                if (useCustomTitles) {
                    OutlinedTextField(
                        value = titlesText,
                        onValueChange = { titlesText = it },
                        label = { Text("章节标题 (每行一个)") },
                        modifier = Modifier.fillMaxWidth().height(120.dp),
                        placeholder = { Text("""例如：
第一章
第二章
第三章""") }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val titles = if (useCustomTitles) {
                        titlesText.split("\n").filter { it.trim().isNotBlank() }.map { it.trim() }
                    } else {
                        null
                    }
                    onConfirm(titles)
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