package com.example.s_app.sync

actual fun createFirestoreGateway(): FirestoreGateway =
    if (System.getProperty("sapp.test.db") == "true") {
        DemoFirestoreGateway()
    } else {
        FirestoreRestGateway()
    }
