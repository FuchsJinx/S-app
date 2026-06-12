package com.example.s_app

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform