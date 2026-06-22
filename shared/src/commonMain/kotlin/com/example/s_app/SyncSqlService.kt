package com.example.s_app

import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase
import com.example.s_app.sync.SchoolDataSynchronizer
import com.example.s_app.sync.SyncDirtyTables
import com.example.s_app.sync.SyncResult
import com.example.s_app.sync.SyncStatus
import com.example.s_app.sync.createFirestoreGateway
import com.example.s_app.sync.toSyncStatus

class SyncSqlService(
    private val database: SqlSchoolDatabase,
    synchronizer: SchoolDataSynchronizer = SchoolDataSynchronizer(database, createFirestoreGateway()),
) {
    private val synchronizer = synchronizer

    fun status(): SyncStatus = synchronizer.status()

    fun setOnline(value: Boolean) {
        synchronizer.setOnline(value)
    }

    fun ensureLocalSeedIfEmpty() {
        synchronizer.ensureLocalSeedIfEmpty()
    }

    fun markDirectoryDataDirty() {
        SyncDirtyTables.markDirectorySnapshotDirty(database)
    }

    fun synchronize(): SyncStatus = synchronizer.synchronize().toSyncStatus()

    fun synchronizeDetailed(incrementalOnly: Boolean = false): SyncResult =
        synchronizer.synchronize(incrementalOnly = incrementalOnly)
}
