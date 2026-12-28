package com.thrux.watchstudio.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchFaceDao {
    @Query("SELECT * FROM watch_faces ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<WatchFaceEntity>>

    @Query("SELECT * FROM watch_faces WHERE isSelected = 1 LIMIT 1")
    fun observeSelected(): Flow<WatchFaceEntity?>

    @Query("SELECT * FROM watch_faces WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): WatchFaceEntity?

    @Query("SELECT COUNT(*) FROM watch_faces")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchFaceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WatchFaceEntity>)

    @Query("UPDATE watch_faces SET isSelected = 0")
    suspend fun clearSelection()

    @Query("UPDATE watch_faces SET isSelected = 1 WHERE id = :id")
    suspend fun markSelected(id: String)

    @Query("DELETE FROM watch_faces WHERE id = :id")
    suspend fun deleteById(id: String)
}
