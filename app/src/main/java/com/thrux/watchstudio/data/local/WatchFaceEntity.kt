package com.thrux.watchstudio.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_faces")
data class WatchFaceEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val targetProfileId: String,
    val designJson: String,
    val createdAt: Long,
    val updatedAt: Long,
    val isSelected: Boolean = false
)
