package com.example.s_app.sync

interface FirestoreGateway {
    fun isAvailable(): Boolean
    fun isRemoteEmpty(): Boolean
    fun fetchRemoteSnapshotEpoch(): Long
    fun pullTableSnapshots(): SyncPullResult
    fun pushRecords(records: List<SyncRecord>): SyncPushResult
    fun pullRecords(sinceEpochMs: Long): SyncPullResult
}

expect fun createFirestoreGateway(): FirestoreGateway
