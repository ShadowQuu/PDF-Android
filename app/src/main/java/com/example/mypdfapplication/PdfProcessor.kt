package com.example.mypdfapplication

import android.content.Context
import android.net.Uri
import android.print.PrintAttributes
import android.print.PrintManager
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.io.InputStream

class PdfProcessor(
    private val context: Context,
    private val outputDirectoryUri: Uri?
) {

    private suspend fun showToast(message: String) {
        withContext(Dispatchers.Main) {
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    suspend fun htmlToPdf(htmlUris: List<String>) {
        withContext(Dispatchers.Main) { // WebView must be used on the Main thread
            try {
                for ((index, htmlUri) in htmlUris.withIndex()) {
                    val uri = Uri.parse(htmlUri)
                    val fileName = getFileNameFromUri(uri)
                    val outputFile = "$fileName.pdf"

                    val htmlContent = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
                    } ?: continue

                    val webView = createWebViewForPdfGeneration()
                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            super.onPageFinished(view, url)
                            createPdfFromWebView(view, outputFile)
                        }
                    }
                    webView.loadDataWithBaseURL("file:///", htmlContent, "text/html", "UTF-8", null)
                }
            } catch (e: Exception) {
                showToast("HTML转PDF失败: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private fun createPdfFromWebView(webView: WebView, outputFile: String) {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as PrintManager
        val adapter = webView.createPrintDocumentAdapter(outputFile)
        printManager.print(
            outputFile,
            adapter,
            PrintAttributes.Builder().build()
        )
        (context as? android.app.Activity)?.runOnUiThread {
             Toast.makeText(context, "HTML转PDF任务已发送: $outputFile", Toast.LENGTH_SHORT).show()
        }
    }

    private fun createWebViewForPdfGeneration(): WebView {
        return WebView(context).apply {
            settings.javaScriptEnabled = true
        }
    }

    suspend fun imageToPdf(imageUris: List<String>, settings: ImageToPdfSettings, customFileName: String? = null) {
        withContext(Dispatchers.IO) {
            try {
                if (imageUris.isEmpty()) return@withContext

                PDDocument().use { document ->
                    for (imageUri in imageUris) {
                        context.contentResolver.openInputStream(Uri.parse(imageUri))?.use { inputStream ->
                            val page = PDPage(
                                if (settings.orientation == PageOrientation.LANDSCAPE) 
                                    PDRectangle(PDRectangle.A4.height, PDRectangle.A4.width) 
                                else 
                                    PDRectangle.A4
                            )
                            document.addPage(page)

                            val image = PDImageXObject.createFromByteArray(document, inputStream.readBytes(), getFileNameFromUri(Uri.parse(imageUri)))

                            PDPageContentStream(document, page).use { contentStream ->
                                val (usableWidth, usableHeight) = Triple(page.artBox.width, page.artBox.height, 0f).let { (pageWidth, pageHeight, _) ->
                                    val marginL = mmToPoints(settings.margins.left)
                                    val marginR = mmToPoints(settings.margins.right)
                                    val marginTop = mmToPoints(settings.margins.top)
                                    val marginBottom = mmToPoints(settings.margins.bottom)
                                    Pair(pageWidth - marginL - marginR, pageHeight - marginTop - marginBottom)
                                }

                                val scale = minOf(usableWidth / image.width, usableHeight / image.height)
                                val scaledWidth = image.width * scale
                                val scaledHeight = image.height * scale

                                val x = mmToPoints(settings.margins.left) + (usableWidth - scaledWidth) / 2
                                val y = mmToPoints(settings.margins.bottom) + (usableHeight - scaledHeight) / 2

                                contentStream.drawImage(image, x, y, scaledWidth, scaledHeight)
                            }
                        }
                    }

                    val baseName = if (customFileName.isNullOrBlank()) getFileNameFromUri(Uri.parse(imageUris[0])) else customFileName
                    val outputFile = "$baseName.pdf"
                    
                    getFileOutputStream(outputFile)?.use { outputStream ->
                        document.save(outputStream)
                        showToast("图片转PDF完成: $outputFile")
                    } ?: showToast("无法创建输出文件: $outputFile")
                }
            } catch (e: Exception) {
                showToast("图片转PDF失败: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    suspend fun mergePdf(pdfUris: List<String>, customFileName: String? = null) {
        withContext(Dispatchers.IO) {
            val inputStreams = mutableListOf<InputStream>()
            try {
                if (pdfUris.size < 2) {
                    showToast("至少需要两个PDF文件进行合并")
                    return@withContext
                }

                val outputFile = if (customFileName.isNullOrBlank()) "merged_${System.currentTimeMillis()}.pdf" else "$customFileName.pdf"
                getFileOutputStream(outputFile)?.use { outputStream ->
                    val merger = PDFMergerUtility()
                    merger.destinationStream = outputStream

                    for (pdfUri in pdfUris) {
                        val inputStream = context.contentResolver.openInputStream(Uri.parse(pdfUri))
                        if (inputStream != null) {
                            merger.addSource(inputStream)
                            inputStreams.add(inputStream)
                        }
                    }

                    merger.mergeDocuments(null)
                    showToast("PDF合并完成: $outputFile")
                } ?: showToast("无法创建输出文件: $outputFile")

            } catch (e: Exception) {
                showToast("PDF合并失败: ${e.message}")
                e.printStackTrace()
            } finally {
                inputStreams.forEach {
                    try {
                        it.close()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    suspend fun splitPdf(pdfUri: String, settings: SplitSettings, customFileName: String? = null) {
        withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(pdfUri)
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    PDDocument.load(inputStream).use { document ->
                        val totalPages = document.numberOfPages
                        val baseName = if (customFileName.isNullOrBlank()) getFileNameFromUri(uri) else customFileName

                        when (settings.mode) {
                            SplitMode.RANGE -> {
                                // 按页码范围分割
                                val startPage = settings.startPage.coerceAtLeast(1)
                                val endPage = settings.endPage?.coerceAtMost(totalPages) ?: totalPages

                                if (startPage > totalPages || startPage > endPage) {
                                    showToast("无效的页码范围")
                                    return@withContext
                                }

                                PDDocument().use { newDocument ->
                                    for (pageNum in startPage - 1 until endPage) { // 0-based indexing
                                        newDocument.addPage(document.getPage(pageNum))
                                    }

                                    val outputFile = "${baseName}_pages_${startPage}_to_${endPage}.pdf"
                                    getFileOutputStream(outputFile)?.use { outputStream ->
                                        newDocument.save(outputStream)
                                        showToast("PDF分割完成: $outputFile")
                                    } ?: showToast("无法创建输出文件: $outputFile")
                                }
                            }

                            SplitMode.EVERY_N -> {
                                // 按指定页数分割
                                val pagesPerFile = settings.pagesPerFile.coerceAtLeast(1)
                                var fileCount = 1
                                var currentPage = 0

                                while (currentPage < totalPages) {
                                    val endPage = minOf(currentPage + pagesPerFile, totalPages)

                                    PDDocument().use { newDocument ->
                                        for (pageNum in currentPage until endPage) {
                                            newDocument.addPage(document.getPage(pageNum))
                                        }

                                        val outputFile = "${baseName}_part_$fileCount.pdf"
                                        getFileOutputStream(outputFile)?.use { outputStream ->
                                            newDocument.save(outputStream)
                                        } ?: showToast("无法创建输出文件: $outputFile")
                                    }

                                    currentPage = endPage
                                    fileCount++
                                }

                                showToast("PDF分割完成: 共生成 $fileCount 个文件")
                            }

                            SplitMode.SINGLE_PAGES -> {
                                // 提取单个页面
                                for (pageNum in 0 until totalPages) {
                                    PDDocument().use { newDocument ->
                                        newDocument.addPage(document.getPage(pageNum))

                                        val outputFile = "${baseName}_page_${pageNum + 1}.pdf"
                                        getFileOutputStream(outputFile)?.use { outputStream ->
                                            newDocument.save(outputStream)
                                        } ?: showToast("无法创建输出文件: $outputFile")
                                    }
                                }

                                showToast("PDF分割完成: 共生成 $totalPages 个文件")
                            }
                        }
                    }
                } ?: showToast("无法打开PDF文件")
            } catch (e: Exception) {
                showToast("PDF分割失败: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    suspend fun createEbook(pdfUris: List<String>, customFileName: String = "", titles: List<String>? = null) {
        withContext(Dispatchers.IO) {
            try {
                if (pdfUris.isEmpty()) {
                    showToast("请至少选择一个PDF文件")
                    return@withContext
                }

                val outputFile = if (customFileName.isNotEmpty()) {
                    "$customFileName.pdf"
                } else {
                    "ebook_${System.currentTimeMillis()}.pdf"
                }

                // 创建新的PDF文档
                val ebookDoc = PDDocument()
                var currentPage = 0

                try {
                    // 为每个PDF文件添加页面和章节标题页
                    for ((index, pdfUri) in pdfUris.withIndex()) {
                        context.contentResolver.openInputStream(Uri.parse(pdfUri))?.use { inputStream ->
                            PDDocument.load(inputStream).use { sourceDoc ->
                                val pageCount = sourceDoc.numberOfPages

                                // 获取章节标题
                                val chapterTitle = if (titles != null && index < titles.size) {
                                    titles[index]
                                } else {
                                    getFileNameFromUri(Uri.parse(pdfUri))
                                }

                                // 如果提供了标题，在章节开头添加标题页
                                if (titles != null && index < titles.size) {
                                    val titlePage = PDPage(PDRectangle.A4)
                                    ebookDoc.addPage(titlePage)

                                    // 在标题页上绘制章节标题
                                    PDPageContentStream(ebookDoc, titlePage).use { contentStream ->
                                        contentStream.beginText()
                                        contentStream.setFont(PDType1Font.HELVETICA_BOLD, 24f)
                                        contentStream.newLineAtOffset(100f, 500f)
                                        contentStream.showText("第 ${index + 1} 章")
                                        contentStream.newLineAtOffset(0f, -40f)
                                        contentStream.setFont(PDType1Font.HELVETICA, 18f)
                                        contentStream.showText(chapterTitle)
                                        contentStream.endText()
                                    }
                                }

                                // 添加所有页面到电子书
                                for (pageNum in 0 until pageCount) {
                                    ebookDoc.addPage(sourceDoc.getPage(pageNum))
                                }
                            }
                        }
                    }

                    // 保存电子书
                    getFileOutputStream(outputFile)?.use { outputStream ->
                        ebookDoc.save(outputStream)
                        showToast("电子书制作完成: $outputFile")
                    } ?: showToast("无法创建输出文件: $outputFile")
                } finally {
                    ebookDoc.close()
                }

            } catch (e: Exception) {
                showToast("电子书制作失败: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    suspend fun securityPdf(pdfUri: String, settings: SecuritySettings) {
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(Uri.parse(pdfUri))?.use { inputStream ->
                    when (settings.action) {
                        SecurityAction.Encrypt -> encryptPdf(inputStream, settings.password, Uri.parse(pdfUri))
                        SecurityAction.Decrypt -> decryptPdf(inputStream, settings.password, Uri.parse(pdfUri))
                        SecurityAction.RemovePermissions -> removePermissions(inputStream, Uri.parse(pdfUri))
                    }
                } ?: showToast("无法打开PDF文件")
            } catch (e: Exception) {
                showToast("PDF安全处理失败: ${e.message}")
                e.printStackTrace()
            }
        }
    }

    private suspend fun encryptPdf(inputStream: InputStream, password: String, originalUri: Uri) {
        PDDocument.load(inputStream).use { document ->
            if (password.isNotEmpty()) {
                val accessPermission = AccessPermission()
                val protectionPolicy = StandardProtectionPolicy(password, password, accessPermission)
                document.protect(protectionPolicy)
            }
            
            val baseName = getFileNameFromUri(originalUri)
            val outputFile = "${baseName}_secured.pdf"
            
            getFileOutputStream(outputFile)?.use { outputStream ->
                document.save(outputStream)
                showToast("PDF加密完成: $outputFile")
            } ?: showToast("无法创建输出文件: $outputFile")
        }
    }

    private suspend fun decryptPdf(inputStream: InputStream, password: String, originalUri: Uri) {
        try {
            // 首先尝试使用提供的密码加载文档
            val document = if (password.isNotEmpty()) {
                PDDocument.load(inputStream, password)
            } else {
                // 如果没有提供密码，尝试不使用密码加载
                PDDocument.load(inputStream)
            }
            
            document.use { document ->
            val baseName = getFileNameFromUri(originalUri)
            val outputFile = "${baseName}_decrypted.pdf"
            
            getFileOutputStream(outputFile)?.use { outputStream ->
                document.save(outputStream)
                showToast("PDF解密完成: $outputFile")
            } ?: showToast("无法创建输出文件: $outputFile")
            }
        } catch (e: Exception) {
            when {
                e.message?.contains("InvalidPasswordException") == true || 
                e.message?.contains("密码") == true -> {
                    showToast("密码错误，请检查后重试")
                }
                else -> {
                    showToast("PDF解密失败: ${e.message}")
                }
            }
            throw e // 重新抛出异常以便上层处理
        }
    }

    private suspend fun removePermissions(inputStream: InputStream, originalUri: Uri) {
        PDDocument.load(inputStream).use { document ->
            val baseName = getFileNameFromUri(originalUri)
            val outputFile = "${baseName}_unrestricted.pdf"
            
            getFileOutputStream(outputFile)?.use { outputStream ->
                document.save(outputStream)
                showToast("PDF权限移除完成: $outputFile")
            } ?: showToast("无法创建输出文件: $outputFile")
        }
    }

    private fun mmToPoints(mm: Float): Float = mm * 2.834645669f

    private fun getFileOutputStream(fileName: String): FileOutputStream? {
        return try {
            if (outputDirectoryUri != null) {
                val resolver = context.contentResolver
                val childrenUri = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(
                    outputDirectoryUri,
                    android.provider.DocumentsContract.getTreeDocumentId(outputDirectoryUri)
                )
                
                val newDocumentUri = android.provider.DocumentsContract.createDocument(
                    resolver,
                    childrenUri,
                    "application/pdf",
                    fileName
                )
                
                newDocumentUri?.let { resolver.openOutputStream(it) as? FileOutputStream }
            } else {
                val contentValues = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(android.provider.MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(
                        android.provider.MediaStore.MediaColumns.RELATIVE_PATH,
                        android.os.Environment.DIRECTORY_DOCUMENTS
                    )
                }
                
                context.contentResolver.insert(
                    android.provider.MediaStore.Files.getContentUri("external"),
                    contentValues
                )?.let { context.contentResolver.openOutputStream(it) as? FileOutputStream }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun getFileNameFromUri(uri: Uri): String {
        val fileName = try {
            context.contentResolver.query(uri, arrayOf(android.provider.MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) {
                    it.getString(0)?.substringBeforeLast(".")
                } else null
            }
        } catch (e: Exception) {
            uri.lastPathSegment?.substringBeforeLast(".")
        }
        return fileName ?: "file_${System.currentTimeMillis()}"
    }
}

enum class PageOrientation {
    PORTRAIT, LANDSCAPE
}

data class ImageToPdfSettings(
    val orientation: PageOrientation,
    val margins: ImageMargins // left, right, top, bottom in mm
)

data class ImageMargins(
    val left: Float = 10f,
    val right: Float = 10f,
    val top: Float = 10f,
    val bottom: Float = 10f
)

enum class SplitMode {
    RANGE,      // 按页码范围分割
    EVERY_N,    // 按指定页数分割
    SINGLE_PAGES // 提取单个页面
}

data class SplitSettings(
    val mode: SplitMode = SplitMode.RANGE,
    val startPage: Int = 1,
    val endPage: Int? = null, // null表示到最后一页
    val pagesPerFile: Int = 1 // 按指定页数分割时使用
)

enum class SecurityAction {
    Encrypt, Decrypt, RemovePermissions
}

data class SecuritySettings(
    val password: String,
    val action: SecurityAction
)