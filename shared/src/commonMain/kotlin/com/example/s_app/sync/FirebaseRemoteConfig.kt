package com.example.s_app.sync

/**
 * Конфигурация Firebase из google-services.json (проект fir-app-e3797).
 * REST API работает на Android, Desktop и iOS без платформенного SDK.
 */
object FirebaseRemoteConfig {
    const val PROJECT_ID = "fir-app-e3797"
    const val API_KEY = "AIzaSyDPVeFxtU3GJj8V8juMLPQMzdKJfpbejDY"

    val isConfigured: Boolean
        get() = PROJECT_ID.isNotBlank() && API_KEY.isNotBlank() && API_KEY != "REPLACE_WITH_YOUR_FIREBASE_API_KEY"

    fun documentsBaseUrl(): String =
        "https://firestore.googleapis.com/v1/projects/$PROJECT_ID/databases/(default)/documents"

    fun queryUrl(): String = "${documentsBaseUrl()}:runQuery"
}
