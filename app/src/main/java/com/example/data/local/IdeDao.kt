package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface IdeDao {
  @Query("SELECT * FROM ide_files ORDER BY updatedAt DESC")
  fun observeAllFiles(): Flow<List<IdeFileEntity>>

  @Query("SELECT COUNT(*) FROM ide_files")
  suspend fun countFiles(): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFile(file: IdeFileEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertFiles(files: List<IdeFileEntity>)

  @Update
  suspend fun updateFile(file: IdeFileEntity)

  @Query("DELETE FROM ide_files WHERE id = :id")
  suspend fun deleteFileById(id: Long)

  @Query("SELECT * FROM connected_services ORDER BY category ASC, displayName ASC")
  fun observeServices(): Flow<List<ConnectedServiceEntity>>

  @Query("SELECT COUNT(*) FROM connected_services")
  suspend fun countServices(): Int

  @Query("SELECT * FROM connected_services WHERE serviceId = :serviceId LIMIT 1")
  suspend fun getServiceById(serviceId: String): ConnectedServiceEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertService(service: ConnectedServiceEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun seedServices(services: List<ConnectedServiceEntity>)

  @Query("DELETE FROM connected_services WHERE serviceId = :serviceId AND isCustomMcp = 1")
  suspend fun deleteCustomMcpService(serviceId: String)
}
