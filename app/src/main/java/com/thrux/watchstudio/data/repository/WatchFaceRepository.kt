package com.thrux.watchstudio.data.repository

import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.data.local.WatchFaceDao
import com.thrux.watchstudio.data.local.WatchFaceEntity
import com.thrux.watchstudio.data.presets.ThemePresets
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class WatchFaceRepository(
    private val dao: WatchFaceDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    val allDesigns: Flow<List<WatchFaceDesign>> = dao.observeAll().map { entities ->
        entities.mapNotNull { decodeSafe(it) }
    }

    val selectedDesign: Flow<WatchFaceDesign?> = dao.observeSelected().map { entity ->
        entity?.let { decodeSafe(it) }
    }

    suspend fun ensureSeeded() {
        if (dao.count() == 0) {
            val presets = ThemePresets.defaultPresets()
            val entities = presets.mapIndexed { index, design ->
                toEntity(design, isSelected = index == 0)
            }
            dao.upsertAll(entities)
        }
    }

    suspend fun getById(id: String): WatchFaceDesign? = dao.getById(id)?.let { decodeSafe(it) }

    suspend fun save(design: WatchFaceDesign, select: Boolean = false) {
        val current = dao.getById(design.id)
        val updated = design.copy(updatedAt = System.currentTimeMillis())
        dao.upsert(toEntity(updated, isSelected = select || (current?.isSelected == true)))
        if (select) {
            dao.clearSelection()
            dao.markSelected(updated.id)
        }
    }

    suspend fun select(id: String) {
        dao.clearSelection()
        dao.markSelected(id)
    }

    suspend fun duplicate(design: WatchFaceDesign): WatchFaceDesign {
        val now = System.currentTimeMillis()
        val copy = design.copy(
            id = UUID.randomUUID().toString(),
            name = "${design.name} Copy",
            createdAt = now,
            updatedAt = now
        )
        dao.upsert(toEntity(copy, isSelected = false))
        return copy
    }

    suspend fun delete(id: String) {
        dao.deleteById(id)
    }

    fun encodePretty(design: WatchFaceDesign): String {
        val prettyJson = Json { prettyPrint = true; encodeDefaults = true }
        return prettyJson.encodeToString(design)
    }

    fun decodeFromJson(raw: String): WatchFaceDesign {
        return json.decodeFromString<WatchFaceDesign>(raw)
    }

    private fun toEntity(design: WatchFaceDesign, isSelected: Boolean): WatchFaceEntity {
        return WatchFaceEntity(
            id = design.id,
            name = design.name,
            category = design.category.name,
            targetProfileId = design.targetProfileId,
            designJson = json.encodeToString(design),
            createdAt = design.createdAt,
            updatedAt = design.updatedAt,
            isSelected = isSelected
        )
    }

    private fun decodeSafe(entity: WatchFaceEntity): WatchFaceDesign? {
        return runCatching { json.decodeFromString<WatchFaceDesign>(entity.designJson) }.getOrNull()
    }
}
