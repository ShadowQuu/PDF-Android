package com.example.mypdfapplication

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class PdfProcessorViewModel : ViewModel() {
    var activeDialog by mutableStateOf<DialogType?>(null)
        private set

    var selectedImageFiles by mutableStateOf<List<String>>(emptyList())
        private set

    var selectedPdfFiles by mutableStateOf<List<String>>(emptyList())
        private set

    var selectedSinglePdfFile by mutableStateOf<String?>(null)
        private set

    var snackBarMessage by mutableStateOf("")
        private set

    fun onImageFilesSelected(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            selectedImageFiles = uris.map { it.toString() }
            activeDialog = DialogType.IMAGE
        }
    }

    fun onPdfFilesForMergeSelected(uris: List<Uri>) {
        if (uris.size >= 2) {
            selectedPdfFiles = uris.map { it.toString() }
            activeDialog = DialogType.MERGE
        } else {
            snackBarMessage = "请至少选择两个PDF文件进行合并"
        }
    }

    fun onPdfForSplitSelected(uri: Uri?) {
        if (uri != null) {
            selectedSinglePdfFile = uri.toString()
            activeDialog = DialogType.SPLIT
        }
    }

    fun onPdfsForEbookSelected(uris: List<Uri>) {
        if (uris.isNotEmpty()) {
            selectedPdfFiles = uris.map { it.toString() }
            activeDialog = DialogType.EBOOK
        }
    }

    fun onPdfForSecuritySelected(uri: Uri?) {
        if (uri != null) {
            selectedSinglePdfFile = uri.toString()
            activeDialog = DialogType.SECURITY
        }
    }

    fun onDismissDialog() {
        activeDialog = null
    }

    fun onSnackBarShown() {
        snackBarMessage = ""
    }

}