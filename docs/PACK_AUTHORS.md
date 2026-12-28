# Pack author guide

Immersive Smithing is data-driven. Pack makers can add or override smithing recipes, material families, thermal bands, process profiles, anvil patterns, recycling rules, coverage dispositions, tags, and client-side workpiece/camera visuals using standard datapacks and resource packs (Forge `1.20.1` uses `pack_format: 15` for both datapacks and resource packs with `recipes/`, `tags/items/`, `"result": {"item": ...}`; NeoForge `1.21.1` uses `pack_format: 48` for **datapacks** and `pack_format: 34` for **resource packs** with `recipe/`, `tags/item/`, `"result": {"id": ...}` — see the ready-to-drop dual-loader sample under `docs/examples/datapack_override/` in the repository).

For Java IMC interfaces (`ImmersiveSmithingAPI`), `ItemSmithedEvent` / KubeJS hooks, and NBT / DataComponent schemas, see [API.md](API.md).

## Sample `pack.mcmeta`

Use `pack_format: 15` for Forge `1.20.1` (both datapacks and resource packs), `pack_format: 48` for NeoForge `1.21.1` **datapacks** (or `pack_format: 34` for NeoForge `1.21.1` **resource packs**, with `"neoforge:data_pack_format": 48` if bundling both), or declare `supported_formats` for a shared dual-loader datapack:

```json
{
  "pack": {
    "description": "Custom Immersive Smithing pack overrides",
    "pack_format": 15,
    "supported_formats": [15, 48]
  }
}
```

## Customization paths and reload timing

| Type | Forge `1.20.1` path | NeoForge `1.21.1` path | Pack side | Reload command |
| --- | --- | --- | --- | --- |
| **Smithing recipes** | `data/<ns>/recipes/<path>.json` | `data/<ns>/recipe/<path>.json` | Datapack | `/reload` or `/immersivesmithing reload` |
| **Per-source recipe policies** | `data/<source_ns>/immersive_smithing/recipe_policies/<source_path>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Material families** | `data/<ns>/immersive_smithing/materials/<name>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Recycling overrides** | `data/<ns>/immersive_smithing/recycling/<name>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Coverage policies** | `data/<ns>/immersive_smithing/coverage/<name>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Process profiles** | `data/<ns>/immersive_smithing/process_profiles/<name>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Anvil patterns** | `data/<ns>/immersive_smithing/anvil_patterns/<name>.json` | Same | Datapack | `/reload` or `/immersivesmithing reload` |
| **Item & entity tags** | `data/<ns>/tags/items/*.json`, `data/<ns>/tags/entity_types/*.json` | `data/<ns>/tags/item/*.json`, `data/<ns>/tags/entity_type/*.json` | Datapack | `/reload` or `/immersivesmithing reload` |
| **Workpiece visual profiles** | `assets/<ns>/immersive_smithing/workpiece_profiles/<name>.json` | Same | Resource pack | `F3+T` |
| **Station work-view cameras** | `assets/immersive_smithing/work_views/<station>.json` | Same | Resource pack | `F3+T` |
| **Ponder lesson mappings** | `assets/<ns>/immersive_smithing/lessons/<name>.json` | Same | Resource pack | `F3+T` |
| **Smithing Guide (Patchouli)** | `assets/immersive_smithing/patchouli_books/smithing_guide/<lang>/...` | Same | Resource pack | `F3+T` |

---

## Datapack schemas and inline examples

### 1. Smithing recipes (`immersive_smithing:smithing`)

Place in `data/<namespace>/recipes/<subpath>/<name>.json` on Forge `1.20.1` or `data/<namespace>/recipe/<subpath>/<name>.json` on NeoForge `1.21.1`. Explicit recipes always take priority over auto-detection for the same output item.

Forge `1.20.1` example:

```json
{
  "conditions": [
    { "type": "forge:mod_loaded", "modid": "examplemod" }
  ],
  "type": "immersive_smithing:smithing",
  "material": "forge:steel",
  "metal_units": 27,
  "auxiliary": [
    { "ingredient": { "item": "minecraft:stick" }, "count": 2 }
  ],
  "result": { "item": "examplemod:steel_pickaxe" },
  "anvil_pattern": "immersive_smithing:pickaxe",
  "process_profile": "immersive_smithing:pick_head",
  "replaces": [
    "examplemod:steel_pickaxe"
  ]
}
```

NeoForge `1.21.1` equivalent (uses `neoforge:conditions`, `c:*` material IDs, and `"result": { "id": ..., "components": ... }`):

```json
{
  "neoforge:conditions": [
    { "type": "neoforge:mod_loaded", "modid": "examplemod" }
  ],
  "type": "immersive_smithing:smithing",
  "material": "c:steel",
  "metal_units": 27,
  "auxiliary": [
    { "ingredient": { "item": "minecraft:stick" }, "count": 2 }
  ],
  "result": { "id": "examplemod:steel_pickaxe" },
  "anvil_pattern": "immersive_smithing:pickaxe",
  "process_profile": "immersive_smithing:pick_head",
  "replaces": [
    "examplemod:steel_pickaxe"
  ]
}
```

**Structural upgrade example** (consuming an existing item via `"consume_equipment": true`; on `1.21.1`, replace `"item"` inside `"result"` with `"id"`):

```json
{
  "type": "immersive_smithing:smithing",
  "material": "cataclysm:ignitium",
  "metal_units": 9,
  "auxiliary": [
    {
      "ingredient": { "item": "minecraft:netherite_helmet" },
      "count": 1,
      "consume_equipment": true
    }
  ],
  "result": { "item": "cataclysm:ignitium_helmet" },
  "anvil_pattern": "immersive_smithing:helmet",
  "keep_base_data": true,
  "replaces": [
    "cataclysm:smithing/ignitium_helmet"
  ]
}
```

**Key fields:**
- `material`: Material family ID (recipe is deactivated if missing/blacklisted).
- `metal_units`: Positive integer (`nugget = 1`, `ingot = 9`, `block = 81`).
- `auxiliary`: Optional list of non-metal components or `"consume_equipment": true` upgrade bases taken into escrow when committing the job.
- `anvil_pattern` / `process_profile`: Shape classification and working steps.
- `replaces`: Native recipe IDs disabled while this recipe is active (and if a pack removes all named native recipes, this smithing recipe disables itself too).
- `derived_from`: Native recipe IDs tracked without disabling them.
- `keep_base_data`: Default `true`; carries enchantments, trims, dye/heraldry, name/lore, proportional wear, fractional durability carry, Iron's Spells spell containers/upgrades/affinities, Botania Phantom Ink (`phantomInk`) and Ancient Wills (`AncientWill*`), Iron's Botany stored mana (`ironsbotany_mana`), Apotheosis affixes/sockets, and Durability Rarity tiers (`rarity_class` and rescaled `rarity_max_durability`) from a single `consume_equipment` stack.
- Custom condition `immersive_smithing:mod_version` (both loaders) and `immersive_smithing:spartan_type_enabled` (NeoForge `1.21.1`, placed under `"neoforge:conditions"` to gate Spartan Weaponry weapon types safely even when Spartan is absent):

```json
{
  "type": "immersive_smithing:mod_version",
  "modid": "medieval_boomsticks",
  "versions": "[1.2,1.3)"
}
```

```json
{
  "type": "immersive_smithing:spartan_type_enabled",
  "disabled": ["katana"]
}
```

### 2. Per-source recipe policies (`recipe_policies`)

Override whether an external source recipe can be converted/replaced by Immersive Smithing at `data/<source_namespace>/immersive_smithing/recipe_policies/<source_path>.json`:

```json
{
  "operation": "native",
  "reason": "Kept at crafting table for modpack progression"
}
```

Use `"operation": "native"` to keep the original recipe untouched, or `"operation": "forge"` to permit normal validation.

### 3. Material families (`materials`)

Define custom metals, heat bands, melt speeds, lava requirements, or casting outputs at `data/<namespace>/immersive_smithing/materials/<name>.json`:

```json
{
  "conditions": [
    { "type": "forge:not", "value": { "type": "forge:tag_empty", "tag": "forge:ingots/mithril" } }
  ],
  "family": "examplemod:mithril",
  "display_name": "material.examplemod.mithril",
  "sources": [
    { "tag": "forge:ingots/mithril", "units": 9 },
    { "tag": "forge:nuggets/mithril", "units": 1 },
    { "tag": "forge:storage_blocks/mithril", "units": 81 },
    { "item": "examplemod:mithril_scrap", "units": 3 }
  ],
  "melt_time_multiplier": 1.4,
  "requires_ignition": false,
  "required_fuel_tag": "immersive_smithing:netherite_fuels",
  "tint": "#66D9FF",
  "upgrade_policy": "addition",
  "casting": {
    "enabled": true,
    "ingot": "examplemod:mithril_ingot",
    "nugget": "examplemod:mithril_nugget"
  },
  "thermal": {
    "workable_min": 0.45,
    "optimal_min": 0.58,
    "optimal_max": 0.72,
    "workable_max": 0.80,
    "cooling": 0.9,
    "heating": 1.1
  }
}
```

- Set `"sources_only": true` to append extra sources to an existing family without overwriting its other properties.
- Set `"casting": false` to disable ingot/nugget casting for a family.
- `upgrade_policy`: `"shape"` (default; new metal only) or `"addition"` (consumes base piece + added metal).
- On NeoForge `1.21.1`, swap `conditions` / `forge:not` / `forge:tag_empty` for `neoforge:conditions` / `neoforge:not` / `neoforge:tag_empty` and use `c:ingots/<metal>`, `c:nuggets/<metal>`, and `c:storage_blocks/<metal>`.

### 4. Recycling overrides (`recycling`)

Place at `data/<namespace>/immersive_smithing/recycling/<name>.json`. Explicit overrides beat recipe analysis (`"recyclable": false` blocks melting even if sources exist):

```json
{
  "item": "examplemod:mithril_halberd",
  "family": "examplemod:mithril",
  "units": 36
}
```

```json
{
  "tag": "examplemod:unmeltable_relics",
  "recyclable": false
}
```

### 5. Process profiles (`process_profiles`)

Define custom anvil strike areas, operation kinds, faces, prerequisite ordering, quench timing, and fitting sockets at `data/<namespace>/immersive_smithing/process_profiles/<name>.json`:

```json
{
  "schema_version": 1,
  "workpiece_profile": "immersive_smithing:straight_blade",
  "patterns": ["examplemod:katana_long"],
  "heat": { "workable_min": 0.45, "optimal_min": 0.60, "optimal_max": 0.74, "workable_max": 0.82 },
  "operations": [
    { "id": "form_tang",  "region": "tang",  "kind": "shape",  "work": 3, "weight": 1, "face": "front", "area": [0.0, 0.25, -0.5, 0.5] },
    { "id": "draw_blade", "region": "blade", "kind": "draw",   "work": 6, "weight": 3, "face": "front", "area": [0.25, 0.85, -0.5, 0.5] },
    { "id": "dress_edge", "region": "edge",  "kind": "finish", "work": 3, "weight": 2, "face": "back",  "area": [0.25, 1.0, -0.5, 0.5], "after": ["draw_blade"] }
  ],
  "quench": { "duration_ticks": 65, "immersion_min": 0.7 },
  "assembly": [
    { "auxiliary_index": 0, "socket": "grip" }
  ]
}
```

Valid `operations[].kind` values: `punch`, `spread`, `draw` (rough work: `1.6x` heavy blow work, `100%` precision), `shape`, `curve`, `dish`, `finish`.

### 6. Anvil patterns (`anvil_patterns`)

Classify custom items by item tag at `data/<namespace>/immersive_smithing/anvil_patterns/<name>.json`:

```json
{
  "targets": [[0.5, 0.5]],
  "categories": ["examplemod:glaives"]
}
```

### 7. Coverage decisions (`coverage`)

Document how non-forged items in an integrated mod are obtained for `/immersivesmithing catalog <modid>` at `data/<namespace>/immersive_smithing/coverage/<name>.json` (use `"neoforge:conditions"` / `"neoforge:mod_loaded"` on `1.21.1`):

```json
{
  "conditions": [ { "type": "forge:mod_loaded", "modid": "examplemod" } ],
  "mod": "examplemod",
  "tested_version": "1.0.0",
  "policies": [
    { "items": ["examplemod:boss_crown"], "disposition": "protected_loot", "reason": "Boss drop only" },
    { "items": ["examplemod:open_helm"], "disposition": "native_transformation", "reason": "Opened visor state", "state_of": "examplemod:closed_helm" }
  ]
}
```

### 8. Essential tags

Item tags live under `data/immersive_smithing/tags/items/` on Forge `1.20.1` and singular `data/immersive_smithing/tags/item/` on NeoForge `1.21.1`:

- `smithable_equipment.json`: Force-include equipment for auto-detection (even unbreakable items).
- `non_smithable_equipment.json`: Never auto-detect, disable, or allow explicit smithing.
- `smithable_shields.json` / `non_smithable_shields.json`: Control shield redirection.
- `quality_eligible.json`: Allow loot quality & Grindstone refinement for non-forged items (such as uniques/relics).
- `non_recyclable.json`: Prevent items from being melted down in the forge.
- `forge_fuels.json` / `forge_igniters.json` / `netherite_fuels.json`: Control valid solid fuels, igniters, and high-tier fuels.
- Weapon pattern tags (all 19): `longswords`, `greatswords`, `katanas`, `sabers`, `rapiers`, `daggers`, `parrying_daggers`, `spears`, `glaives`, `halberds`, `scythes`, `battleaxes`, `battle_hammers`, `cestusae`, `katars`, `crowbills`, `twinblades`, `warglaives`, `chakrams` (on NeoForge `1.21.1`, under `tags/item/`).

Example `data/immersive_smithing/tags/items/non_smithable_equipment.json` (or `tags/item/non_smithable_equipment.json` on `1.21.1`):

```json
{
  "replace": false,
  "values": [
    { "id": "examplemod:special_quest_sword", "required": false }
  ]
}
```

Entity type tag `data/immersive_smithing/tags/entity_types/weapon_scaled_projectiles.json` (`data/immersive_smithing/tags/entity_type/weapon_scaled_projectiles.json` on NeoForge `1.21.1`) lists thrown projectiles whose damage already comes from the item stack's attack damage attribute so `ProjectileEfficacy` does not multiply them twice.

---

## Resource pack schemas and inline examples

### Workpiece visual profile

Controls how a workpiece deforms on the anvil (`assets/<namespace>/immersive_smithing/workpiece_profiles/<name>.json`):

```json
{
  "billet": { "length": 0.42, "width": 0.12, "thickness": 0.07 },
  "length": 0.92,
  "width": [[0.0, 0.045], [0.27, 0.14], [0.84, 0.095], [1.0, 0.01]],
  "thickness": [[0.0, 0.05], [0.3, 0.026], [1.0, 0.012]],
  "curve": [[0.0, 0.0], [1.0, 0.0]],
  "lift": [[0.0, 0.0], [1.0, 0.0]],
  "dish": 0.0,
  "sockets": { "grip": [0.06, 0.0] }
}
```

### Station work-view camera scene

Customize Cinematic camera framing in `assets/immersive_smithing/work_views/smiths_anvil.json` (in 0–16 block pixels facing north; players can also toggle between `camera.framing = "STANDARD"` and `"LOWER"` in `immersive_smithing-client.toml`):

```json
{
  "camera": { "position": [11.52, 33.83, -3.01], "target": [8.0, 16.32, 8.8] },
  "transition": 0.4,
  "glances": {
    "fitting": { "position": [9.92, 31.15, 2.51], "target": [8.0, 16.32, 10.4], "time": 0.45 }
  },
  "neighbors": { "range": 3, "time": 0.45 },
  "item_zone": { "from": [3.2, 15.04, 4.48], "to": [12.8, 18.88, 14.08] }
}
```

### Ponder lesson mapping

Map a custom datapack process profile to one of the 15 built-in Process Atlas Ponder demonstrations at `assets/<namespace>/immersive_smithing/lessons/<name>.json`:

```json
{
  "lesson": "atlas_polearm_head",
  "profiles": ["examplemod:spear_head"]
}
```

---

## Overgeared & Mazu's Furnaces pack authoring notes

- **Overgeared ownership:** Any recipe in the `overgeared` namespace or recipe consuming Overgeared tool heads/casts claims its output automatically while `integrations.overgeared = true`. To keep an item forgeable via Immersive Smithing or restore an overridden item cleanly, use `recipes.smithingRecipeBlacklist` or a datapack `recipe_policies/<path>.json` (`"operation": "native"`). Datapack material definitions (`materials/*.json`) and `ISmithingMaterialProvider` overrides always take precedence over Overgeared preheated-ingot fallback resolution. Unfinished/hot Overgeared parts stay blocked from smithing stock (`#overgeared:tool_parts`, `#overgeared:heated_metals`, `#forge:hot_items` / `#c:hot_items`).
- **Mazu's Furnaces fuel ceiling:** When `mazusfurnaces` and `integrations.mazusFurnaces = true` are active, solid fuels rated below `900 C` (`#mazusfurnaces:fuels/pit_kiln` / sticks / low-heat wood fuels) are rejected at the Smith's Forge, and raw ores cannot bypass Mazu's smelters (`acceptAnyFurnaceFuel` still requires Mazu's high-heat check unless `mazusFurnaces = false`).

---

## Sample shared server config (`config/immersive_smithing-server.toml`)

Placing this file in `config/` applies shared settings across all worlds on the instance (reload edits with `/immersivesmithing reload`):

```toml
[recipes]
  replaceMetalEquipmentRecipes = true
  allowVanillaCraftingAlongsideSmithing = false
  autoDetectEquipment = true
  autoDetectModdedMetals = true

[work]
  overheatBurns = false
  jobPrioritySeconds = 300

[lootQuality]
  mode = "STANDARD"
```

---

## World migration, upgrading, and uninstalling

- **Coming from Ote's Smithing:** Immersive Smithing uses a separate mod ID (`immersive_smithing`) and is **not** save-compatible with Ote's Smithing. Back up your world and remove the old jar before switching.
- **Upgrading from Immersive Smithing 1.2 to 1.3.x:** Worlds, configs, and datapacks migrate cleanly:
  - Old `FORGED` workpieces keep their Forge Score and begin shaping on the new anvil.
  - Old `SHAPED` workpieces keep both scores and only need quenching.
  - Legacy 1.2 forge component escrows drop safely at the forge on first tick.
  - Unreadable workpieces (from a removed mod) are kept intact as raw NBT rather than deleted.
- **Uninstalling:** Removing Immersive Smithing removes its four station blocks, tongs/hammers, `hot_workpiece`, and `smithing_guide`. Finished vanilla/modded equipment remains usable (vanilla durability and enchantments stay intact; `immersive_smithing` quality NBT on `1.20.1` or `ModDataComponents` on `1.21.1` becomes inert). Back up worlds first.
