package com.sym.bookkeeping.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 经验教训（事后要记住的错法，不属于单笔交易） */
@Entity(tableName = "lesson_logs")
data class LessonLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String = "",
    val content: String = "",
    /** 截图相对路径：优先 assets/，否则 filesDir */
    val imagePath: String = "",
    val lessonDate: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
