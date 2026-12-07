# Datapack Override Example

Drop this folder into a world's `datapacks/` directory to test pack-level overrides over Immersive Smithing defaults. Both Minecraft `1.20.1` (`recipes/`, `tags/items/`, `"result": {"item": ...}`) and `1.21.1` (`recipe/`, `tags/item/`, `"result": {"id": ...}`) paths are included alongside `supported_formats: [15, 48]`, so the same folder loads cleanly on either Forge `1.20.1` or NeoForge `1.21.1`:

1. **`data/immersive_smithing/recipes/smithing/iron_sword.json`** (`1.20.1`) / **`data/immersive_smithing/recipe/smithing/iron_sword.json`** (`1.21.1`):
   Replaces the bundled 18-unit `immersive_smithing:smithing/iron_sword` recipe with a 27-unit heavy iron sword recipe and logs an explicit datapack override decision in `/immersivesmithing catalog` and `/immersivesmithing report`.
2. **`data/immersive_smithing/tags/items/non_smithable_equipment.json`** (`1.20.1`) / **`data/immersive_smithing/tags/item/non_smithable_equipment.json`** (`1.21.1`):
   Demonstrates holding an item (`minecraft:golden_hoe`) back from Immersive Smithing automatic detection while preserving its native crafting route and recording the `#immersive_smithing:non_smithable_equipment` selector in the catalog report.

Server-config alternatives in `immersive_smithing-server.toml` include `recipes.smithingRecipeBlacklist`, `recipes.recipeBlacklist`, `recipes.autoDetectExclusions`, `recipes.autoMetalExclusions`, and per-mod toggles under `[integrations]`.
