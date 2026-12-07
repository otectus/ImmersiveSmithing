# Metals and tier progression

Immersive Smithing measures all molten metal in **units**, automatically recognizes modded metals, and replaces vanilla's Netherite smithing-table template step with direct forging.

## Metal unit scale

Every metal item resolves to an integer unit value:

| Form | Metal units | Notes |
| --- | --- | --- |
| **Nugget** | `1` | Smallest unit; also castable back out of the forge |
| **Ingot / Raw Ore** | `9` | Standard ingot or raw metal chunk |
| **Storage Block / Raw Block** | `81` | Equivalent to 9 ingots |
| **Equipment (recycled)** | Variable | Recovers its recognized primary metal units (scaled by `recyclingEfficiency`) |

Standard vanilla equipment recipes (`iron`, `golden`, `netherite`) use these forge costs:

| Equipment | Metal units | Ingot equivalent | Components (`auxiliary`) | Anvil pattern |
| --- | --- | --- | --- | --- |
| Sword | `18` | `2` ingots | `1x` Stick | `sword` |
| Pickaxe | `27` | `3` ingots | `2x` Stick | `pickaxe` |
| Axe | `27` | `3` ingots | `2x` Stick | `axe` |
| Shovel | `9` | `1` ingot | `2x` Stick | `shovel` |
| Hoe | `18` | `2` ingots | `2x` Stick | `hoe` |
| Shears (Iron) | `18` | `2` ingots | *(none)* | `generic_tool` |
| Helmet | `45` | `5` ingots | *(none)* | `helmet` |
| Chestplate | `72` | `8` ingots | *(none)* | `chestplate` |
| Leggings | `63` | `7` ingots | *(none)* | `leggings` |
| Boots | `36` | `4` ingots | *(none)* | `boots` |

## Built-in and modded metal families

The base melt time is **`160` ticks (`8` seconds)** per batch, multiplied by each family's `melt_time_multiplier`:

### Core vanilla families

| Family ID | Display name | Melt multiplier | Fuel requirement | Upgrade policy |
| --- | --- | --- | --- | --- |
| `minecraft:iron` | Iron | `1.0x` | `#immersive_smithing:forge_fuels` (ignited) | `shape` |
| `minecraft:gold` | Gold | `0.8x` | `#immersive_smithing:forge_fuels` (ignited) | `shape` |
| `minecraft:copper` | Copper | `0.9x` | `#immersive_smithing:forge_fuels` (ignited) | `shape` |
| `minecraft:netherite` | Netherite | `1.5x` | Lava only (`immersive_smithing:netherite_fuels`, no ignition) | `shape` |

### Pre-defined Forge metals

These families activate automatically whenever another mod populates the matching `forge:ingots/<metal>` tag:

| Family ID | Melt multiplier | Sources covered |
| --- | --- | --- |
| `forge:tin` | `0.7x` | Ingots (`9`), nuggets (`1`), blocks (`81`), raw ores (`9`), raw blocks (`81`) |
| `forge:lead` | `0.7x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:silver` | `0.85x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:electrum` | `0.8x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:aluminum` | `0.8x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:bronze` | `0.9x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:constantan` | `1.0x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:nickel` | `1.1x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:invar` | `1.2x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:steel` | `1.3x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:platinum` | `1.4x` | Ingots, nuggets, blocks, raw ores, raw blocks |

### Mod-specific built-in families

When the corresponding mod is installed, Immersive Smithing supplies tuned material definitions, names, tints, fuel rules, and upgrade policies:

| Mod | Families | Melt multiplier | Special rules |
| --- | --- | --- | --- |
| **Botania** | `forge:manasteel` (`1.2x`), `forge:elementium` (`1.3x`), `forge:terrasteel` (`1.5x`) | `1.2x`–`1.5x` | Terrasteel uses `addition` policy (consumes Manasteel piece + added Terrasteel) |
| **Cataclysm** | `cataclysm:black_steel` (`1.5x`), `cataclysm:ancient_metal` (`1.5x`), `cataclysm:witherite` (`2.0x`), `cataclysm:cursium` (`2.0x`), `cataclysm:ignitium` (`2.0x`) | `1.5x`–`2.0x` | Witherite, Cursium, and Ignitium require **lava**, use `addition` policy, and preserve unbreakable Ignitium/Cursium armor as smithable |
| **Ice and Fire** | `forge:fire_dragonsteel`, `forge:ice_dragonsteel`, `forge:lightning_dragonsteel` | `2.0x` | Require **lava**; `shape` policy |
| **Iron's Spells 'n Spellbooks** | `forge:mithril` (`1.5x`), `forge:pyrium` (`2.0x`) | `1.5x`–`2.0x` | Pyrium requires **lava** and uses `addition` (reworks loot bases); cloth wizard robes stay at the crafting table |
| **MCA Reborn** | `forge:rose_gold` | `1.0x` | Custom display name and molten tint |
| **Epic Knights: Seven Kingdoms** | `forge:blacked_steel`, `forge:gilded_steel` | `1.3x` | Custom display names and molten tints |

Any other metal registered under `forge:ingots/<metal>` (except `brick` and `nether_brick` by default) automatically creates a `forge:<metal>` material family when `autoDetectModdedMetals` is enabled.

## Heat bands

All built-in metals and profiles share the default `0–100%` (`0–10,000`) thermal scale (customizable per metal or profile in datapacks):

| Heat band | Range | In-world behavior |
| --- | --- | --- |
| **Too cold** (`cold`) | `< 45%` | Cannot be drawn or struck on the anvil; place on the reheat rest |
| **Workable** (`warm`) | `45%` – `57.9%` | Can be drawn or struck, with reduced work (`70%` at bottom) and `50%`–`100%` heat quality |
| **Ideal** (`ideal`) | `58%` – `72%` | Maximum heat quality (`100%`) for both billet drawing and hammer blows |
| **Hot** (`hot`) | `72.1%` – `80%` | Still workable (`100%` down to `75%` heat quality) with maximum work per blow (`100%`) |
| **Overheating** (`overheated`) | `80.1%` – `94.9%` | Builds **scale** per tick (reduces Forge Score unless hammered off) and drops heat quality (`75%` down to `30%`) |
| **Burning** (`burning`) | `>= 95%` | Rapid scale buildup; if `work.overheatBurns = true`, holding `>= 95%` for 3 seconds (`60` ticks) turns the piece **Faulty** |

Without pumping the bellows, a lit forge heats toward `50%` (`5000`); pumping the bellows pushes the fire up to `98%` (`9800`), so ease off the bellows once your billet enters the Ideal band.

## Netherite and upgrade policies

- **Direct Netherite smithing:** Vanilla Netherite tools, weapons, and armor (and compatible modded Netherite upgrades) are forged straight from **Netherite Ingots** in a **lava-heated** forge — no Diamond base equipment and no Netherite Upgrade Smithing Template are needed.
- **Shape vs Addition policy:**
  - **`shape` policy** (Netherite, Dragonsteel): The forge recipe costs the full shape in the new metal (e.g., `18` Netherite units + `1` Stick for a Netherite Sword) and needs no base item.
  - **`addition` policy** (Ignitium, Cursium, Witherite, Pyrium, Terrasteel): Scarce endgame metals consume the base equipment plus the added metal (for example, an Ignitium Helmet takes `9` Ignitium units + `1` Netherite Helmet), transferring enchantments, custom names, lore, armor trims, and proportional wear while forging fresh quality and Maker's Mark.
- **Armor trims:** Vanilla Smithing Table **Armor Trim** recipes are never disabled and preserve all quality scores and Maker's Marks.

## Smithing tool tier progression

Smithing Tongs and Hammers exist in four tiers. **Stone tools can complete every recipe and reach Masterwork quality** — higher tiers reward you with faster hammer recovery, higher durability, and better enchantability, never a direct quality bonus.

| Tier | Crafting material | Default durability | Blow recovery (Normal / Heavy) | Enchantability | Repair item (Vanilla Anvil) | Notes |
| --- | --- | --- | --- | --- | --- | --- |
| **Stone** | `#minecraft:stone_tool_materials` | `512` | `12` ticks (`0.60s`) / `18` ticks | `5` | Cobblestone / Blackstone / Cobbled Deepslate | Starter tier; available from Toolsmith/Weaponsmith |
| **Iron** | Iron Ingots | `1024` | `11` ticks (`0.55s`) / `16` ticks | `14` | Iron Ingot | High enchantability; Unbreaking & Mending compatible |
| **Diamond** | Diamonds | `2048` | `10` ticks (`0.50s`) / `15` ticks | `10` | Diamond | Long-lasting workshop workhorse |
| **Netherite** | Diamond tool + 1 Netherite Ingot (shapeless) | `4096` | `9` ticks (`0.45s`) / `13` ticks | `15` | Netherite Ingot | Fire-resistant item; fastest possible hammer recovery |
