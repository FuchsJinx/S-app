package com.example.s_app.database

expect fun prefersRemoteSeedOnFirstLaunch(): Boolean

/** Тестовая in-memory БД на JVM — всегда с локальным seed. */
expect fun allowLocalSeedOverride(): Boolean
