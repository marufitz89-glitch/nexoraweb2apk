package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [
    ProjectEntity::class,
    BuildArtifactEntity::class,
    ProjectBuildConfigEntity::class,
    RemoteBuildJobEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
abstract class Web2ApkDatabase : RoomDatabase() {
  abstract fun web2ApkDao(): Web2ApkDao

  companion object {
    @Volatile
    private var INSTANCE: Web2ApkDatabase? = null

    val MIGRATION_1_2 =
      object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS project_build_configs (
              projectId TEXT NOT NULL PRIMARY KEY,
              appName TEXT NOT NULL,
              packageName TEXT NOT NULL,
              versionName TEXT NOT NULL,
              versionCode INTEGER NOT NULL,
              splashEnabled INTEGER NOT NULL,
              splashDurationMs INTEGER NOT NULL,
              splashBackgroundHex TEXT NOT NULL,
              themeColorHex TEXT NOT NULL,
              statusBarColorHex TEXT NOT NULL,
              screenOrientation TEXT NOT NULL,
              homepageRelativePath TEXT NOT NULL,
              sourceMode TEXT NOT NULL,
              javaScriptEnabled INTEGER NOT NULL,
              domStorageEnabled INTEGER NOT NULL,
              fullscreenMode INTEGER NOT NULL,
              hideTitleBar INTEGER NOT NULL,
              zoomSupport INTEGER NOT NULL,
              mediaAutoplay INTEGER NOT NULL,
              swipeRefresh INTEGER NOT NULL,
              externalLinksPolicy TEXT NOT NULL,
              internetPermission INTEGER NOT NULL,
              safeBrowsingEnabled INTEGER NOT NULL,
              navigationRestriction TEXT NOT NULL,
              fileAccessRestriction TEXT NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
          db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS remote_build_jobs (
              id TEXT NOT NULL PRIMARY KEY,
              projectId TEXT NOT NULL,
              projectName TEXT NOT NULL,
              packageName TEXT NOT NULL,
              versionName TEXT NOT NULL,
              versionCode INTEGER NOT NULL,
              targetOutputs TEXT NOT NULL,
              buildVariant TEXT NOT NULL,
              status TEXT NOT NULL,
              progressPercent INTEGER NOT NULL,
              logs TEXT NOT NULL,
              apkRemoteAvailable INTEGER NOT NULL,
              aabRemoteAvailable INTEGER NOT NULL,
              apkLocalPath TEXT,
              aabLocalPath TEXT,
              apkSizeBytes INTEGER NOT NULL,
              aabSizeBytes INTEGER NOT NULL,
              apkSha256 TEXT,
              aabSha256 TEXT,
              errorMessage TEXT,
              createdAt INTEGER NOT NULL,
              updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): Web2ApkDatabase =
      INSTANCE ?: synchronized(this) {
        INSTANCE ?: Room.databaseBuilder(
          context.applicationContext,
          Web2ApkDatabase::class.java,
          "web2apk_pro.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { INSTANCE = it }
      }
  }
}
