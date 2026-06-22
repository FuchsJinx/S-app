package com.example.s_app.sync

actual fun createFirestoreGateway(): FirestoreGateway = FirestoreRestGateway()
