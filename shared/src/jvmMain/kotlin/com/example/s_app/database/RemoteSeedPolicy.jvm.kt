package com.example.s_app.database

actual fun prefersRemoteSeedOnFirstLaunch(): Boolean = true

actual fun allowLocalSeedOverride(): Boolean =
    System.getProperty("sapp.test.db") == "true"
