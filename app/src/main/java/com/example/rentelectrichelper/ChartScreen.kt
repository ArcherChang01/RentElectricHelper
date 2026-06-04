package com.example.rentelectrichelper

import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import com.github.mikephil.charting.charts.LineChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.*
import com.github.mikephil.charting.formatter.ValueFormatter
import java.io.File
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.*

@androidx.compose.runtime.Composable
fun ChartView(readings: List<ReadingEntity>) {
    val sorted = readings.sortedBy { it.timestamp }
    AndroidView(
        factory = { ctx ->
            LineChart(ctx).apply {
                val entries = sorted.mapIndexed { index, reading ->
                    Entry(index.toFloat(), reading.value.toFloat())
                }
                val dataSet = LineDataSet(entries, "電表度數 (kWh)").apply {
                    color = Color.parseColor("#6650A4")
                    valueTextColor = Color.BLACK
                    lineWidth = 2f
                    circleRadius = 4f
                    setCircleColor(Color.parseColor("#6650A4"))
                    setDrawValues(true)
                }
                data = LineData(dataSet)

                val dateFormat = SimpleDateFormat("MM/dd", Locale.getDefault())
                xAxis.apply {
                    position = XAxis.XAxisPosition.BOTTOM
                    granularity = 1f
                    valueFormatter = object : ValueFormatter() {
                        override fun getFormattedValue(value: Float): String {
                            val index = value.toInt()
                            return if (index in sorted.indices)
                                dateFormat.format(Date(sorted[index].timestamp))
                            else ""
                        }
                    }
                }
                axisRight.isEnabled = false
                description.isEnabled = false
                legend.isEnabled = true
                animateX(500)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}

fun exportCsv(context: Context, readings: List<ReadingEntity>) {
    val dateFormat = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
    val fileName = "electricity_records.csv"
    val file = File(context.cacheDir, fileName)

    FileWriter(file).use { writer ->
        writer.append("日期時間,電表度數(kWh),備註\n")
        readings.sortedBy { it.timestamp }.forEach { reading ->
            writer.append("${dateFormat.format(Date(reading.timestamp))},${reading.value},${reading.note}\n")
        }
    }

    val uri = FileProvider.getUriForFile(
        context, "${context.packageName}.provider", file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/csv"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "匯出記錄"))
}