package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface Web2ApkDao {
  @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
  fun observeProjects(): Flow<List<ProjectEntity>>

  @Query("SELECT * FROM projects WHERE id = :id LIMIT 1")
  suspend fun getProjectById(id: String): ProjectEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProject(project: ProjectEntity)

  @Query("UPDATE projects SET name = :newName, packageName = :newPackageName, updatedAt = :updatedAt WHERE id = :id")
  suspend fun renameProject(id: String, newName: String, newPackageName: String, updatedAt: Long)

  @Query("UPDATE projects SET updatedAt = :updatedAt WHERE id = :id")
  suspend fun touchProjectUpdatedAt(id: String, updatedAt: Long)

  @Query("DELETE FROM projects WHERE id = :id")
  suspend fun deleteProjectById(id: String)

  @Query("SELECT * FROM build_artifacts ORDER BY createdAt DESC")
  fun observeBuildArtifacts(): Flow<List<BuildArtifactEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertBuildArtifact(artifact: BuildArtifactEntity)

  @Query("DELETE FROM build_artifacts WHERE id = :id")
  suspend fun deleteBuildArtifactById(id: String)

  @Query("DELETE FROM build_artifacts WHERE projectId = :projectId")
  suspend fun deleteBuildArtifactsByProjectId(projectId: String)

  // --- Phase 4: HTML 2 APK App Configuration & WebView Settings ---

  @Query("SELECT * FROM project_build_configs WHERE projectId = :projectId LIMIT 1")
  fun observeBuildConfig(projectId: String): Flow<ProjectBuildConfigEntity?>

  @Query("SELECT * FROM project_build_configs WHERE projectId = :projectId LIMIT 1")
  suspend fun getBuildConfig(projectId: String): ProjectBuildConfigEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBuildConfig(config: ProjectBuildConfigEntity)

  @Query("DELETE FROM project_build_configs WHERE projectId = :projectId")
  suspend fun deleteBuildConfigByProjectId(projectId: String)

  @Query("UPDATE projects SET websiteUrl = :websiteUrl, offlineSnapshotEnabled = :offlineSnapshotEnabled, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateProjectSourceUrl(
    id: String,
    websiteUrl: String,
    offlineSnapshotEnabled: Boolean,
    updatedAt: Long,
  )

  @Query("UPDATE projects SET customIconPath = :customIconPath, updatedAt = :updatedAt WHERE id = :id")
  suspend fun updateProjectCustomIcon(id: String, customIconPath: String?, updatedAt: Long)

  // --- Phase 4: Remote APK / AAB Build Jobs ---

  @Query("SELECT * FROM remote_build_jobs ORDER BY createdAt DESC")
  fun observeRemoteBuildJobs(): Flow<List<RemoteBuildJobEntity>>

  @Query("SELECT * FROM remote_build_jobs WHERE projectId = :projectId ORDER BY createdAt DESC")
  fun observeRemoteBuildJobsForProject(projectId: String): Flow<List<RemoteBuildJobEntity>>

  @Query("SELECT * FROM remote_build_jobs WHERE id = :jobId LIMIT 1")
  suspend fun getRemoteBuildJobById(jobId: String): RemoteBuildJobEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRemoteBuildJob(job: RemoteBuildJobEntity)

  @Query("DELETE FROM remote_build_jobs WHERE id = :jobId")
  suspend fun deleteRemoteBuildJobById(jobId: String)

  @Query("DELETE FROM remote_build_jobs WHERE projectId = :projectId")
  suspend fun deleteRemoteBuildJobsByProjectId(projectId: String)
}
