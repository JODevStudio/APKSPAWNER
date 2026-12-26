package com.venice.spawnsender

data class SpawnConfig(
    val packageName: String,
    val appLabel: String,
    val message: String,
    val count: Int,
    val delayMs: Long
)
