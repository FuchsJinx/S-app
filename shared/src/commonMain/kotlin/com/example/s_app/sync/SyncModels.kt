package com.example.s_app.sync

enum class SyncEntityType(val firestoreKey: String) {
    LessonInstance("lesson_instance"),
    ScheduleReplacement("schedule_replacement"),
    TableSnapshot("table_snapshot"),
}

enum class SyncConflictResolution {
    PreferLocal,
    PreferRemote,
    PreferNewest,
}

data class SyncRecord(
    val entityType: SyncEntityType,
    val entityId: Long,
    val payload: Map<String, String?>,
    val updatedAtEpochMs: Long,
    val isPendingLocal: Boolean,
    val forceOverwrite: Boolean = false,
)

data class SyncConflict(
    val entityType: SyncEntityType,
    val entityId: Long,
    val localSummary: String,
    val remoteSummary: String,
    val resolution: SyncConflictResolution,
)

data class SyncPushResult(
    val acceptedIds: List<String>,
    val conflicts: List<SyncConflict>,
    val errors: List<String>,
)

data class SyncPullResult(
    val records: List<SyncRecord>,
    val errors: List<String>,
)

data class SyncResult(
    val success: Boolean,
    val isOnline: Boolean,
    val pushed: Int,
    val pulled: Int,
    val conflicts: List<SyncConflict>,
    val resolvedConflicts: Int,
    val pendingOperations: Int,
    val message: String,
    val errors: List<String> = emptyList(),
    val usedLocalFallback: Boolean = false,
    val remoteApplied: Boolean = false,
)

data class SyncStatus(
    val isOnline: Boolean,
    val pendingOperations: Int,
    val lastMessage: String,
    val lastConflicts: Int = 0,
)

fun SyncResult.toSyncStatus(): SyncStatus = SyncStatus(
    isOnline = isOnline,
    pendingOperations = pendingOperations,
    lastMessage = message,
    lastConflicts = conflicts.size,
)
