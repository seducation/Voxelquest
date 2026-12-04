package com.example.ai

import com.example.world.BiomeType
import com.example.world.DungeonType

enum class ImageSizeOption(val label: String, val pixels: Int) {
    SIZE_1K("1K", 1024),
    SIZE_2K("2K", 2048),
    SIZE_4K("4K", 4096)
}

data class AiAdviceResult(
    val title: String,
    val content: String,
    val isPlaceholder: Boolean,
    val notice: String
)

data class AiImageResult(
    val prompt: String,
    val size: ImageSizeOption,
    val modelLabel: String,
    val statusNote: String,
    val isPlaceholder: Boolean
)

interface AiRepository {
    suspend fun analyzeWorldAndAdvise(
        worldName: String,
        biome: BiomeType,
        nearbyDungeon: DungeonType?,
        health: Float,
        defeatedBossCount: Int
    ): AiAdviceResult

    suspend fun generateBlueprintSuggestion(
        themePrompt: String,
        biome: BiomeType
    ): AiAdviceResult

    suspend fun generateConceptArt(
        prompt: String,
        size: ImageSizeOption
    ): AiImageResult
}

/**
 * Placeholder implementation used when Firebase AI Logic is disabled/declined.
 * Returns clearly labeled sample responses with an in-app notice explaining Firebase requirement.
 */
class PlaceholderAiRepository : AiRepository {
    private val firebaseNotice =
        "Notice: Live Gemini AI & image generation require Firebase AI Logic. Showing sample placeholder output."

    override suspend fun analyzeWorldAndAdvise(
        worldName: String,
        biome: BiomeType,
        nearbyDungeon: DungeonType?,
        health: Float,
        defeatedBossCount: Int
    ): AiAdviceResult {
        val dungeonAdvice = if (nearbyDungeon != null) {
            "Nearby Dungeon: ${nearbyDungeon.displayName} (Boss: ${nearbyDungeon.bossName}). " +
                "Weakness: ${nearbyDungeon.weakness}. Resistance: ${nearbyDungeon.resistance}. " +
                "Reward: ${nearbyDungeon.rewardSummary}."
        } else {
            "No dungeon within immediate radar. Follow the Dungeon Compass to locate the Ancient Temple or Jungle Dungeon."
        }

        val healthTip = if (health < 10f) {
            "Your health is low (${health.toInt()}/20) — eat Seared Steak or Orchard Apples before engaging enemies."
        } else {
            "Health is steady (${health.toInt()}/20). Craft Iron or Diamond gear before challenging Tier ${defeatedBossCount + 1} bosses."
        }

        return AiAdviceResult(
            title = "Sample AI Scout Report — $worldName",
            content = "[SAMPLE RESPONSE] Current Biome: ${biome.displayName}.\n$dungeonAdvice\n$healthTip",
            isPlaceholder = true,
            notice = firebaseNotice
        )
    }

    override suspend fun generateBlueprintSuggestion(
        themePrompt: String,
        biome: BiomeType
    ): AiAdviceResult {
        val cleanPrompt = themePrompt.ifBlank { "Watchtower Fortress" }
        return AiAdviceResult(
            title = "Sample AI Build Plan: $cleanPrompt",
            content = "[SAMPLE RESPONSE] Blueprint for \"$cleanPrompt\" in ${biome.displayName}:\n" +
                "1. Foundation: 9x9 perimeter using ${biome.surfaceBlock.displayName} & Granite Stone.\n" +
                "2. Walls: 4 blocks tall with Clear Glass window slits and Glow Lantern corners.\n" +
                "3. Interior: Place Workbench, Smelter Forge, and Vault Chest along the north wall.",
            isPlaceholder = true,
            notice = firebaseNotice
        )
    }

    override suspend fun generateConceptArt(
        prompt: String,
        size: ImageSizeOption
    ): AiImageResult {
        return AiImageResult(
            prompt = prompt.ifBlank { "Voxel citadel overlooking glowing crystal caves" },
            size = size,
            modelLabel = "gemini-3-pro-image-preview (${size.label} • ${size.pixels}px)",
            statusNote = "[SAMPLE PLACEHOLDER] Concept art synthesis at ${size.label} (${size.pixels}x${size.pixels}) " +
                "for \"$prompt\" is paused because Firebase AI Logic was not enabled.",
            isPlaceholder = true
        )
    }
}
