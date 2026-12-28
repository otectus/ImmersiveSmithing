# FAQ and troubleshooting

## Getting started and crafting

**Why can't I craft an iron sword, pickaxe, or armor at a crafting table?**
By default (`replaceMetalEquipmentRecipes = true`), crafting-table and smithing-table recipes for metal weapons, tools, armor, and metal shields that Immersive Smithing covers are disabled so equipment must be forged. Server admins can allow both side-by-side by setting `recipes.allowVanillaCraftingAlongsideSmithing = true` and running `/immersivesmithing reload`.

**Why can't I melt stone, diamonds, or gems in the Smith's Forge, and why do Stone/Diamond Smithing Tongs exist?**
Stone and Diamond Smithing Tongs and Hammers are **workshop tools** crafted at a normal crafting table (giving longer tool durability and slightly quicker hammer recovery), not molten metals. Only true metals (Iron, Gold, Copper, Netherite, Steel, and modded `forge:ingots/*` / `c:ingots/*` metals) melt in the Smith's Forge; vanilla has no copper or steel equipment of its own unless a compatible mod supplies those items, and stone, wood, leather, and diamond/gemstone equipment keeps its native crafting-table recipes.

**How do I get the Smithing Guide?**
You receive it automatically the first time you obtain Smithing Tongs or a Smithing Hammer (*The Trade* advancement). You can also craft one from **Book + Coal/Charcoal** or buy one from a Toolsmith or Armorer villager.

**Can I still use a vanilla Anvil?**
Yes. The **Smith's Anvil** is only for forging, fitting components, and engraving Maker's Marks. Your ordinary Minecraft Anvil still handles repairs, renaming, and combining enchanted books (and preserves all quality scores and Maker's Marks — stored in the item's `immersive_smithing` NBT tag on Forge `1.20.1` or typed `ModDataComponents` such as `immersive_smithing:quality` and `immersive_smithing:makers_mark` on NeoForge `1.21.1`).

## Forge, fuels, reheating rest, and tongs

**Why does the forge say the reheat rest is already occupied, or where did my cooling workpiece go?**
The Smith's Forge has **two separate workpiece spots**:
- **Billet tray (top front):** Holds an undrawn freshly committed billet.
- **Reheat rest (lower front mouth bar):** Holds one partially shaped workpiece brought back from the anvil to reheat, with its tang protruding visibly past the front rim.
Look at the forge in World or Cinematic view (or Jade): the HUD and target label name the exact piece on the lower front rest (`Reheat rest: <Item>`) and its 3-zone heat bars. Use **empty Smithing Tongs** on the lower front rest to take that piece out first. While a piece is reheating on the rest, clicking the top billet tray with empty tongs will **not** auto-commit a second billet from a pinned recipe.

**How do I empty or set aside a workpiece held in Smithing Tongs?**
Hold the loaded Smithing Tongs and **sneak-right-click in the air**. The workpiece moves safely into your inventory as a single **`Hot Workpiece`** item with all its heat, shaping progress, and process ID intact, while preserving your tongs' durability and enchantments (if your inventory is completely full, unloading refuses cleanly rather than dropping or losing the piece). Right-click in the air with **empty Smithing Tongs** to grip a `Hot Workpiece` back into the tongs.

**How does melting down / recycling gear calculate metal recovery?**
By default (`1.3.3+`), `recycling.scaleRecyclingByDurability = true` scales recovered units by remaining durability using `floor(fullUnits * ((maxDamage - damage) / maxDamage) * recyclingEfficiency + 1e-9)`. Undamaged gear recovers `100%` (at `recyclingEfficiency = 1.0`), damaged gear scales down proportionally, and items whose recovery rounds down to `0` cannot melt. Server admins can set `scaleRecyclingByDurability = false` to recover full units regardless of wear.

**Netherite (or Dragonsteel / Ignitium / Pyrium / Fiery / Advanced Netherite) won't melt with coal!**
High-tier metals require `immersive_smithing:netherite_fuels` (**Lava Buckets**). Right-click the forge with a Lava Bucket (no Flint and Steel needed); one bucket provides `4,000` melt/heat ticks and up to 4 buckets can be stored at once.

**How do I empty metal or fuel out of a forge?**
- **Unmelted metal:** While the forge is unlit and has no active lava, sneak-right-click the upper half with an empty hand to extract the last deposit.
- **Unburned solid fuel / lava:** Sneak-right-click the lower half with an empty hand for solid fuel (while unlit), or right-click the lower half with an empty Bucket to scoop out a full bucket of lava.
- **Already molten metal:** Cast it back into ingots (`9` units) or nuggets (`1` unit) from the **Cast** panel at the top of the forge's Pattern Book.

**Why won't my forge break in Survival?**
In Survival, a Smith's Forge holding molten metal, a committed billet job, or an active pattern-book lock cannot be broken until emptied or finished (`empty_forge_before_breaking`). Cast or forge the remaining metal first. If a permitted removal breaks a forge holding a piece on its reheat rest, that piece drops once as a `Hot Workpiece` item with all progress preserved.

**My billet heated unevenly or won't draw!**
A billet has three thermal zones along its length. Click/act on the billet to rotate it across the three tray positions so the coolest end sits over the hottest coals, and pump the bellows until all three zones reach at least the **Workable** band (`>= 45%`, ideally **Ideal** `58%-72%`).

**How do I cancel a committed billet?**
Before drawing the billet with tongs, sneak-right-click the billet tray twice within 3 seconds with an empty hand. Your reserved metal stays in the forge and all escrowed components (sticks, leather, base equipment) return to you.

**Why did clicking with an iron ingot, heated ingot, or raw ore get refused?**
- **Clicked the Smith's Anvil with an ingot:** Only drawn **hot workpieces** (in Smithing Tongs) go on the anvil — melt ingots in the rear basin of a **Smith's Forge** first.
- **Clicked the Forge with Raw Iron / raw ore:** With **Mazu's Furnaces** or **Overgeared** active (or when raw ore melting is excluded), smelt raw ore in a furnace or bloomery before melting the resulting ingot in the Smith's Forge.
- **"Managed by `<Mod>` and cannot be melted in the Smith's Forge":** An external progression bridge (such as *Overgeared x Epic Knights* or *TerraFirmaCraft*) owns that metal family's crafting pipeline. Run `/immersivesmithing material <item>` as an operator to check the active rule.

## Anvil, Trough, Grindstone, and Maker's Mark

**My hammer swings do nothing or say "Too cold" / "Wrong face" / "Work X first"!**
- **Too cold:** Any zone cooling below `45%` refuses hammer blows. Pick up the piece with empty tongs and place it on the forge's **lower front reheat rest** until glowing again — all progress stays intact.
- **Wrong face:** Finishing steps are usually on the **back** face. Press **`R`** (or right-click with your hammer) to turn the piece over.
- **Work X first:** Some operations have prerequisites (`after`, e.g., draw the blade before shaping the tip or dressing the edge). Follow the highlighted **Next** step on the HUD.

**My station broke and dropped a glowing "Hot Workpiece" item!**
If a station holding a workpiece is broken, it drops a `Hot Workpiece` item with all saved progress. Put **empty Smithing Tongs** in your hand and right-click in the air to pick it up from your inventory, or right-click a Smith's Anvil directly while holding the `Hot Workpiece`.

**Why didn't my item's maximum durability number increase after Grindstone refinement, and how does it work with Durability Rarity?**
Immersive Smithing tracks **two independent `0–100` scores**: **Durability** (Forge Score, `75%–125%` effective lifespan) and **Efficacy** (Anvil Score, `85%–115%` attack/mining/armor performance), whose average sets the label (**Crude**, **Standard** `35–69`, **Fine** `70–89`, **Masterwork** `90–100`).
- **Nominal max durability stays unchanged:** Instead of rewriting `maxDamage`, Forge Score scales incoming wear per hit via fractional durability carry so the item wears slower while remaining compatible with Unbreaking, Mending, and modded durability bars. Refinement also never repairs existing damage. Hold **`Shift`** on the item (or inspect the Grindstone HUD/Jade quote) to see the exact `X% → Y%` effective lifespan change.
- **Durability Rarity coexistence:** When **Durability Rarity** (`durabilityrarity`) is installed alongside Immersive Smithing, both systems coexist independently: Durability Rarity sets the item's rarity tier and maximum durability cap, while Immersive Smithing scales wear per hit and efficacy. Grindstone passes and structural forge upgrades preserve existing Durability Rarity tags (`rarity_class` and rescaled `rarity_max_durability`) without triggering random rarity rerolls.

**Can I repair or refine a Faulty item?**
You can repair a **Faulty** item normally on a vanilla anvil, but it **cannot** be refined on a Smith's Grindstone or signed with a Maker's Mark, and its durability/efficacy stay penalized (`50%` / `70%`). Melt it back down in a Smith's Forge to recover its metal and forge a new piece. *(Note: Faulty items only happen when `work.overheatBurns = true` — which is `false` by default — or from legacy/world config settings.)*

**Why won't the Smith's Grindstone take XP or improve my item?**
- Make sure `grindstone.enableSmithGrindstone = true` on the server.
- Check that the item is either forgeable or tagged `#immersive_smithing:quality_eligible`, is not **Faulty**, and that the selected aspect (**durability** vs **efficacy**) is below `100`.
- You must **hold** the edge against the wheel for the full pass (`2.0` seconds by default); letting go early cancels cleanly and costs zero XP.

**How do I engrave a title and inscription on my gear?**
Hold the finished item you forged and **sneak-right-click a Smith's Anvil** to open the Maker's Mark screen. Only the original smith listed under *Crafted by* can sign it.

## Work Views and Controls

**A station keybinding conflicts with another mod!**
Station part-selection, flip (`R`), heavy-blow (`Left Alt`), and help (`H`) bindings only activate while inside a Work View or looking directly at a smithing station. The default **Work at station** key (`key.immersive_smithing.focus`) is **`Y`**; you can rebind any key under **Controls -> Key Binds -> Immersive Smithing**, or right-click stations directly in **Cinematic** mode.

**Cinematic view feels too high overhead, or says "No room for view" / "Camera unavailable"!**
- **Lower camera framing:** Set `camera.framing = "LOWER"` in `config/immersive_smithing-client.toml` for a lower, closer eye-level angle that still keeps the work and front reheat rest in clear sight.
- **No room for view:** The workshop ceiling or walls block the camera even after pulling closer to `30%` distance. Clear `1–2` blocks of air above/in front of the station, or switch to **World** mode.
- **Camera unavailable:** Another camera-overriding mod intercepted `Camera.setup`. Immersive Smithing automatically disables Cinematic flights for the rest of your session so you can keep working cleanly in **World** view.

**How do I turn off the flying station camera permanently?**
Set `camera.mode = "WORLD"` in `config/immersive_smithing-client.toml` (or bind and press **Cycle work view** in Controls). World mode uses identical server rules and reaches the exact same quality scores.

## Modded items, servers, and upgrading

**A modded weapon, metal, or armor piece isn't appearing in the forge!**
Check:
1. Does the item have a metal repair material (`Item#isValidRepairItem`), or is it made mostly of non-metal (diamond, wood, leather, bone)? Also verify that custom modded metals populate `forge:ingots/<metal>` on Forge `1.20.1` (creating `forge:<metal>`) or `c:ingots/<metal>` on NeoForge `1.21.1` (creating `c:<metal>`), and aren't in `autoMetalExclusions` (default `["brick", "nether_brick", "steeleaf"]`).
2. Is it in a blacklist (`modBlacklist`, `recipeBlacklist`, `autoDetectExclusions`, `smithingRecipeBlacklist`, `#immersive_smithing:non_smithable_equipment`) or disabled integration toggle?
3. If **Overgeared**, **TerraFirmaCraft**, or **TerraFirmaGreg** bridge mods are loaded, they intentionally own production for their covered namespaces.
4. Run `/immersivesmithing recipe <item>` or `/immersivesmithing report` as an operator to see the exact decision and reason.

**Why does another mod's Patchouli guidebook (such as Botania's *Lexica Botanica*) show a Smith's Forge summary card instead of a crafting grid?**
Since `1.3.6`, whenever Immersive Smithing replaces a `minecraft:crafting` or `minecraft:smithing` recipe with an active Smith's Forge recipe, third-party Patchouli books automatically render an inline Smith's Forge summary card showing the metal cost and auxiliary component tooltips (instead of a blank missing-recipe page) while keeping book search and item lookup working.

**I edited `world/serverconfig/immersive_smithing-server.toml`, why didn't my changes apply?**
Check if `config/immersive_smithing-server.toml` exists. When that shared file exists at server start, it overrides per-world `serverconfig/` files across all worlds! Run `/immersivesmithing config` to see which file is active, and run `/immersivesmithing reload` after editing it.

**Minecraft crashes at startup when loading both Epic Knights: Addon and Epic Knights: Ice and Fire!**
That is an upstream conflict between those two add-ons (both write `config/epicknightsaddon/*.json5` and collide on restart). Install one or the other, or clear `config/epicknightsaddon/` between launches if testing.

**Multiplayer refuses connection with a protocol mismatch, or how should I upgrade an existing world?**
Protocol version is **`9`**. Always back up your world before updating mods, and update both client and server together to matching **Immersive Smithing `1.3.6`** builds (plus matching **Patchouli** and **GeckoLib 4**: `1.20.1-85-FORGE` + `4.8.4` on Forge `1.20.1`, or `1.21.1-93-NEOFORGE` + `4.8.3` on NeoForge `1.21.1`). All `1.2.x` and `1.3.x` workpieces, stations, and unreadable legacy tags migrate forward automatically without deleting operator or player items.

## Reporting a problem

When opening an issue on GitHub, include:
1. Minecraft (`1.20.1` Forge `47.4.23` or `1.21.1` NeoForge `21.1.268`), loader, and Immersive Smithing (`1.3.6`) versions.
2. Output of `/immersivesmithing config` (and `/immersivesmithing material <item>` for metal recognition issues).
3. For recipe/mod compatibility bugs: output of `/immersivesmithing recipe <item>`, `logs/immersive_smithing_report.txt` (from `/immersivesmithing report`), and `logs/immersive_smithing_catalog_<modid>.json` (from `/immersivesmithing catalog <modid>`).
4. Relevant `logs/latest.log` and your mod list.
