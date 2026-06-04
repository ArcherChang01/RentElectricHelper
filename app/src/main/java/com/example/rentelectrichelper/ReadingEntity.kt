package com.example.rentelectrichelper

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "readings")
data class ReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val value: Double,
    val timestamp: Long,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)