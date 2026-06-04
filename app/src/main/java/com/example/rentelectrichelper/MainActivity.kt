package com.example.rentelectrichelper

import androidx.compose.ui.tooling.preview.Preview
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.rentelectrichelper.ui.theme.RentElectricHelperTheme
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RentElectricHelperTheme {
                MainScreen()
            }
        }
    }
}

@Composable
fun MainScreen() {
    var selectedTab by remember { mutableStateOf(0) }

    Scaffold(
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Home, contentDescription = "首頁") },
                    label = { Text("首頁") },
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.Add, contentDescription = "新增") },
                    label = { Text("新增記錄") },
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 }
                )
                NavigationBarItem(
                    icon = { Icon(Icons.Filled.List, contentDescription = "歷史") },
                    label = { Text("歷史記錄") },
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 }
                )
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> HomeScreen()
                1 -> AddRecordScreen()
                2 -> HistoryScreen()
            }
        }
    }
}

@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val db = remember { ElecDatabase.getDatabase(context) }
    val readings by db.readingDao().getAllReadings().collectAsState(initial = emptyList())

    // 計算當月與上月
    val calendar = remember { java.util.Calendar.getInstance() }
    val thisYear = calendar.get(java.util.Calendar.YEAR)
    val thisMonth = calendar.get(java.util.Calendar.MONTH)

    val thisMonthReadings = readings.filter {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = it.timestamp }
        cal.get(java.util.Calendar.YEAR) == thisYear &&
                cal.get(java.util.Calendar.MONTH) == thisMonth
    }.sortedBy { it.timestamp }

    val lastMonthReadings = readings.filter {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = it.timestamp }
        val lastMonth = if (thisMonth == 0) 11 else thisMonth - 1
        val lastYear = if (thisMonth == 0) thisYear - 1 else thisYear
        cal.get(java.util.Calendar.YEAR) == lastYear &&
                cal.get(java.util.Calendar.MONTH) == lastMonth
    }.sortedBy { it.timestamp }

    val thisMonthUsage = if (thisMonthReadings.size >= 2)
        thisMonthReadings.last().value - thisMonthReadings.first().value else null

    val lastMonthUsage = if (lastMonthReadings.size >= 2)
        lastMonthReadings.last().value - lastMonthReadings.first().value else null

    val percentChange = if (thisMonthUsage != null && lastMonthUsage != null && lastMonthUsage != 0.0)
        ((thisMonthUsage - lastMonthUsage) / lastMonthUsage * 100) else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text("⚡ 電表記錄", fontSize = 28.sp, fontWeight = FontWeight.Bold)

        Spacer(modifier = Modifier.height(32.dp))

        // 當月用電卡片
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val monthStr = "%d月".format(thisMonth + 1)  // Calendar.MONTH 從0開始所以+1
                Text("$monthStr 用電度數",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)

                Spacer(modifier = Modifier.height(8.dp))
                if (thisMonthUsage != null) {
                    Text("%.1f kWh".format(thisMonthUsage),
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary)
                } else {
                    Text("資料不足",
                        fontSize = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("（需至少兩筆當月記錄）",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // 與上月比較卡片
        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("與上月比較",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(8.dp))
                if (percentChange != null) {
                    val isUp = percentChange >= 0

                    // 上月 / 當月 數字並排
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("上月", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("%.1f kWh".format(lastMonthUsage),
                                fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("本月", fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("%.1f kWh".format(thisMonthUsage),
                                fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    HorizontalDivider()
                    Spacer(modifier = Modifier.height(12.dp))

                    // 變化百分比
                    Text(
                        "%s%.1f%%".format(if (isUp) "▲ +" else "▼ ", percentChange),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isUp) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.primary
                    )
                    Text(
                        if (isUp) "用電增加，注意節能！" else "用電減少，繼續保持！",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        // 最近5個月資料
        val monthlyUsageList: List<Pair<String, Double>> = run {
            val result = mutableListOf<Pair<String, Double>>()
            for (i in 4 downTo 0) {
                val cal = java.util.Calendar.getInstance().apply {
                    set(java.util.Calendar.DAY_OF_MONTH, 1)
                    add(java.util.Calendar.MONTH, -i)
                }
                val y = cal.get(java.util.Calendar.YEAR)
                val m = cal.get(java.util.Calendar.MONTH)
                val label = "%d月".format(m + 1)
                val monthData = readings.filter {
                    val c = java.util.Calendar.getInstance().apply { timeInMillis = it.timestamp }
                    c.get(java.util.Calendar.YEAR) == y && c.get(java.util.Calendar.MONTH) == m
                }.sortedBy { it.timestamp }
                val usage = if (monthData.size >= 2)
                    monthData.last().value - monthData.first().value else 0.0
                result.add(Pair(label, usage))
            }
            result
        }
        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("近5個月用電趨勢",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(16.dp))

                val maxUsage = monthlyUsageList.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    monthlyUsageList.forEach { (label, usage) ->
                        val fraction = if (maxUsage > 0)
                            (usage / maxUsage).toFloat().coerceIn(0f, 1f)
                        else 0f

                        val isCurrentMonth = label == "%d月".format(thisMonth + 1)

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(180.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            // 月份標籤（最底部）
                            Text(
                                label,
                                fontSize = 11.sp,
                                color = if (isCurrentMonth)
                                    MaterialTheme.colorScheme.primary
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isCurrentMonth) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )

                            // 長條
                            val barHeight = if (usage > 0)
                                (120.dp * fraction).coerceAtLeast(4.dp)
                            else 4.dp

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.6f)
                                    .height(barHeight)
                                    .align(Alignment.BottomCenter)
                                    .offset(y = (-20).dp)  // 月份標籤高度
                                    .background(
                                        color = if (isCurrentMonth)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)
                                    )
                            )

                            // 度數標籤（長條頂部上方）
                            if (usage > 0) {
                                Text(
                                    "%.1f".format(usage),
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .offset(y = -(barHeight + 20.dp + 4.dp))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddRecordScreen() {
    val context = LocalContext.current
    val db = remember { ElecDatabase.getDatabase(context) }
    val scope = rememberCoroutineScope()

    var inputValue by remember { mutableStateOf("") }
    var inputNote by remember { mutableStateOf("") }
    var showSuccess by remember { mutableStateOf(false) }
    var selectedDate by remember { mutableStateOf(System.currentTimeMillis()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val dateFormat = remember { java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault()) }
    var showCamera by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text("新增電表記錄", fontSize = 24.sp, fontWeight = FontWeight.Bold)

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedTextField(
            value = inputValue,
            onValueChange = { inputValue = it },
            label = { Text("電表度數（kWh）") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = inputNote,
            onValueChange = { inputNote = it },
            label = { Text("備註（選填）") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = dateFormat.format(java.util.Date(selectedDate)),
            onValueChange = {},
            label = { Text("記錄時間") },
            readOnly = true,
            trailingIcon = {
                IconButton(onClick = { showDatePicker = true }) {
                    Icon(Icons.Filled.DateRange, contentDescription = "選擇日期")
                }
            },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

// 時間選擇器
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val calendar = remember(selectedDate) {
                java.util.Calendar.getInstance().apply { timeInMillis = selectedDate }
            }
            var hour by remember(selectedDate) {
                mutableStateOf(calendar.get(java.util.Calendar.HOUR_OF_DAY))
            }
            var minute by remember(selectedDate) {
                mutableStateOf(calendar.get(java.util.Calendar.MINUTE))
            }

            Text("時間：", fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant)

            Spacer(modifier = Modifier.width(8.dp))

            // 小時滾輪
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

            // 分鐘滾輪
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

        Spacer(modifier = Modifier.height(32.dp))

        ImagePickerButton(
            onConfirm = { value, date ->
                scope.launch {
                    db.readingDao().insert(
                        ReadingEntity(
                            value = value,
                            note = "從相簿匯入",
                            timestamp = date
                        )
                    )
                }
                showSuccess = true
            }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = { showCamera = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("📷 用相機辨識", fontSize = 16.sp)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = {
                val value = inputValue.toDoubleOrNull()
                if (value != null) {
                    scope.launch {
                        db.readingDao().insert(
                            ReadingEntity(value = value, note = inputNote, timestamp = selectedDate)
                        )
                    }
                    inputValue = ""
                    inputNote = ""
                    showSuccess = true
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("儲存記錄", fontSize = 16.sp)
        }

        if (showSuccess) {
            Spacer(modifier = Modifier.height(16.dp))
            Text("✅ 記錄已儲存！", color = MaterialTheme.colorScheme.primary)
        }
        if (showDatePicker) {
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = selectedDate)
            DatePickerDialog(
                onDismissRequest = { showDatePicker = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { utcMillis ->
                            val localOffset = java.util.TimeZone.getDefault().getOffset(utcMillis)
                            val calendar = java.util.Calendar.getInstance().apply {
                                timeInMillis = utcMillis + localOffset
                                val now = java.util.Calendar.getInstance()
                                set(java.util.Calendar.HOUR_OF_DAY, now.get(java.util.Calendar.HOUR_OF_DAY))
                                set(java.util.Calendar.MINUTE, now.get(java.util.Calendar.MINUTE))
                            }
                            selectedDate = calendar.timeInMillis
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
    if (showCamera) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { showCamera = false }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                CameraScreen(onNumberDetected = { number ->
                    inputValue = number
                    showCamera = false
                })
            }
        }
    }
}

@Composable
fun HistoryScreen() {
    val context = LocalContext.current
    val db = remember { ElecDatabase.getDatabase(context) }
    val readings by db.readingDao().getAllReadings().collectAsState(initial = emptyList())
    var showChart by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("歷史記錄", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Row {
                Button(onClick = { showChart = !showChart }) {
                    Text(if (showChart) "列表" else "圖表")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(onClick = { exportCsv(context, readings) }) {
                    Text("匯出")
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (readings.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("還沒有記錄，去新增一筆吧！",
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            if (showChart) {
                ChartView(readings = readings)
            } else {
                // 表格標題列
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("記錄時間", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(2f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("電表讀值", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1.5f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("輸入時間", fontSize = 12.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(2f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                HorizontalDivider()

                val scope = rememberCoroutineScope()

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(readings, key = { it.id }) { reading ->
                        ReadingCard(
                            reading = reading,
                            onDelete = { target ->
                                scope.launch {
                                    db.readingDao().delete(target)
                                }
                            },
                            onEdit = { updated ->
                                scope.launch {
                                    db.readingDao().update(updated)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReadingCard(
    reading: ReadingEntity,
    onDelete: (ReadingEntity) -> Unit,
    onEdit: (ReadingEntity) -> Unit
) {
    var showActionDialog by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }

    val dateFormat = remember {
        java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
    }

    // 長按選擇動作
    if (showActionDialog) {
        AlertDialog(
            onDismissRequest = { showActionDialog = false },
            title = { Text("選擇動作") },
            text = { Text("請選擇要對這筆記錄進行的操作") },
            confirmButton = {
                TextButton(onClick = {
                    showActionDialog = false
                    showEditDialog = true
                }) { Text("修改") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showActionDialog = false
                    onDelete(reading)
                }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            }
        )
    }

    // 修改 Dialog
    if (showEditDialog) {
        EditReadingDialog(
            reading = reading,
            onConfirm = { updated ->
                onEdit(updated)
                showEditDialog = false
            },
            onDismiss = { showEditDialog = false }
        )
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { },
                onLongClick = { showActionDialog = true }
            ),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                dateFormat.format(java.util.Date(reading.timestamp)),
                fontSize = 12.sp,
                modifier = Modifier.weight(2f)
            )
            Column(
                modifier = Modifier.weight(1.5f),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "%08.2f kWh".format(reading.value),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
                if (reading.note.isNotEmpty()) {
                    Text(
                        reading.note,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                dateFormat.format(java.util.Date(reading.createdAt)),
                fontSize = 12.sp,
                modifier = Modifier.weight(2f),
                textAlign = androidx.compose.ui.text.style.TextAlign.End
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditReadingDialog(
    reading: ReadingEntity,
    onConfirm: (ReadingEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember {
        java.text.SimpleDateFormat("yyyy/MM/dd HH:mm", java.util.Locale.getDefault())
    }
    var editValue by remember { mutableStateOf(reading.value.toString()) }
    var editNote by remember { mutableStateOf(reading.note) }
    var selectedDate by remember { mutableStateOf(reading.timestamp) }
    var showDatePicker by remember { mutableStateOf(false) }

    val calendar = remember(selectedDate) {
        java.util.Calendar.getInstance().apply { timeInMillis = selectedDate }
    }
    var hour by remember(selectedDate) {
        mutableStateOf(calendar.get(java.util.Calendar.HOUR_OF_DAY))
    }
    var minute by remember(selectedDate) {
        mutableStateOf(calendar.get(java.util.Calendar.MINUTE))
    }

    val isValueValid = editValue.toDoubleOrNull() != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("修改記錄") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // 電表讀值
                OutlinedTextField(
                    value = editValue,
                    onValueChange = { editValue = it },
                    label = { Text("電表度數（kWh）") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = !isValueValid && editValue.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                )
                // 備註
                OutlinedTextField(
                    value = editNote,
                    onValueChange = { editNote = it },
                    label = { Text("備註（選填）") },
                    modifier = Modifier.fillMaxWidth()
                )
                // 日期
                OutlinedTextField(
                    value = dateFormat.format(java.util.Date(selectedDate)),
                    onValueChange = {},
                    label = { Text("記錄時間") },
                    readOnly = true,
                    trailingIcon = {
                        IconButton(onClick = { showDatePicker = true }) {
                            Text("📅")
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                // 時間滾輪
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
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val v = editValue.toDoubleOrNull()
                    if (v != null) {
                        onConfirm(reading.copy(
                            value = v,
                            note = editNote,
                            timestamp = selectedDate
                        ))
                    }
                },
                enabled = isValueValid
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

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
                            set(java.util.Calendar.HOUR_OF_DAY, hour)
                            set(java.util.Calendar.MINUTE, minute)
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
@Composable
fun NumberPicker(
    value: Int,
    range: IntRange,
    onValueChange: (Int) -> Unit
) {
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = value - range.first
    )
    val itemHeight = 48.dp
    val visibleItems = 3

    LaunchedEffect(value) {
        listState.animateScrollToItem(value - range.first)
    }

    val isScrolling = listState.isScrollInProgress
    LaunchedEffect(isScrolling) {
        if (!isScrolling) {
            val index = listState.firstVisibleItemIndex
            onValueChange(index + range.first)
        }
    }

    Box(
        modifier = Modifier
            .width(64.dp)
            .height(itemHeight * visibleItems),
        contentAlignment = Alignment.Center
    ) {
        // 選中區域背景
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(itemHeight)
                .background(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                )
        )

        LazyColumn(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(vertical = itemHeight)
        ) {
            items(range.toList()) { num ->
                val isSelected = num == value
                Box(
                    modifier = Modifier
                        .height(itemHeight)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "%02d".format(num),
                        fontSize = if (isSelected) 22.sp else 16.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected)
                            MaterialTheme.colorScheme.primary
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}


@Preview(showBackground = true)
@Composable
fun MainScreenPreview() {
    RentElectricHelperTheme {
        MainScreen()
    }
}
