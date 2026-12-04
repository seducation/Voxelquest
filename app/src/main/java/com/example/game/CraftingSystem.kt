package com.example.game

data class CraftingIngredient(val item: GameItem, val count: Int)

data class CraftingRecipe(
    val id: String,
    val output: GameItem,
    val outputCount: Int,
    val ingredients: List<CraftingIngredient>,
    val requiresWorkbench: Boolean = false
)

data class SmeltingRecipe(
    val id: String,
    val input: GameItem,
    val output: GameItem,
    val outputCount: Int = 1
)

object CraftingSystem {
    val craftingRecipes = listOf(
        CraftingRecipe("planks", ItemRegistry.PLANKS, 4, listOf(CraftingIngredient(ItemRegistry.WOOD_LOG, 1))),
        CraftingRecipe("sticks", ItemRegistry.STICK, 4, listOf(CraftingIngredient(ItemRegistry.PLANKS, 2))),
        CraftingRecipe("workbench", ItemRegistry.CRAFTING_TABLE, 1, listOf(CraftingIngredient(ItemRegistry.PLANKS, 4))),
        CraftingRecipe("torch", ItemRegistry.TORCH, 4, listOf(CraftingIngredient(ItemRegistry.COAL, 1), CraftingIngredient(ItemRegistry.STICK, 1))),
        CraftingRecipe("ladder", ItemRegistry.LADDER, 3, listOf(CraftingIngredient(ItemRegistry.STICK, 4))),
        CraftingRecipe("furnace", ItemRegistry.FURNACE, 1, listOf(CraftingIngredient(ItemRegistry.STONE, 8)), requiresWorkbench = true),
        CraftingRecipe("chest", ItemRegistry.CHEST, 1, listOf(CraftingIngredient(ItemRegistry.PLANKS, 8)), requiresWorkbench = true),
        CraftingRecipe("wood_pick", ItemRegistry.WOOD_PICKAXE, 1, listOf(CraftingIngredient(ItemRegistry.PLANKS, 3), CraftingIngredient(ItemRegistry.STICK, 2)), requiresWorkbench = true),
        CraftingRecipe("stone_pick", ItemRegistry.STONE_PICKAXE, 1, listOf(CraftingIngredient(ItemRegistry.STONE, 3), CraftingIngredient(ItemRegistry.STICK, 2)), requiresWorkbench = true),
        CraftingRecipe("iron_pick", ItemRegistry.IRON_PICKAXE, 1, listOf(CraftingIngredient(ItemRegistry.IRON_INGOT, 3), CraftingIngredient(ItemRegistry.STICK, 2)), requiresWorkbench = true),
        CraftingRecipe("diamond_pick", ItemRegistry.DIAMOND_PICKAXE, 1, listOf(CraftingIngredient(ItemRegistry.DIAMOND, 3), CraftingIngredient(ItemRegistry.STICK, 2)), requiresWorkbench = true),
        CraftingRecipe("wood_sword", ItemRegistry.WOOD_SWORD, 1, listOf(CraftingIngredient(ItemRegistry.PLANKS, 2), CraftingIngredient(ItemRegistry.STICK, 1)), requiresWorkbench = true),
        CraftingRecipe("stone_sword", ItemRegistry.STONE_SWORD, 1, listOf(CraftingIngredient(ItemRegistry.STONE, 2), CraftingIngredient(ItemRegistry.STICK, 1)), requiresWorkbench = true),
        CraftingRecipe("iron_sword", ItemRegistry.IRON_SWORD, 1, listOf(CraftingIngredient(ItemRegistry.IRON_INGOT, 2), CraftingIngredient(ItemRegistry.STICK, 1)), requiresWorkbench = true),
        CraftingRecipe("diamond_sword", ItemRegistry.DIAMOND_SWORD, 1, listOf(CraftingIngredient(ItemRegistry.DIAMOND, 2), CraftingIngredient(ItemRegistry.STICK, 1)), requiresWorkbench = true),
        CraftingRecipe("crystal_sword", ItemRegistry.CRYSTAL_SWORD, 1, listOf(CraftingIngredient(ItemRegistry.AETHER_CRYSTAL, 2), CraftingIngredient(ItemRegistry.DIAMOND, 1), CraftingIngredient(ItemRegistry.STICK, 1)), requiresWorkbench = true),
        CraftingRecipe("iron_armor", ItemRegistry.IRON_ARMOR, 1, listOf(CraftingIngredient(ItemRegistry.IRON_INGOT, 6)), requiresWorkbench = true),
        CraftingRecipe("diamond_armor", ItemRegistry.DIAMOND_ARMOR, 1, listOf(CraftingIngredient(ItemRegistry.DIAMOND, 6)), requiresWorkbench = true),
        CraftingRecipe("nature_bow", ItemRegistry.NATURE_BOW, 1, listOf(CraftingIngredient(ItemRegistry.WOOD_LOG, 2), CraftingIngredient(ItemRegistry.STICK, 3), CraftingIngredient(ItemRegistry.AETHER_CRYSTAL, 1)), requiresWorkbench = true),
        CraftingRecipe("bricks_craft", ItemRegistry.BRICKS, 4, listOf(CraftingIngredient(ItemRegistry.STONE, 4), CraftingIngredient(ItemRegistry.COAL, 1)), requiresWorkbench = true),
        CraftingRecipe("glass_craft", ItemRegistry.GLASS, 4, listOf(CraftingIngredient(ItemRegistry.SAND, 4), CraftingIngredient(ItemRegistry.COAL, 1)), requiresWorkbench = true),
        CraftingRecipe("golden_apple", ItemRegistry.GOLDEN_APPLE, 1, listOf(CraftingIngredient(ItemRegistry.APPLE, 1), CraftingIngredient(ItemRegistry.GOLD_INGOT, 4)), requiresWorkbench = true),
        CraftingRecipe("key_temple", ItemRegistry.KEY_TEMPLE, 1, listOf(CraftingIngredient(ItemRegistry.GOLD_INGOT, 2), CraftingIngredient(ItemRegistry.BONE, 2)), requiresWorkbench = true),
        CraftingRecipe("key_jungle", ItemRegistry.KEY_JUNGLE, 1, listOf(CraftingIngredient(ItemRegistry.IRON_INGOT, 2), CraftingIngredient(ItemRegistry.LEAVES, 4)), requiresWorkbench = true),
        CraftingRecipe("key_frozen", ItemRegistry.KEY_FROZEN, 1, listOf(CraftingIngredient(ItemRegistry.DIAMOND, 1), CraftingIngredient(ItemRegistry.ICE, 4)), requiresWorkbench = true),
        CraftingRecipe("key_abyss", ItemRegistry.KEY_ABYSS, 1, listOf(CraftingIngredient(ItemRegistry.AETHER_CRYSTAL, 3), CraftingIngredient(ItemRegistry.OBSIDIAN, 4)), requiresWorkbench = true)
    )

    val smeltingRecipes = listOf(
        SmeltingRecipe("smelt_iron", ItemRegistry.RAW_IRON, ItemRegistry.IRON_INGOT),
        SmeltingRecipe("smelt_gold", ItemRegistry.RAW_GOLD, ItemRegistry.GOLD_INGOT),
        SmeltingRecipe("smelt_glass", ItemRegistry.SAND, ItemRegistry.GLASS),
        SmeltingRecipe("smelt_bricks", ItemRegistry.STONE, ItemRegistry.BRICKS),
        SmeltingRecipe("cook_steak", ItemRegistry.RAW_MEAT, ItemRegistry.COOKED_STEAK)
    )

    fun canCraft(recipe: CraftingRecipe, inventory: List<InventorySlot?>): Boolean {
        return recipe.ingredients.all { req ->
            countItem(inventory, req.item.id) >= req.count
        }
    }

    fun countItem(inventory: List<InventorySlot?>, itemId: String): Int =
        inventory.filterNotNull().filter { it.item.id == itemId }.sumOf { it.count }
}
