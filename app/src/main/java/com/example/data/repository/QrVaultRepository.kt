package com.example.data.repository

import com.example.data.local.QrRecordDao
import com.example.data.local.QrRecordEntity
import com.example.data.local.SettingsDataStore
import com.example.data.model.ExportImageFormat
import com.example.data.model.ThemePreference
import com.example.data.model.VaultSettings
import com.example.data.model.VaultStats
import kotlinx.coroutines.flow.Flow

class QrVaultRepository(
    private val dao: QrRecordDao,
    private val settingsDataStore: SettingsDataStore
) {
    val allRecords: Flow<List<QrRecordEntity>> = dao.observeAll()
    val recentScans: Flow<List<QrRecordEntity>> = dao.observeRecentScans(6)
    val recentGenerated: Flow<List<QrRecordEntity>> = dao.observeRecentGenerated(6)
    val favorites: Flow<List<QrRecordEntity>> = dao.observeFavorites()
    val stats: Flow<VaultStats> = dao.observeStats()
    val settings: Flow<VaultSettings> = settingsDataStore.settingsFlow

    suspend fun insertRecord(record: QrRecordEntity): Long = dao.insert(record)

    suspend fun updateRecord(record: QrRecordEntity) = dao.update(record)

    suspend fun getRecordById(id: Long): QrRecordEntity? = dao.getById(id)

    suspend fun toggleFavorite(id: Long, favorite: Boolean) = dao.setFavorite(id, favorite)

    suspend fun deleteRecord(id: Long) = dao.deleteById(id)

    suspend fun clearAllHistory() = dao.clearAll()

    suspend fun setThemePreference(theme: ThemePreference) =
        settingsDataStore.setThemePreference(theme)

    suspend fun setVibrationEnabled(enabled: Boolean) =
        settingsDataStore.setVibrationEnabled(enabled)

    suspend fun setScanSoundEnabled(enabled: Boolean) =
        settingsDataStore.setScanSoundEnabled(enabled)

    suspend fun setAutoSaveHistory(enabled: Boolean) =
        settingsDataStore.setAutoSaveHistory(enabled)

    suspend fun setDefaultExportFormat(format: ExportImageFormat) =
        settingsDataStore.setDefaultExportFormat(format)
}
