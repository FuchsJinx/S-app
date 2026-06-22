package com.example.s_app.sync

class DemoFirestoreGateway : FirestoreGateway {
    private var hasRemoteData = false
    private val storedRecords = mutableMapOf<String, SyncRecord>()

    override fun isAvailable(): Boolean = true

    override fun isRemoteEmpty(): Boolean = !hasRemoteData

    override fun fetchRemoteSnapshotEpoch(): Long =
        storedRecords.values
            .filter { it.entityType == SyncEntityType.TableSnapshot }
            .maxOfOrNull { it.updatedAtEpochMs } ?: 0L

    override fun pullTableSnapshots(): SyncPullResult {
        val records = storedRecords.values.filter { it.entityType == SyncEntityType.TableSnapshot }
        return SyncPullResult(records = records, errors = emptyList())
    }

    override fun pushRecords(records: List<SyncRecord>): SyncPushResult {
        if (records.isNotEmpty()) hasRemoteData = true
        records.forEach { record ->
            storedRecords[record.acceptanceKey()] = record.copy(isPendingLocal = false)
        }
        return SyncPushResult(
            acceptedIds = records.map { it.acceptanceKey() },
            conflicts = emptyList(),
            errors = emptyList(),
        )
    }

    override fun pullRecords(sinceEpochMs: Long): SyncPullResult {
        val records = storedRecords.values.filter { record ->
            record.entityType != SyncEntityType.TableSnapshot && record.updatedAtEpochMs > sinceEpochMs
        }
        return SyncPullResult(records = records, errors = emptyList())
    }
}
