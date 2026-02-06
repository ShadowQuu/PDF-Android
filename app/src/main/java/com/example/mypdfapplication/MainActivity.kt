package com.example.mypdfapplication

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MergeType
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.mypdfapplication.ui.theme.MyPDFApplicationTheme
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyPDFApplicationTheme {
                PdfProcessorApp()
            }
        }
    }
}

enum class DialogType {
    IMAGE, MERGE, SPLIT, EBOOK, SECURITY
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfProcessorApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var outputDirectoryUri by remember { mutableStateOf<Uri?>(null) }
    var snackBarMessage by remember { mutableStateOf("") }

    // Dialog states
    var activeDialog by remember { mutableStateOf<DialogType?>(null) }

    // Selected files for different operations
    var selectedImageFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedPdfFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedSinglePdfFile by remember { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    // 当outputDirectoryUri变化时重新创建pdfProcessor
    val pdfProcessor by remember(outputDirectoryUri) {
        mutableStateOf(PdfProcessor(context, outputDirectoryUri))
    }

    val pickHtmlFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                pdfProcessor.htmlToPdf(uris.map { it.toString() })
            }
        }
    }

    val pickImageFilesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImageFiles = uris.map { it.toString() }
            activeDialog = DialogType.IMAGE
        }
    }

    val pickPdfFilesForMergeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.size >= 2) {
            selectedPdfFiles = uris.map { it.toString() }
            activeDialog = DialogType.MERGE
        } else {
            scope.launch {
                snackBarMessage = "请至少选择两个PDF文件进行合并"
            }
        }
    }

    val pickPdfForSplitLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedSinglePdfFile = uri.toString()
            activeDialog = DialogType.SPLIT
        }
    }

    val pickPdfsForEbookLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPdfFiles = uris.map { it.toString() }
            activeDialog = DialogType.EBOOK
        }
    }

    val pickPdfForSecurityLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedSinglePdfFile = uri.toString()
            activeDialog = DialogType.SECURITY
        }
    }

    val openDocumentTreeLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, takeFlags)
            outputDirectoryUri = uri
            scope.launch {
                snackBarMessage = "输出目录已设置"
            }
        }
    }

    LaunchedEffect(snackBarMessage) {
        if (snackBarMessage.isNotEmpty()) {
            snackbarHostState.showSnackbar(snackBarMessage)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("PDF大师工具") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { openDocumentTreeLauncher.launch(null) },
                icon = { Icon(Icons.Filled.Folder, contentDescription = "选择输出目录") },
                text = { Text("设置输出目录") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text("功能选择", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }

            item { FunctionCard(Icons.Filled.Description, "HTML转PDF", "将HTML文件转换为高质量PDF") { pickHtmlFilesLauncher.launch(arrayOf("text/html")) } }
            item { FunctionCard(Icons.Filled.Image, "图片转PDF", "将JPG/PNG等图片转换为PDF") { pickImageFilesLauncher.launch(arrayOf("image/*")) } }
            item { FunctionCard(Icons.AutoMirrored.Filled.MergeType, "PDF合并", "将多个PDF文件合并为一个文件") { pickPdfFilesForMergeLauncher.launch(arrayOf("application/pdf")) } }
            item { FunctionCard(Icons.Filled.Crop, "PDF分割", "分割PDF文件的指定页面") { pickPdfForSplitLauncher.launch(arrayOf("application/pdf")) } }
            item { FunctionCard(Icons.Filled.Book, "电子书制作", "将多个PDF制作成带目录的电子书") { pickPdfsForEbookLauncher.launch(arrayOf("application/pdf")) } }
            item { FunctionCard(Icons.Filled.Lock, "PDF安全", "加密/解密PDF文件") { pickPdfForSecurityLauncher.launch(arrayOf("application/pdf")) } }
        }
    }

    val onDismiss = { activeDialog = null }

    when (activeDialog) {
        DialogType.IMAGE -> {
            var fileName by remember { mutableStateOf("") }
            var showSettingsDialog by remember { mutableStateOf(false) }

            if (showSettingsDialog) {
                ImageToPdfSettingsDialog(
                    onDismiss = { showSettingsDialog = false },
                    onConfirm = { settings: ImageToPdfSettings ->
                        showSettingsDialog = false
                        scope.launch {
                            pdfProcessor.imageToPdf(selectedImageFiles, settings, fileName)
                        }
                        onDismiss()
                    }
                )
            } else {
                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("图片转PDF设置") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("您选择了 ${selectedImageFiles.size} 张图片。")
                            OutlinedTextField(
                                value = fileName,
                                onValueChange = { fileName = it },
                                label = { Text("输出文件名 (可选)") },
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showSettingsDialog = true
                        }) { Text("设置页面参数") }
                    },
                    dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
                )
            }
        }

        DialogType.MERGE -> {
            var fileName by remember { mutableStateOf("") }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("PDF合并设置") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("您选择了 ${selectedPdfFiles.size} 个文件。")
                        OutlinedTextField(
                            value = fileName,
                            onValueChange = { fileName = it },
                            label = { Text("输出文件名 (可选)") },
                            singleLine = true
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        scope.launch {
                            pdfProcessor.mergePdf(selectedPdfFiles, fileName)
                        }
                        onDismiss()
                    }) { Text("确认合并") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
            )
        }

        DialogType.SPLIT -> {
            var fileName by remember { mutableStateOf("") }
            var showSplitDialog by remember { mutableStateOf(false) }

            if (showSplitDialog) {
                SplitSettingsDialog(
                    onDismiss = { showSplitDialog = false },
                    onConfirm = { settings: SplitSettings ->
                        showSplitDialog = false
                        scope.launch {
                            if (selectedSinglePdfFile != null) {
                                pdfProcessor.splitPdf(selectedSinglePdfFile!!, settings, fileName)
                            }
                        }
                        onDismiss()
                    }
                )
            } else {
                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("PDF分割设置") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("文件: ${selectedSinglePdfFile?.substringAfterLast('/')}")
                            OutlinedTextField(
                                value = fileName,
                                onValueChange = { fileName = it },
                                label = { Text("输出文件名 (可选)") },
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                showSplitDialog = true
                            }
                        ) { Text("设置分割选项") }
                    },
                    dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
                )
            }
        }

        DialogType.EBOOK -> {
            var fileName by remember { mutableStateOf("") }
            var showTitleDialog by remember { mutableStateOf(false) }
            var chapterTitles by remember { mutableStateOf<List<String>?>(null) }

            if (showTitleDialog) {
                EbookSettingsDialog(
                    onDismiss = { showTitleDialog = false },
                    onConfirm = { titles ->
                        chapterTitles = titles
                        showTitleDialog = false
                        scope.launch {
                            pdfProcessor.createEbook(selectedPdfFiles, customFileName = fileName, titles = titles)
                        }
                        onDismiss()
                    }
                )
            } else {
                AlertDialog(
                    onDismissRequest = onDismiss,
                    title = { Text("电子书制作") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("您选择了 ${selectedPdfFiles.size} 个文件。")
                            OutlinedTextField(
                                value = fileName,
                                onValueChange = { fileName = it },
                                label = { Text("输出文件名 (可选)") },
                                singleLine = true
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showTitleDialog = true
                        }) { Text("设置章节标题") }
                    },
                    dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
                )
            }
        }

        DialogType.SECURITY -> {
            var password by remember { mutableStateOf("") }
            var selectedAction by remember { mutableStateOf(SecurityAction.Encrypt) }

            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("PDF安全设置") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("文件: ${selectedSinglePdfFile?.substringAfterLast('/')}")
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("密码") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            for (action in SecurityAction.entries) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    RadioButton(
                                        selected = (action == selectedAction),
                                        onClick = { selectedAction = action }
                                    )
                                    Text(text = action.name, modifier = Modifier.clickable { selectedAction = action })
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            if (selectedSinglePdfFile != null) {
                                scope.launch {
                                    val settings = SecuritySettings(password, selectedAction)
                                    pdfProcessor.securityPdf(selectedSinglePdfFile!!, settings)
                                }
                            }
                            onDismiss()
                        }
                    ) { Text("确认") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
            )
        }
        null -> {}
    }
}

@Composable
fun FunctionCard(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, description: String, onClick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable { onClick() }, elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(imageVector = icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
                Text(text = description, style = MaterialTheme.typography.bodyMedium, color = Color.Gray)
            }
            IconButton(onClick = onClick) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "选择") }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun PdfProcessorAppPreview() {
    MyPDFApplicationTheme {
        PdfProcessorApp()
    }
}
