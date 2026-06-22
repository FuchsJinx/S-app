package com.example.s_app.sync

import com.example.s_app.currentEpochMs
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout

enum class ConnectionQuality(
    val activeBars: Int,
    val label: String,
) {
    Offline(0, "Нет соединения"),
    Weak(1, "Слабое"),
    Moderate(2, "Среднее"),
    Good(3, "Хорошее"),
    Excellent(4, "Отличное"),
}

object ConnectionMonitor {
    private const val POLL_INTERVAL_MS = 4_000L
    private const val PROBE_TIMEOUT_MS = 3_500L

    suspend fun observe(onUpdate: (ConnectionQuality) -> Unit) {
        while (true) {
            onUpdate(measure())
            delay(POLL_INTERVAL_MS)
        }
    }

    suspend fun measure(): ConnectionQuality = runCatching {
        withTimeout(PROBE_TIMEOUT_MS) {
            val start = currentEpochMs()
            val url =
                "${FirebaseRemoteConfig.documentsBaseUrl()}/${FirestoreSyncSupport.META_COLLECTION}/${FirestoreSyncSupport.META_STATUS_DOCUMENT_ID}"
            val response = SyncHttpClient.instance.get(url) {
                parameter("key", FirebaseRemoteConfig.API_KEY)
            }
            val latency = currentEpochMs() - start
            val reachable = response.status.isSuccess() || response.status.value == 404
            qualityFromLatency(latency, reachable)
        }
    }.getOrDefault(ConnectionQuality.Offline)

    private fun qualityFromLatency(latencyMs: Long, reachable: Boolean): ConnectionQuality {
        if (!reachable) return ConnectionQuality.Offline
        return when {
            latencyMs > 2_500 -> ConnectionQuality.Weak
            latencyMs > 1_200 -> ConnectionQuality.Moderate
            latencyMs > 400 -> ConnectionQuality.Good
            else -> ConnectionQuality.Excellent
        }
    }
}
