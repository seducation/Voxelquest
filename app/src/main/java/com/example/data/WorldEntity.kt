package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class GameMode {
    SURVIVAL, CREATIVE, ZOMBIES
}

@Entity(tableName = "worlds")
data class WorldEntity(
    @PrimaryKey val worldId: String,
    val name: String,
    val seed: Long,
    val gameMode: String,
    val playerX: Float,
    val playerY: Float,
    val playerZ: Float,
    val yawDeg: Float,
    val pitchDeg: Float,
    val health: Float,
    val hunger: Float,
    val timeOfDay: Float,
    val defeatedBossesCsv: String,
    val inventoryJson: String,
    val chestJson: String,
    val lastPlayedMs: Long
)
