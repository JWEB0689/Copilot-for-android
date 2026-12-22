package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ide_files")
data class IdeFileEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val fileName: String,
  val language: String,
  val content: String,
  val repoOrigin: String = "workspace/local",
  val remoteOwner: String = "",
  val remoteRepo: String = "",
  val remotePath: String = "",
  val remoteSha: String = "",
  val remoteBranch: String = "main",
  val isOpenTab: Boolean = true,
  val updatedAt: Long = System.currentTimeMillis(),
) {
  val isGitHubBacked: Boolean
    get() = remoteOwner.isNotBlank() && remoteRepo.isNotBlank() && remotePath.isNotBlank()
}

@Entity(tableName = "connected_services")
data class ConnectedServiceEntity(
  @PrimaryKey val serviceId: String,
  val displayName: String,
  val category: String,
  val endpointUrl: String,
  val authProtocol: String,
  val description: String,
  val isConnected: Boolean = false,
  val accountLabel: String = "",
  val capabilitiesSummary: String = "",
  val isCustomMcp: Boolean = false,
  val lastVerifiedAt: Long = 0L,
)
