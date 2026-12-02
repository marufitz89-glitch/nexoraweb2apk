package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "build_artifacts")
data class BuildArtifactEntity(
  @PrimaryKey val id: String,
  val projectId: String,
  val projectName: String,
  val packageName: String,
  val websiteUrl: String,
  val templateId: String,
  val exportFormatId: String,
  val artifactPath: String,
  val artifactSizeBytes: Long,
  val sha256: String,
  val signingAlias: String,
  val offlineSnapshotIncluded: Boolean,
  val createdAt: Long,
)
