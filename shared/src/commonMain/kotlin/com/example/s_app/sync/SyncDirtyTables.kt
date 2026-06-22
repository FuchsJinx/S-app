package com.example.s_app.sync

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase

/** Отметка локальных изменений справочников и расписания для выгрузки снимков таблиц. */
object SyncDirtyTables {
    const val META_DIRECTORY_SNAPSHOT_DIRTY = "directory_snapshot_dirty"

    fun markDirectorySnapshotDirty(database: SqlSchoolDatabase) {
        database.schoolDatabaseQueries.upsertSyncMetadata(META_DIRECTORY_SNAPSHOT_DIRTY, "true")
    }

    fun isDirectorySnapshotDirty(database: SqlSchoolDatabase): Boolean =
        database.schoolDatabaseQueries
            .selectSyncMetadata(META_DIRECTORY_SNAPSHOT_DIRTY)
            .executeAsOneOrNull() == "true"

    fun clearDirectorySnapshotDirty(database: SqlSchoolDatabase) {
        database.schoolDatabaseQueries.upsertSyncMetadata(META_DIRECTORY_SNAPSHOT_DIRTY, "false")
    }
}
