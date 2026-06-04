package com.example.rentelectrichelper

import android.net.Uri
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

// 從圖片 EXIF 讀取拍攝日期
fun getPhotoDate(context: android.content.Context, uri: Uri): Long {
    return try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            val dateStr = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
            if (dateStr != null) {
                val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.getDefault())
                sdf.parse(dateStr)?.time ?: System.currentTimeMillis()
            } else {
                System.currentTimeMillis()
            }
        } ?: System.currentTimeMillis()
    } catch (e: Exception) {
        System.currentTimeMillis()
    }
}

// 從圖片辨識電表數字
fun recognizeNumberFromImage(
    context: android.content.Context,
    uri: Uri,
    onResult: (String) -> Unit
) {
    try {
        val image = InputImage.fromFilePath(context, uri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                // 找出最像電表數字的部分（純數字或含小數點）
                val numbers = visionText.textBlocks
                    .flatMap { it.lines }
                    .map { it.text.trim().replace(" ", "") }
                    .filter { it.matches(Regex("[0-9]+\\.?[0-9]*")) }
                    .sortedByDescending { it.length }
                onResult(numbers.firstOrNull() ?: "")
            }
            .addOnFailureListener {
                Log.e("OCR", "辨識失敗", it)
                onResult("")
            }
    } catch (e: Exception) {
        onResult("")
    }
}

@Composable
fun ImagePickerButton(
    onConfirm: (value: Double, date: Long) -> Unit
) {
    val context = LocalContext.current
    var showConfirmDialog by remember { mutableStateOf(false) }
    var recognizedValue by remember { mutableStateOf("") }
    var photoDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var isProcessing by remember { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            isProcessing = true
            photoDate = getPhotoDate(context, it)
            recognizeNumberFromImage(context, it) { number ->
                recognizedValue = number
                isProcessing = false
                showConfirmDialog = true
            }
        }
    }

    // 確認 Dialog
    if (showConfirmDialog) {
        ConfirmReadingDialog(
            initialValue = recognizedValue,
            initialDate = photoDate,
            onConfirm = { value, date ->
                onConfirm(value, date)
                showConfirmDialog = false
            },
            onDismiss = { showConfirmDialog = false }
        )
    }

    Column {
        Button(
            onClick = { launcher.launch("image/*") },
            modifier = Modifier.fillMaxWidth(),
            enabled = !isProcessing
        ) {
            if (isProcessing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("辨識中...")
            } else {
                Text("🖼️ 從相簿選取照片", fontSize = 16.sp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmReadingDialog(
    initialValue: String,
    initialDate: Long,
    onConfirm: (Double, Long) -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember {
        java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
    }
    var editValue by remember { mutableStateOf(initialValue) }
    var selectedDate by remember { mutableStateOf(initialDate) }
    var showDatePicker by remember { mutableStateOf(false) }
    var hour by remember(selectedDate) {
        mutableStateOf(
            java.util.Calendar.getInstance()
                .apply { timeInMillis = selectedDate }
                .get(java.util.Calendar.HOUR_OF_DAY)
        )
    }
    var minute by remember(selectedDate) {
        mutableStateOf(
            java.util.Calendar.getInstance()
                .apply { timeInMillis = selectedDate }
                .get(java.util.Calendar.MINUTE)
        )
    }
    val isValueValid = editValue.toDoubleOrNull() != null

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            elevation = CardDefaults.cardElevation(8.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("確認辨識結果",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold)

                Spacer(modifier = Modifier.height(16.dp))

                if (initialValue.isEmpty()) {
                    Text("⚠️ 未能辨識到數字，請手動輸入",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.error)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 電表數值
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { editValue = it },
                    label = { Text("電表度數（kWh）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !isValueValid && editValue.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // 日期（從照片 EXIF 讀取）
                OutlinedTextField(
                    value = dateFormat.format(java.util.Date(selectedDate)),
                    onValueChange = {},
                    label = { Text("照片日期") },
                    readOnly = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Text("📅")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("時間：", fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.width(8.dp))
                    NumberPicker(
                        value = hour,
                        range = 0..23,
                        onValueChange = { h ->
                            hour = h
                            val cal = java.util.Calendar.getInstance().apply {
                                timeInMillis = selectedDate
                                set(java.util.Calendar.HOUR_OF_DAY, h)
                            }
                            selectedDate = cal.timeInMillis
                        }
                    )
                    Text(" : ", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    NumberPicker(
                        value = minute,
                        range = 0..59,
                        onValueChange = { m ->
                            minute = m
                            val cal = java.util.Calendar.getInstance().apply {
                                timeInMillis = selectedDate
                                set(java.util.Calendar.MINUTE, m)
                            }
                            selectedDate = cal.timeInMillis
                        }
                    )
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) { Text("取消") }

                    Button(
                        onClick = {
                            val v = editValue.toDoubleOrNull()
                            if (v != null) onConfirm(v, selectedDate)
                        },
                        enabled = isValueValid,
                        modifier = Modifier.weight(1f)
                    ) { Text("儲存") }
                }
            }
        }
    }

    // 日期選擇器
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { utcMillis ->
                        val localOffset = java.util.TimeZone.getDefault().getOffset(utcMillis)
                        val cal = java.util.Calendar.getInstance().apply {
                            timeInMillis = utcMillis + localOffset
                            val now = java.util.Calendar.getInstance().apply {
                                timeInMillis = selectedDate
                            }
                            set(java.util.Calendar.HOUR_OF_DAY, now.get(java.util.Calendar.HOUR_OF_DAY))
                            set(java.util.Calendar.MINUTE, now.get(java.util.Calendar.MINUTE))
                        }
                        selectedDate = cal.timeInMillis
                    }
                    showDatePicker = false
                }) { Text("確認") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("取消") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}