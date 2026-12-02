package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "remote_build_jobs")
data class RemoteBuildJobEntity(
  @PrimaryKey val id: String,
  val projectId: String,
  val projectName: String,
  val packageName: String,
  val versionName: String,
  val versionCode: Int,
  val targetOutputs: String, // "apk", "aab", "both"
  val buildVariant: String,  // "debug", "release", "signed_release"
  val status: String,        // "queued", "preparing", "compiling", "signing", "succeeded", "failed"
  val progressPercent: Int,
  val logs: String,
  val apkRemoteAvailable: Boolean = false,
  val aabRemoteAvailable: Boolean = false,
  val apkLocalPath: String? = null,
  val aabLocalPath: String? = null,
  val apkSizeBytes: Long = 0L,
  val aabSizeBytes: Long = 0L,
  val apkSha256: String? = null,
  val aabSha256: String? = null,
  val errorMessage: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)
