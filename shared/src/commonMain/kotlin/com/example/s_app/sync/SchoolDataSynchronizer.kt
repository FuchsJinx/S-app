package com.example.s_app.sync

import app.cash.sqldelight.db.SqlDriver
import com.example.s_app.currentEpochMs
import com.example.s_app.database.SchoolDatabase as SqlSchoolDatabase
import com.example.s_app.database.ensureLocalSeedIfEmpty
import com.example.s_app.database.requireSchoolSqlDriver

/**
 * Синхронизация в два слоя:
 * 1. Снимки таблиц — справочники и расписание (rooms, users, timetable_* …).
 *    Журнал (lesson_instances) и замены в снимки НЕ входят.
 * 2. Построчно — lesson_instances и schedule_replacements с sync_status=pending.
 *
 * Порядок: push → pull → mark synced. Pending локальные записи не перезаписываются облаком.
 */
class SchoolDataSynchronizer(
    private val database: SqlSchoolDatabase,
    private val gateway: FirestoreGateway,
    private val sqlDriver: SqlDriver = requireSchoolSqlDriver(),
) {
    private var online = true

    fun setOnline(value: Boolean) {
        online = value
    }

    fun ensureLocalSeedIfEmpty() {
        database.ensureLocalSeedIfEmpty()
    }

    fun pendingCount(): Int {
        if (needsBootstrapPush()) {
            return DatabaseSnapshotExporter.estimateBootstrapOperations(sqlDriver)
        }
        val queries = database.schoolDatabaseQueries
        var count = queries.countPendingLessonInstances().executeAsOne().toInt() +
            queries.countPendingScheduleReplacements().executeAsOne().toInt()
        if (SyncDirtyTables.isDirectorySnapshotDirty(database)) {
            count += DatabaseSnapshotExporter.estimateBootstrapOperations(sqlDriver)
        }
        return count
    }

    fun status(): SyncStatus {
        val pending = pendingCount()
        val bootstrap = needsBootstrapPush()
        val lastConflicts = database.schoolDatabaseQueries
            .selectSyncMetadata(META_LAST_CONFLICTS)
            .executeAsOneOrNull()
            ?.toIntOrNull() ?: 0
        return SyncStatus(
            isOnline = online && gateway.isAvailable(),
            pendingOperations = pending,
            lastMessage = when {
                !online -> "Офлайн: используются локальные данные"
                !gateway.isAvailable() -> "Firebase недоступен: используются локальные данные"
                bootstrap -> "Ожидает первичной выгрузки в облако: $pending снимков"
                pending > 0 -> "Ожидает отправки: $pending изменений"
                else -> "Данные синхронизированы с облаком"
            },
            lastConflicts = lastConflicts,
        )
    }

    fun synchronize(incrementalOnly: Boolean = false): SyncResult {
        if (!online || !gateway.isAvailable()) {
            ensureLocalSeedIfEmpty()
            return localFallbackResult(
                if (!online) "Нет интернета" else "Firebase недоступен",
            )
        }

        val queries = database.schoolDatabaseQueries
        val errors = mutableListOf<String>()
        val conflicts = mutableListOf<SyncConflict>()
        var pulled = 0
        var resolved = 0
        var remoteApplied = false
        var usedLocalFallback = false
        var pushedSnapshotTables = false

        // 1. Сначала отправляем локальные изменения (до загрузки из облака).
        val bootstrapPush = needsBootstrapPush()
        val directorySnapshotPush = !bootstrapPush && SyncDirtyTables.isDirectorySnapshotDirty(database)
        val snapshotRecordsToPush = when {
            bootstrapPush -> loadBootstrapRecords()
            directorySnapshotPush -> loadDirectorySnapshotRecords()
            else -> emptyList()
        }
        val pendingRecordsToPush = if (bootstrapPush) {
            loadAllIncrementalRecordsForBootstrap()
        } else {
            loadPendingRecords()
        }
        val recordsToPush = snapshotRecordsToPush + pendingRecordsToPush

        val pushResult = if (recordsToPush.isNotEmpty()) {
            gateway.pushRecords(recordsToPush)
        } else {
            SyncPushResult(emptyList(), emptyList(), emptyList())
        }
        errors.addAll(pushResult.errors)
        conflicts.addAll(pushResult.conflicts)
        val acceptedPushKeys = pushResult.acceptedIds.toMutableSet()

        if (bootstrapPush && pushResult.errors.isEmpty() && pushResult.acceptedIds.isNotEmpty()) {
            queries.upsertSyncMetadata(META_BOOTSTRAP_COMPLETED, "true")
        }

        if (directorySnapshotPush && pushResult.errors.isEmpty() &&
            snapshotRecordsToPush.any { it.acceptanceKey() in pushResult.acceptedIds }
        ) {
            val now = currentEpochMs()
            SyncDirtyTables.clearDirectorySnapshotDirty(database)
            queries.upsertSyncMetadata(META_SNAPSHOT_EPOCH, now.toString())
            pushedSnapshotTables = true
        }

        // 2. Полные снимки справочников (без lesson_instances — они только инкрементально).
        if (!incrementalOnly && !pushedSnapshotTables && shouldPullSnapshots()) {
            val snapshotPull = gateway.pullTableSnapshots()
            errors.addAll(snapshotPull.errors)
            val snapshotRecords = snapshotPull.records.filter {
                it.payload["rows_data"]?.isNotBlank() == true
            }
            if (snapshotRecords.isNotEmpty() && snapshotPull.errors.isEmpty()) {
                runCatching {
                    pulled += DatabaseSnapshotImporter.applySnapshots(sqlDriver, snapshotRecords)
                    remoteApplied = true
                    queries.upsertSyncMetadata(META_BOOTSTRAP_COMPLETED, "true")
                    queries.upsertSyncMetadata(META_REMOTE_PULL_COMPLETED, "true")
                    queries.upsertSyncMetadata(META_SNAPSHOT_EPOCH, gateway.fetchRemoteSnapshotEpoch().toString())
                }.onFailure { error ->
                    errors += "Не удалось применить данные из облака: ${error.message ?: "ошибка БД"}"
                    usedLocalFallback = true
                    ensureLocalSeedIfEmpty()
                }
            } else if (snapshotPull.errors.isNotEmpty()) {
                usedLocalFallback = true
                ensureLocalSeedIfEmpty()
            }
        } else if (gateway.isRemoteEmpty()) {
            ensureLocalSeedIfEmpty()
        }

        // 3. Инкрементальные изменения из облака.
        val pullResult = gateway.pullRecords(readLastSyncEpoch())
        errors.addAll(pullResult.errors)
        if (pullResult.errors.isNotEmpty()) {
            usedLocalFallback = true
        }
        pullResult.records.forEach { remote ->
            when (remote.entityType) {
                SyncEntityType.LessonInstance -> {
                    val outcome = mergeLessonInstance(remote)
                    pulled += 1
                    remoteApplied = true
                    outcome.conflict?.let { conflicts += it }
                    if (outcome.conflict != null) resolved += 1
                }
                SyncEntityType.ScheduleReplacement -> {
                    mergeScheduleReplacement(remote)
                    pulled += 1
                    remoteApplied = true
                }
                SyncEntityType.TableSnapshot -> Unit
            }
        }

        // 4. Помечаем отправленное только после pull — pending не затирается облаком.
        if (pushResult.errors.isEmpty()) {
            acceptedPushKeys.forEach { markAccepted(it) }
        }

        val now = currentEpochMs()
        queries.upsertSyncMetadata(META_LAST_SYNC, now.toString())
        queries.upsertSyncMetadata(META_LAST_CONFLICTS, conflicts.size.toString())

        val pending = pendingCount()
        val criticalErrors = errors.filterNot { usedLocalFallback }
        val success = criticalErrors.isEmpty()
        val message = buildSyncMessage(
            bootstrap = bootstrapPush,
            pushed = pushResult.acceptedIds.size,
            pulled = pulled,
            conflicts = conflicts.size,
            resolved = resolved,
            errors = if (success) errors else criticalErrors,
            pending = pending,
            usedLocalFallback = usedLocalFallback,
            remoteApplied = remoteApplied,
            directorySnapshotPush = directorySnapshotPush && pushedSnapshotTables,
        )

        return SyncResult(
            success = success,
            isOnline = true,
            pushed = pushResult.acceptedIds.size,
            pulled = pulled,
            conflicts = conflicts,
            resolvedConflicts = resolved,
            pendingOperations = pending,
            message = message,
            errors = if (success) emptyList() else criticalErrors,
            usedLocalFallback = usedLocalFallback,
            remoteApplied = remoteApplied,
        )
    }

    private fun needsBootstrapPush(): Boolean {
        val queries = database.schoolDatabaseQueries
        val completed = queries.selectSyncMetadata(META_BOOTSTRAP_COMPLETED).executeAsOneOrNull() == "true"
        if (completed) return false
        return runCatching { gateway.isRemoteEmpty() }.getOrDefault(false)
    }

    private fun shouldPullSnapshots(): Boolean {
        val queries = database.schoolDatabaseQueries
        if (queries.selectSyncMetadata(META_REMOTE_PULL_COMPLETED).executeAsOneOrNull() != "true") {
            return true
        }
        if (hasBrokenStudentClassLinks()) return true
        val localEpoch = queries.selectSyncMetadata(META_SNAPSHOT_EPOCH).executeAsOneOrNull()?.toLongOrNull() ?: 0L
        val remoteEpoch = runCatching { gateway.fetchRemoteSnapshotEpoch() }.getOrDefault(0L)
        return remoteEpoch > localEpoch
    }

    private fun hasBrokenStudentClassLinks(): Boolean {
        val students = database.schoolDatabaseQueries.countStudents().executeAsOne()
        if (students == 0L) return false
        var unlinked = 0L
        sqlDriver.executeQuery(
            identifier = null,
            sql = """
                SELECT COUNT(*)
                FROM students s
                LEFT JOIN student_enrollments se
                    ON se.student_id = s.student_id AND se.enrolled_to IS NULL
                WHERE se.enrollment_id IS NULL
            """.trimIndent(),
            mapper = { cursor ->
                if (cursor.next().value) {
                    unlinked = cursor.getLong(0) ?: 0L
                }
                app.cash.sqldelight.db.QueryResult.Unit
            },
            parameters = 0,
        )
        return unlinked > 0L
    }

    private fun localFallbackResult(reason: String): SyncResult {
        val pending = pendingCount()
        return SyncResult(
            success = true,
            isOnline = false,
            pushed = 0,
            pulled = 0,
            conflicts = emptyList(),
            resolvedConflicts = 0,
            pendingOperations = pending,
            message = "$reason. Используются локальные данные.",
            usedLocalFallback = true,
            remoteApplied = false,
        )
    }

    private fun loadBootstrapRecords(): List<SyncRecord> {
        val now = currentEpochMs()
        return DatabaseSnapshotExporter.exportAllTables(sqlDriver, now)
            .map { it.copy(forceOverwrite = true) }
    }

    private fun loadDirectorySnapshotRecords(): List<SyncRecord> {
        val now = currentEpochMs()
        return DatabaseSnapshotExporter.exportAllTables(sqlDriver, now)
            .map { it.copy(forceOverwrite = true) }
    }

    private fun loadAllIncrementalRecordsForBootstrap(): List<SyncRecord> {
        val queries = database.schoolDatabaseQueries
        val now = currentEpochMs()
        val lessons = queries.selectAllLessonInstancesForSync().executeAsList().map { row ->
            SyncRecord(
                entityType = SyncEntityType.LessonInstance,
                entityId = row.lesson_instance_id,
                payload = lessonPayloadFromRow(row),
                updatedAtEpochMs = now,
                isPendingLocal = true,
                forceOverwrite = true,
            )
        }
        val replacements = queries.selectAllScheduleReplacementsForSync().executeAsList().map { row ->
            SyncRecord(
                entityType = SyncEntityType.ScheduleReplacement,
                entityId = row.replacement_id,
                payload = replacementPayloadFromRow(row),
                updatedAtEpochMs = now,
                isPendingLocal = true,
                forceOverwrite = true,
            )
        }
        return lessons + replacements
    }

    private fun loadPendingRecords(): List<SyncRecord> {
        val queries = database.schoolDatabaseQueries
        val now = currentEpochMs()
        val lessons = queries.selectPendingLessonInstances().executeAsList().map { row ->
            SyncRecord(
                entityType = SyncEntityType.LessonInstance,
                entityId = row.lesson_instance_id,
                payload = lessonPayloadFromRow(row),
                updatedAtEpochMs = now,
                isPendingLocal = true,
            )
        }
        val replacements = queries.selectPendingScheduleReplacements().executeAsList().map { row ->
            SyncRecord(
                entityType = SyncEntityType.ScheduleReplacement,
                entityId = row.replacement_id,
                payload = replacementPayloadFromRow(row),
                updatedAtEpochMs = now,
                isPendingLocal = true,
            )
        }
        return lessons + replacements
    }

    private fun lessonPayloadFromRow(row: com.example.s_app.database.SelectPendingLessonInstances): Map<String, String?> =
        lessonPayloadFromSyncRow(
            timetableCellId = row.timetable_cell_id,
            lessonDate = row.lesson_date,
            studentId = row.student_id,
            gradeValue = row.grade_value,
            attendanceValue = row.attendance_value,
            gradeComment = row.grade_comment,
            descriptionHomework = row.description_homework,
            dueDateHomework = row.due_date_homework,
        )

    private fun lessonPayloadFromRow(row: com.example.s_app.database.SelectAllLessonInstancesForSync): Map<String, String?> =
        lessonPayloadFromSyncRow(
            timetableCellId = row.timetable_cell_id,
            lessonDate = row.lesson_date,
            studentId = row.student_id,
            gradeValue = row.grade_value,
            attendanceValue = row.attendance_value,
            gradeComment = row.grade_comment,
            descriptionHomework = row.description_homework,
            dueDateHomework = row.due_date_homework,
        )

    private fun lessonPayloadFromSyncRow(
        timetableCellId: Long,
        lessonDate: String,
        studentId: Long,
        gradeValue: Long?,
        attendanceValue: Boolean,
        gradeComment: String?,
        descriptionHomework: String?,
        dueDateHomework: String?,
    ): Map<String, String?> = mapOf(
        "timetable_cell_id" to timetableCellId.toString(),
        "lesson_date" to lessonDate,
        "student_id" to studentId.toString(),
        "grade_value" to gradeValue?.toString(),
        "attendance_value" to if (attendanceValue) "1" else "0",
        "grade_comment" to gradeComment,
        "description_homework" to descriptionHomework,
        "due_date_homework" to dueDateHomework,
    )

    private fun replacementPayloadFromRow(row: com.example.s_app.database.SelectPendingScheduleReplacements): Map<String, String?> =
        replacementPayloadFromSyncRow(
            replacementDate = row.replacement_date,
            timetableCellId = row.timetable_cell_id,
            replacementTeacherId = row.replacement_teacher_id,
            replacementSubjectId = row.replacement_subject_id,
            roomId = row.room_id,
            replacementKind = row.replacement_kind,
        )

    private fun replacementPayloadFromRow(row: com.example.s_app.database.SelectAllScheduleReplacementsForSync): Map<String, String?> =
        replacementPayloadFromSyncRow(
            replacementDate = row.replacement_date,
            timetableCellId = row.timetable_cell_id,
            replacementTeacherId = row.replacement_teacher_id,
            replacementSubjectId = row.replacement_subject_id,
            roomId = row.room_id,
            replacementKind = row.replacement_kind,
        )

    private fun replacementPayloadFromSyncRow(
        replacementDate: String,
        timetableCellId: Long,
        replacementTeacherId: Long?,
        replacementSubjectId: Long?,
        roomId: Long?,
        replacementKind: String,
    ): Map<String, String?> = mapOf(
        "replacement_date" to replacementDate,
        "timetable_cell_id" to timetableCellId.toString(),
        "replacement_teacher_id" to replacementTeacherId?.toString(),
        "replacement_subject_id" to replacementSubjectId?.toString(),
        "room_id" to roomId?.toString(),
        "replacement_kind" to replacementKind,
    )

    private data class MergeOutcome(val conflict: SyncConflict? = null)

    private fun findLocalLessonInstance(remote: SyncRecord): com.example.s_app.database.SelectLessonInstanceSyncRow? {
        val queries = database.schoolDatabaseQueries
        queries.selectLessonInstanceSyncRow(remote.entityId).executeAsOneOrNull()?.let { return it }
        val cell = remote.payload["timetable_cell_id"]?.toLongOrNull() ?: return null
        val date = remote.payload["lesson_date"] ?: return null
        val student = remote.payload["student_id"]?.toLongOrNull() ?: return null
        val localId = queries.selectLessonInstanceByCellDateAndStudent(cell, date, student)
            .executeAsOneOrNull() ?: return null
        return queries.selectLessonInstanceSyncRow(localId).executeAsOneOrNull()
    }

    private fun findLocalReplacementId(remote: SyncRecord): Long? {
        val queries = database.schoolDatabaseQueries
        queries.selectScheduleReplacementSyncRow(remote.entityId).executeAsOneOrNull()?.let {
            return remote.entityId
        }
        val date = remote.payload["replacement_date"] ?: return null
        val cell = remote.payload["timetable_cell_id"]?.toLongOrNull() ?: return null
        val kind = remote.payload["replacement_kind"] ?: return null
        return queries.selectScheduleReplacementByDateCellKind(date, cell, kind).executeAsOneOrNull()
    }

    private fun mergeLessonInstance(remote: SyncRecord): MergeOutcome {
        val local = findLocalLessonInstance(remote)
        if (local == null) {
            insertLessonInstanceFromRemote(remote)
            return MergeOutcome()
        }

        val localPending = local.sync_status == "pending"
        val localPayload = lessonPayload(local)

        if (localPending) {
            if (!payloadsEqual(localPayload, remote.payload)) {
                return MergeOutcome(
                    SyncConflict(
                        entityType = SyncEntityType.LessonInstance,
                        entityId = local.lesson_instance_id,
                        localSummary = summarizeLessonPayload(localPayload),
                        remoteSummary = summarizeLessonPayload(remote.payload),
                        resolution = SyncConflictResolution.PreferLocal,
                    ),
                )
            }
            return MergeOutcome()
        }

        if (!payloadsEqual(localPayload, remote.payload)) {
            applyLessonInstance(remote, local.lesson_instance_id)
        }
        return MergeOutcome()
    }

    private fun mergeScheduleReplacement(remote: SyncRecord) {
        val queries = database.schoolDatabaseQueries
        val localId = findLocalReplacementId(remote)
        if (localId == null) {
            insertScheduleReplacementFromRemote(remote)
            return
        }
        val localPending = queries.selectScheduleReplacementSyncRow(localId)
            .executeAsOneOrNull()
            ?.sync_status == "pending"
        if (localPending) return
        applyScheduleReplacement(remote, localId)
    }

    private fun insertLessonInstanceFromRemote(record: SyncRecord) {
        val payload = record.payload
        val cell = payload["timetable_cell_id"]?.toLongOrNull() ?: return
        val date = payload["lesson_date"] ?: return
        val student = payload["student_id"]?.toLongOrNull() ?: return
        database.schoolDatabaseQueries.insertLessonInstanceFromSync(
            timetable_cell_id = cell,
            lesson_date = date,
            student_id = student,
            grade_value = payload["grade_value"]?.toLongOrNull(),
            attendance_value = payload["attendance_value"] == "1",
            grade_comment = payload["grade_comment"],
            description_homework = payload["description_homework"],
            due_date_homework = payload["due_date_homework"],
        )
    }

    private fun insertScheduleReplacementFromRemote(record: SyncRecord) {
        val payload = record.payload
        database.schoolDatabaseQueries.insertScheduleReplacementFromSync(
            replacement_date = payload["replacement_date"] ?: return,
            timetable_cell_id = payload["timetable_cell_id"]?.toLongOrNull() ?: return,
            replacement_teacher_id = payload["replacement_teacher_id"]?.toLongOrNull(),
            replacement_subject_id = payload["replacement_subject_id"]?.toLongOrNull(),
            room_id = payload["room_id"]?.toLongOrNull(),
            replacement_kind = payload["replacement_kind"] ?: return,
        )
    }

    private fun applyLessonInstance(record: SyncRecord, lessonInstanceId: Long) {
        val payload = record.payload
        database.schoolDatabaseQueries.applyLessonInstanceRemote(
            grade_value = payload["grade_value"]?.toLongOrNull(),
            attendance_value = payload["attendance_value"] == "1",
            grade_comment = payload["grade_comment"],
            description_homework = payload["description_homework"],
            due_date_homework = payload["due_date_homework"],
            lesson_instance_id = lessonInstanceId,
        )
    }

    private fun applyScheduleReplacement(record: SyncRecord, replacementId: Long) {
        val payload = record.payload
        database.schoolDatabaseQueries.applyScheduleReplacementRemote(
            replacement_date = payload["replacement_date"] ?: return,
            timetable_cell_id = payload["timetable_cell_id"]?.toLongOrNull() ?: return,
            replacement_teacher_id = payload["replacement_teacher_id"]?.toLongOrNull(),
            replacement_subject_id = payload["replacement_subject_id"]?.toLongOrNull(),
            room_id = payload["room_id"]?.toLongOrNull(),
            replacement_kind = payload["replacement_kind"] ?: return,
            replacement_id = replacementId,
        )
    }

    private fun markAccepted(acceptanceKey: String) {
        val slash = acceptanceKey.indexOf('/')
        if (slash < 0) return
        val collection = acceptanceKey.substring(0, slash)
        val docId = acceptanceKey.substring(slash + 1)
        when (FirestoreSyncSupport.tableNameForCollection(collection)) {
            "lesson_instances" -> {
                docId.toLongOrNull()?.let {
                    database.schoolDatabaseQueries.markLessonInstanceSynced(it)
                } ?: FirestoreSyncSupport.parseLessonInstanceDocumentId(docId)?.let { (cell, date, student) ->
                    database.schoolDatabaseQueries.markLessonInstanceSyncedByNaturalKey(cell, date, student)
                }
            }
            "schedule_replacements" -> {
                docId.toLongOrNull()?.let {
                    database.schoolDatabaseQueries.markScheduleReplacementSynced(it)
                } ?: FirestoreSyncSupport.parseScheduleReplacementDocumentId(docId)?.let { (date, cell, kind) ->
                    database.schoolDatabaseQueries.markScheduleReplacementSyncedByNaturalKey(date, cell, kind)
                }
            }
            else -> Unit
        }
    }

    private fun readLastSyncEpoch(): Long =
        database.schoolDatabaseQueries.selectSyncMetadata(META_LAST_SYNC)
            .executeAsOneOrNull()
            ?.toLongOrNull() ?: 0L

    private fun lessonPayload(row: com.example.s_app.database.SelectLessonInstanceSyncRow): Map<String, String?> =
        mapOf(
            "timetable_cell_id" to row.timetable_cell_id.toString(),
            "lesson_date" to row.lesson_date,
            "student_id" to row.student_id.toString(),
            "grade_value" to row.grade_value?.toString(),
            "attendance_value" to if (row.attendance_value) "1" else "0",
            "grade_comment" to row.grade_comment,
            "description_homework" to row.description_homework,
            "due_date_homework" to row.due_date_homework,
        )

    private fun payloadsEqual(left: Map<String, String?>, right: Map<String, String?>): Boolean =
        SYNC_PAYLOAD_KEYS.all { left[it] == right[it] }

    private fun summarizeLessonPayload(payload: Map<String, String?>): String {
        val grade = payload["grade_value"] ?: "—"
        val attendance = if (payload["attendance_value"] == "1") "присутствовал" else "отсутствовал"
        val homework = payload["description_homework"]?.takeIf { it.isNotBlank() } ?: "без ДЗ"
        return "оценка $grade, $attendance, $homework"
    }

    private fun buildSyncMessage(
        bootstrap: Boolean,
        pushed: Int,
        pulled: Int,
        conflicts: Int,
        resolved: Int,
        errors: List<String>,
        pending: Int,
        usedLocalFallback: Boolean,
        remoteApplied: Boolean,
        directorySnapshotPush: Boolean = false,
    ): String = buildString {
        if (errors.isNotEmpty()) {
            append(errors.first())
            if (errors.size > 1) append(" (+").append(errors.size - 1).append(" ошибок)")
            return@buildString
        }
        if (remoteApplied && pulled > 0) {
            append("Загружено из облака: ").append(pulled).append(" записей")
        } else if (usedLocalFallback) {
            append("Облако недоступно, используются локальные данные")
        } else if (bootstrap && pushed > 0) {
            append("Первичная выгрузка в облако: ").append(pushed).append(" снимков")
        } else if (directorySnapshotPush && pushed > 0) {
            append("Справочники и расписание отправлены в облако (").append(pushed).append(")")
        } else {
            append("Синхронизация завершена")
        }
        if (pushed > 0 && !bootstrap && !directorySnapshotPush) {
            append(if (length > 0 && !endsWith(" ")) ", отправлено " else ": отправлено ")
            append(pushed)
        }
        if (conflicts > 0) {
            append(". Конфликтов: ").append(conflicts)
            if (resolved > 0) append(" (разрешено: ").append(resolved).append(")")
        }
        if (pending > 0) append(". В очереди: ").append(pending)
    }

    companion object {
        private const val META_LAST_SYNC = "last_sync_epoch_ms"
        private const val META_LAST_CONFLICTS = "last_conflict_count"
        private const val META_BOOTSTRAP_COMPLETED = "bootstrap_completed"
        private const val META_REMOTE_PULL_COMPLETED = "remote_pull_completed"
        private const val META_SNAPSHOT_EPOCH = "snapshot_epoch_ms"
        private val SYNC_PAYLOAD_KEYS = listOf(
            "grade_value",
            "attendance_value",
            "grade_comment",
            "description_homework",
            "due_date_homework",
        )
    }
}
