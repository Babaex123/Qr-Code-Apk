package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.VaultStats
import kotlinx.coroutines.flow.Flow

@Dao
interface QrRecordDao {
    @Query("SELECT * FROM qr_records ORDER BY createdAtMillis DESC")
    fun observeAll(): Flow<List<QrRecordEntity>>

    @Query("SELECT * FROM qr_records WHERE origin = 'SCANNED' ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeRecentScans(limit: Int = 6): Flow<List<QrRecordEntity>>

    @Query("SELECT * FROM qr_records WHERE origin = 'GENERATED' ORDER BY createdAtMillis DESC LIMIT :limit")
    fun observeRecentGenerated(limit: Int = 6): Flow<List<QrRecordEntity>>

    @Query("SELECT * FROM qr_records WHERE isFavorite = 1 ORDER BY createdAtMillis DESC")
    fun observeFavorites(): Flow<List<QrRecordEntity>>

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN origin = 'SCANNED' THEN 1 ELSE 0 END), 0) AS totalScans,
            COALESCE(SUM(CASE WHEN origin = 'GENERATED' THEN 1 ELSE 0 END), 0) AS totalGenerated,
            COALESCE(SUM(CASE WHEN isFavorite = 1 THEN 1 ELSE 0 END), 0) AS totalFavorites,
            COALESCE(SUM(CASE WHEN format != 'QR_CODE' THEN 1 ELSE 0 END), 0) AS totalBarcodes
        FROM qr_records
        """
    )
    fun observeStats(): Flow<VaultStats>

    @Query("SELECT * FROM qr_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): QrRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: QrRecordEntity): Long

    @Update
    suspend fun update(record: QrRecordEntity)

    @Query("UPDATE qr_records SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM qr_records WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM qr_records")
    suspend fun clearAll()
}
