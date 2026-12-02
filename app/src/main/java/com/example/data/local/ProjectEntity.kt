package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
  @PrimaryKey val id: String,
  val name: String,
  val packageName: String,
  val websiteUrl: String,
  val templateId: String,
  val iconPresetId: String,
  val customIconPath: String?,
  val offlineSnapshotEnabled: Boolean,
  val snapshotPath: String?,
  val snapshotSizeBytes: Long,
  val importedAssetsSerialized: String,
  val lastCheckStatusCode: Int?,
  val lastCheckLatencyMs: Long?,
  val createdAt: Long,
  val updatedAt: Long,
)
