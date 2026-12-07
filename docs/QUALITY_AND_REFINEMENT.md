# Quality, repair, and Maker's Mark

Every forged piece carries two independent scores from **`0` to `100`**, plus an overall grade label and an optional Maker's Mark.

## Quality scores and multipliers

- **Forge Score** controls **Durability**: comes from heat preparation when the billet was drawn (`70%` weight by default, minus `scale / 4` from unremoved overheat scale) plus quench control (`30%` weight).
- **Anvil Score** controls **Efficacy**: the weighted average quality across every operation shaped on the anvil, minus up to `30%` per operation for leftover hammer marks.

Scores translate linearly across the configured multiplier bounds, with **`50`** acting as the exact vanilla baseline (`100%`):

| Aspect | Score `0` (Min) | Score `50` (Baseline) | Score `100` (Max) | Faulty (`work.overheatBurns`) |
| --- | --- | --- | --- | --- |
| **Durability multiplier** (Forge Score) | `75%` (`0.75x`) | `100%` (`1.00x`) | `125%` (`1.25x`) | `50%` (`0.50x`) |
| **Efficacy multiplier** (Anvil Score) | `85%` (`0.85x`) | `100%` (`1.00x`) | `115%` (`1.15x`) | `70%` (`0.70x`) |

### Overall quality grades

The average of Forge Score and Anvil Score sets the piece's grade label (unless marked **Faulty**):

| Grade | Average score | Tooltip color | Notes |
| --- | --- | --- | --- |
| **Faulty** | *(failure state)* | Dark Red | Triggered if `work.overheatBurns = true` and metal stays `>= 95%` heat for 3 seconds. Cannot be refined or signed; melt down to recover metal. |
| **Crude** | `0` – `34` | Gray | Below-baseline durability and/or stats |
| **Standard** | `35` – `69` | White | Baseline range (`50` is exact vanilla stats); also the default ceiling for chest loot |
| **Fine** | `70` – `89` | Aqua | Player-crafted or villager-sold craftsmanship |
| **Masterwork** | `90` – `100` | Gold | Top-tier craftsmanship |

Hold **`Shift`** over any graded item to inspect separate Durability and Efficacy percentage lines. Enabling `tooltips.showNumericQualityScores = true` in the client config also displays exact `0-100` numbers next to each grade.

### How efficacy applies to different gear

- **Melee weapons:** Scales total displayed attack damage (`(item_bonus + 1.0) * (efficacy - 1.0)`) via attribute modifiers, so off-hand/main-hand swaps and ability-scaling mods (Epic Fight, Simply Swords) apply it cleanly once.
- **Mining tools (Pickaxe, Axe, Shovel, Hoe):** Multiplies block break speed by `100%` of efficacy deviation (`BreakSpeed`), and scales attack damage by `50%` of efficacy deviation (`toolAttackEfficacyFactor = 0.5`).
- **Armor:** Scales armor defense points and, when `scaleArmorToughness = true` and the piece already has toughness, scales armor toughness proportionally.
- **Bows, crossbows, and thrown weapons:** Arrows and bolts inherit the efficacy of the bow or crossbow that fired them; thrown weapons (such as Spartan Weaponry javelins/throwing knives or Epic Knights javelins) retain their efficacy in flight and upon pickup.
- **Shields & horse armor:** Shields retain vanilla blocking/cooldown rules (`Durability` score still extends shield lifespan, while `Efficacy` is neutral). Horse armor keeps its native protection.
- **Durability conversion:** Instead of altering `maxDamage`, incoming durability loss is scaled by `1 / durabilityMultiplier` using deterministic fractional carry (`DurabilityCarry` NBT), so Unbreaking, Mending, and modded durability bars keep working cleanly.

## Sharpening and refinement (Smith's Grindstone)

The **Smith's Grindstone** lets you polish finished gear after smithing using XP levels:

- **What can be refined:** Anything with a smithing recipe plus `#immersive_smithing:quality_eligible` equipment (such as Simply Swords' runic/unique weapons and Epic Knights' gilded armor/relics). **Faulty** pieces cannot be refined.
- **Neutral start:** Eligible gear that currently has no grade (such as a weapon crafted before installing the mod, or found in an excluded loot table) starts from **Standard** (`50` Forge / `50` Anvil). That grade is only written to the item when you finish a paid pass — checking prices does nothing.
- **Gain per pass:** `+5` points to either **Forge Score (Durability)** or **Anvil Score (Efficacy)** per `40`-tick (`2.0s`) pass, up to `100`.
- **XP level cost formula:** `baseLevelCost + floor(current_score / scorePerExtraLevel)`, which with default settings (`1` and `20`) costs:

| Current score | XP levels per pass (`+5` points) |
| --- | --- |
| `0` – `19` | `1` level |
| `20` – `39` | `2` levels |
| `40` – `59` | `3` levels |
| `60` – `79` | `4` levels |
| `80` – `99` | `5` levels |

Enchantments, Maker's Mark, title, and inscription are completely preserved during refinement.

## Repairing, remaking, and enchanting

- **Vanilla Anvil (repair & rename):** Repairing forged gear with raw material or combining two pieces on a vanilla anvil keeps the target item's quality scores, Maker's Mark, title, inscription, and fractional durability carry.
- **Vanilla Grindstone (disenchant):** Removes enchantments and combines two damaged items as in vanilla Minecraft; it does **not** raise smithing quality (use the **Smith's Grindstone** for refinement).
- **Crafting-table remakes vs combination repairs:**
  - When a crafting recipe takes **one** graded item and transforms it (dyeing armor, converting a sword into a spear, or upgrading a dragonbone weapon), `inheritQualityOnCraft` preserves the item's quality scores, Maker's Mark, title, inscription, and recycling metadata — visible right in the crafting preview.
  - When a crafting recipe combines **two** graded items (such as a standard crafting-grid repair), quality is cleared back to ungraded while preserving known metal recycling provenance.
- **Smithing Table & Armor Trims:** Applying vanilla **Armor Trims** or native smithing-table upgrades/rerolls preserves all existing quality NBT and Maker's Mark data.

## The Maker's Mark

Every finished piece automatically records the forging player's name and UUID (`Crafted by <Player>` in the tooltip).

- **Engraving:** Hold your finished piece and **sneak-right-click a Smith's Anvil** to open the **Maker's Mark** screen (or enable `signing.openAfterQuench = true` in server config to open automatically upon collection).
- **Title & Inscription:** Set a custom non-italic title colored by the piece's quality grade (up to `32` characters by default) and up to `3` italic inscription lines (up to `48` characters each). Color codes (`§`) and control characters are stripped server-side.
- **Rules:** Only the smith who forged the piece can sign or edit its inscription (controlled by `allowResigning = true`). **Faulty** pieces can never be signed.
- **Persistence:** Maker's Mark, title, and inscription survive vanilla anvil repairs, enchanting, armor trims, dyeing, and cosmetic transformations. Only melting the item down or performing a new structural forge upgrade (which assigns the new smith and resets the signature) overwrites them.

## Loot quality and villager trades

- **Chest & treasure loot:** Eligible gear generated in loot tables receives quality via the `immersive_smithing:forged_loot` global loot modifier. By default (`lootQuality.mode = STANDARD`), loot scores stay between **`35` and `69`**, ensuring **Fine** and **Masterwork** gear are always crafted by a smith (or bought/refined). Servers can switch this to `RANDOM` or `OFF`. Mob-held equipment drops bypass loot tables and remain ungraded.
- **Villager trades:** Toolsmiths, Weaponsmiths, and Armorers sell Smithing Tongs, Hammers, extra Smithing Guides, and pre-forged iron (plus Ice and Fire silver / Cataclysm black steel when loaded) equipment at random Gaussian quality (centered around `66`, mostly Standard/Fine, ~2% Masterwork, never Faulty by default).

## Melting down and recycling

Recognized metal equipment — including **Faulty**, heavily damaged, or enchanted gear — can be dropped back into the upper basin of a **Smith's Forge** to melt down into molten units (`100%` recovery by default via `recyclingEfficiency = 1.0`).

- Melting strips all enchantments, quality scores, custom names, and Maker's Marks.
- Every quenched piece records its actual paid primary metal (`RecyclingFamily` and `RecyclingUnits`), ensuring discounted or reworked gear never refunds more metal than went into it.
- Unique relics (such as Simply Swords uniques and Epic Knights of the Seven Kingdoms relics) are tagged `#immersive_smithing:non_recyclable` and cannot be melted.
