# Metals and tier progression

Immersive Smithing measures all molten metal in **units**, automatically recognizes modded metals, and replaces vanilla's Netherite smithing-table template step with direct forging.

## Metal unit scale

Every metal item resolves to an integer unit value:

| Form | Metal units | Notes |
| --- | --- | --- |
| **Nugget** | `1` | Smallest unit; also castable back out of the forge |
| **Ingot / Raw Ore** | `9` | Standard ingot or raw metal chunk |
| **Storage Block / Raw Block** | `81` | Equivalent to 9 ingots |
| **Equipment (recycled)** | Variable | Recovers its recognized primary metal units (scaled by remaining durability when `recycling.scaleRecyclingByDurability = true`, and by `recyclingEfficiency`) |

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

### Pre-defined Forge / common metals (`forge:*` on `1.20.1`, `c:*` on `1.21.1`)

These families activate automatically whenever another mod populates the matching `forge:ingots/<metal>` (`1.20.1`) or `c:ingots/<metal>` (`1.21.1`) tag:

| Family ID (`1.20.1` / `1.21.1`) | Melt multiplier | Sources covered |
| --- | --- | --- |
| `forge:tin` / `c:tin` | `0.7x` | Ingots (`9`), nuggets (`1`), blocks (`81`), raw ores (`9`), raw blocks (`81`) |
| `forge:lead` / `c:lead` | `0.7x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:silver` / `c:silver` | `0.85x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:electrum` / `c:electrum` | `0.8x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:aluminum` / `c:aluminum` | `0.8x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:bronze` / `c:bronze` | `0.9x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:constantan` / `c:constantan` | `1.0x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:nickel` / `c:nickel` | `1.1x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:invar` / `c:invar` | `1.2x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:steel` / `c:steel` | `1.3x` | Ingots, nuggets, blocks, raw ores, raw blocks |
| `forge:platinum` / `c:platinum` | `1.4x` | Ingots, nuggets, blocks, raw ores, raw blocks |

### Mod-specific built-in families

When the corresponding mod is installed, Immersive Smithing supplies tuned material definitions, names, tints, fuel rules, and upgrade policies (using `forge:*` IDs on Forge `1.20.1` and `c:*` IDs on NeoForge `1.21.1` where marked):

| Mod | Families | Melt multiplier | Special rules |
| --- | --- | --- | --- |
| **Botania & Iron's Botany** | `forge:manasteel` (`1.2x`), `forge:elementium` (`1.3x`), `forge:terrasteel` (`1.5x`) (`c:*` on `1.21.1`) | `1.2x`–`1.5x` | Governed by `integrations.botania`; Terrasteel uses `addition` policy (consumes Manasteel piece + added Terrasteel, preserving `phantomInk`, `AncientWill*`, and `ironsbotany_mana`); Manaweave robes stay non-smithable while `botania:glass_pickaxe` and Iron's Botany non-forged mage gear/staves/wands are `#quality_eligible` |
| **Cataclysm** | `cataclysm:black_steel` (`1.5x`), `cataclysm:ancient_metal` (`1.5x`), `cataclysm:witherite` (`2.0x`), `cataclysm:cursium` (`2.0x`), `cataclysm:ignitium` (`2.0x`) | `1.5x`–`2.0x` | Witherite, Cursium, and Ignitium require **lava**, use `addition` policy, and preserve unbreakable Ignitium/Cursium armor as smithable |
| **The Twilight Forest** | `twilightforest:ironwood` (`1.0x`), `twilightforest:knightmetal` (`1.35x`), `twilightforest:fiery` (`1.5x`) | `1.0x`–`1.5x` | `fiery` requires **lava only** (no ignition); `steeleaf` stays excluded |
| **Advanced Netherite** | `advancednetherite:netherite_iron`, `netherite_gold`, `netherite_emerald`, `netherite_diamond` | `1.75x` | All require **lava only**, use `shape` policy, and bundled compat upgrade recipes consume base equipment |
| **Ice and Fire** *(1.20.1)* | `forge:fire_dragonsteel`, `forge:ice_dragonsteel`, `forge:lightning_dragonsteel` (`c:*` defined for `1.21.1`) | `2.0x` | Require **lava**; `shape` policy |
| **Iron's Spells 'n Spellbooks** | `forge:mithril` (`1.5x`), `forge:pyrium` (`2.0x`) (`c:*` on `1.21.1`) | `1.5x`–`2.0x` | Pyrium requires **lava** and uses `addition` (reworks loot bases); cloth wizard robes stay at the crafting table |
| **Silent Gear** | `forge:azure_silver` (`1.15x`), `forge:crimson_iron` (`1.2x`), `forge:blaze_gold` (`1.25x`), `forge:azure_electrum` (`1.35x`), `forge:crimson_steel` (`1.4x`), `forge:tyrian_steel` (`1.75x`) (`c:*` on `1.21.1`) | `1.15x`–`1.75x` | `blaze_gold` and `tyrian_steel` require **lava**; modular Silent Gear equipment stays isolated while companion ingots melt and cast |
| **Simple Weapons add-ons** *(1.20.1)* | `simplecorinthium:corinthium` (`1.25x`), `forge:adamantite` (`1.6x`), `forge:pendorite` (`1.8x`) | `1.25x`–`1.8x` | `adamantite` and `pendorite` require **lava** |
| **Tinkers' Construct companion ingots** *(1.20.1)* | `forge:amethyst_bronze` (`1.1x`), `forge:pig_iron` (`1.15x`), `forge:slimesteel` (`1.2x`), `forge:knightslime` (`1.3x`), `forge:cinderslime` (`1.4x`), `forge:cobalt` (`1.4x`), `forge:soulsteel` (`1.5x`), `forge:queens_slime` (`1.5x`), `forge:hepatizon` (`1.6x`), `forge:manyullyn` (`1.75x`) | `1.1x`–`1.75x` | `queens_slime`, `hepatizon`, and `manyullyn` require **lava**; Tinkers' modular tools stay isolated while companion ingots melt and cast |
| **MCA Reborn** | `forge:rose_gold` (`c:rose_gold` on `1.21.1`) | `1.0x` | Custom display name and molten tint |
| **Epic Knights: Seven Kingdoms** | `forge:blacked_steel`, `forge:gilded_steel` (`c:*` on `1.21.1`) | `1.3x` | Custom display names and molten tints |

Any other metal registered under `forge:ingots/<metal>` (`1.20.1`) or `c:ingots/<metal>` (`1.21.1`) — except `["brick", "nether_brick", "steeleaf"]` in `autoMetalExclusions` by default — automatically creates a `forge:<metal>` (or `c:<metal>` on NeoForge `1.21.1`) material family when `autoDetectModdedMetals` is enabled.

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

## Equipment coverage matrix & nonmetal separation

To clarify how workshop tool tiers (`Stone`, `Iron`, `Diamond`, `Netherite` Tongs & Hammers) differ from meltable forge equipment across **Forge `1.20.1`** and **NeoForge `1.21.1`**:

| Material / Category | Forge `1.20.1` | NeoForge `1.21.1` | Disposition & Behavior |
| --- | --- | --- | --- |
| **Iron (`minecraft:iron`)** | Supported native (`10` vanilla items + modded) | Supported native (`10` vanilla items + modded) | Built-in family (`1.0x` melt) & explicit vanilla tool/weapon/armor/shears recipes (`immersive_smithing:smithing/iron_*`). |
| **Gold (`minecraft:gold`)** | Supported native (`9` vanilla items + modded) | Supported native (`9` vanilla items + modded) | Built-in family (`0.8x` melt) & explicit vanilla tool/weapon/armor recipes (`immersive_smithing:smithing/golden_*`). |
| **Netherite (`minecraft:netherite`)** | Supported native (`9` vanilla items + modded) | Supported native (`9` vanilla items + modded) | Built-in lava-only family (`1.5x` melt, no ignition). Forged **directly** from Netherite Ingots (`shape` policy, no diamond base or upgrade template); **Advanced Netherite** uses curated base-consuming upgrades. |
| **Copper (`minecraft:copper`)** | Built-in family; modded equipment auto/curated | Built-in family; modded equipment auto/curated | Vanilla `1.20.1` and `1.21.1` register **no vanilla copper tools or armor** (never fabricated). Copper melts/casts natively and automatically forges copper equipment supplied by mods (Spartan Weaponry/Shields, Ice & Fire metal copper armor on `1.20.1`, Epic Knights copper/bronze addons, Overgeared when unowned). |
| **Steel (`forge:steel` / `c:steel`)** | Built-in conditional family; modded equipment auto/curated | Built-in conditional family; modded equipment auto/curated | Activates whenever any mod populates `#forge:ingots/steel` (`1.20.1`) or `#c:ingots/steel` (`1.21.1`); covers Epic Knights, Spartan Weaponry, Simply Swords, Immersive Armors, etc., while yielding cleanly when Overgeared/TFC bridges own steel production. |
| **Other Modded Metals (`forge:ingots/*` / `c:ingots/*`)** | Built-in curated + automatic detection | Built-in curated + automatic detection | Pre-defined common metals (`tin`, `bronze`, `silver`, `electrum`, `lead`, `nickel`, `invar`, `constantan`, `platinum`, `aluminum`), curated mod metals (Botania, Cataclysm, Twilight Forest, ISB, Silent Gear ingots, Ice & Fire/Simple Weapons/Tinkers ingots on `1.20.1`), plus automatic family generation for any non-excluded ingot tag. |
| **Smithing Tongs & Hammers (`stone`, `iron`, `diamond`, `netherite`)** | Native crafting-table workshop tools | Native crafting-table workshop tools | Tagged `#immersive_smithing:non_smithable_equipment`; crafted at a normal crafting table so players can enter smithing without circular gating. |
| **Stone, Wood, Leather & Gemstone / Diamond Equipment** | Native nonmetal crafting (never molten) | Native nonmetal crafting (never molten) | Never treated as molten metal, melted in the Smith's Forge, reheated, or quenched; native crafting-table recipes remain active. |
