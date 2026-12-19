package com.example.simpleto_dolist.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "Task")
data class TaskEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val note: String? = null,
    @ColumnInfo(defaultValue = "0")
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)