# Configuration

Immersive Smithing uses two TOML configuration files: a **server** file for all gameplay, recipe, integration, and quality rules, and a **client** file for presentation, camera, and accessibility options. Applies identically across Forge `1.20.1` and NeoForge `1.21.1` (use `c:*` metal family IDs instead of `forge:*` on `1.21.1`).

## File locations and shared vs world mode

| Config type | File path | Scope & reload timing |
| --- | --- | --- |
| **Server (World mode)** | `<world>/serverconfig/immersive_smithing-server.toml` | Default when `config/immersive_smithing-server.toml` does not exist at server start. Uses Forge/NeoForge's normal per-world config and `defaultconfigs/` template. Syncs to clients on login and reload. |
| **Server (Shared mode)** | `config/immersive_smithing-server.toml` | When this file exists at server start, it overrides per-world `serverconfig/` files across **every** world on the server/instance. Has no file watcher: apply edits with `/immersivesmithing reload`. In singleplayer, a broken shared file falls back loudly to World mode; dedicated servers refuse to start. |
| **Client** | `config/immersive_smithing-client.toml` | Presentation and accessibility only; never changes scoring or server rules. Applies immediately. |

> [!TIP]
> To apply one server configuration to every new world **without** locking existing worlds to shared mode, copy your configured `immersive_smithing-server.toml` into the instance's `defaultconfigs/` folder. To enforce one global server config across all worlds at once, place it in `config/immersive_smithing-server.toml`. Run `/immersivesmithing config` at any time to confirm which file is active.

After changing `[recipes]` or `[integrations]` options, run `/immersivesmithing reload` (or `/reload`) so `SmithingData` rebuilds recipes and syncs them to clients.

---

## Server config (`immersive_smithing-server.toml`)

### `[recipes]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `replaceMetalEquipmentRecipes` | `true` | `boolean` | Disable ordinary crafting recipes for metal equipment that can be smithed. |
| `allowVanillaCraftingAlongsideSmithing` | `false` | `boolean` | Keep original crafting recipes alongside smithing as an alternative. |
| `suppressSmithingTableUpgrades` | `true` | `boolean` | Also disable smithing-table upgrade recipes (such as Netherite upgrades) whose result can be smithed directly. |
| `autoDetectEquipment` | `true` | `boolean` | Generate smithing recipes by analyzing crafting recipes of weapons, tools, armor, and metal shields. |
| `autoDetectModdedMetals` | `true` | `boolean` | Automatically create `forge:<metal>` (`1.20.1`) / `c:<metal>` (`1.21.1`) material families from ingot tags not defined by a datapack. |
| `autoMetalExclusions` | `["brick", "nether_brick", "steeleaf"]` | `List<String>` | Ingot tag suffixes never turned into automatic material families. |
| `recipeBlacklist` | `[]` | `List<String>` | Native recipe IDs (e.g., `minecraft:iron_sword`) never converted or disabled by auto-detection. |
| `materialFamilyBlacklist` | `[]` | `List<String>` | Material family IDs (e.g., `forge:steel`) hidden from Immersive Smithing (cannot melt; its smithing recipes stay inactive). |
| `modBlacklist` | `[]` | `List<String>` | Item namespaces neither auto-detected nor disabled (explicit datapack/compat recipes still apply). |
| `autoDetectExclusions` | `[]` | `List<String>` | Item IDs or `#tags` skipped by auto-detection across crafting, upgrades, and chains (native recipes stay; items remain recyclable). |
| `smithingRecipeBlacklist` | `[]` | `List<String>` | Exact smithing recipe IDs (`immersive_smithing:smithing/...`, `compat/...`, `auto/...`, or datapack IDs) to turn off. Native recipes they would have replaced stay active. |
| `debugLogging` | `false` | `boolean` | Log every auto-detection decision at `INFO` level instead of `DEBUG`. |

### `[forge]`

| Option | Default | Range | Effect |
| --- | --- | --- | --- |
| `baseMeltTimeTicks` | `160` | `20`–`12000` | Base ticks to melt a batch before multiplying by the material family's `melt_time_multiplier`. |
| `forgeCapacityUnits` | `648` | `9`–`100000` | Maximum metal units a Smith's Forge holds (`648` = 72 ingots / 8 blocks). |
| `fuelConsumptionMultiplier` | `4.0` | `0.1`–`100.0` | How much faster than a vanilla furnace the forge consumes solid fuel. |
| `acceptAnyFurnaceFuel` | `false` | `boolean` | Accept any furnace fuel item, not only items in `#immersive_smithing:forge_fuels`. |
| `lavaBucketHeatTicks` | `4000` | `20`–`1000000` | Melting/heating ticks supplied by one Lava Bucket. |
| `maxLavaBuckets` | `4` | `1`–`64` | Maximum number of Lava Buckets a forge can store at once. |

### `[casting]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `enabled` | `true` | `boolean` | Offer the Cast panel inside the forge's Pattern Book. |
| `allowNuggets` | `true` | `boolean` | Allow casting nuggets (`1` unit) for families that have nugget items. |
| `preferredNamespaces` | `["minecraft"]` | `List<String>` | Namespace priority order when a metal family has multiple ingots/nuggets (`casting` in material JSON overrides this). |

### `[tools]`

| Option | Default | Range | Effect |
| --- | --- | --- | --- |
| `stoneBlowRecoveryTicks` | `12` | `4`–`40` | Ticks between accepted blows for Stone Smithing Hammer (`1.5x` on heavy blows). |
| `ironBlowRecoveryTicks` | `11` | `4`–`40` | Ticks between accepted blows for Iron Smithing Hammer. |
| `diamondBlowRecoveryTicks` | `10` | `4`–`40` | Ticks between accepted blows for Diamond Smithing Hammer. |
| `netheriteBlowRecoveryTicks` | `9` | `4`–`40` | Ticks between accepted blows for Netherite Smithing Hammer. |
| `stoneToolDurability` | `512` | `1`–`100000` | Max durability of Stone Tongs and Stone Hammer. |
| `ironToolDurability` | `1024` | `1`–`100000` | Max durability of Iron Tongs and Iron Hammer. |
| `diamondToolDurability` | `2048` | `1`–`100000` | Max durability of Diamond Tongs and Diamond Hammer. |
| `netheriteToolDurability` | `4096` | `1`–`100000` | Max durability of Netherite Tongs and Netherite Hammer. |

*Deprecated keys kept for existing TOML compatibility (no effect since 1.3.0; range `5`–`600`):* `stoneForgeTimeSeconds` (`30`), `ironForgeTimeSeconds` (`35`), `diamondForgeTimeSeconds` (`40`), `netheriteForgeTimeSeconds` (`45`), `stoneAnvilTimeSeconds` (`30`), `ironAnvilTimeSeconds` (`35`), `diamondAnvilTimeSeconds` (`40`), `netheriteAnvilTimeSeconds` (`45`).

### `[minigames]`

| Option | Default | Range | Effect |
| --- | --- | --- | --- |
| `maxStationDistance` | `6.0` | `2.0`–`32.0` | Maximum distance in blocks from a player's eyes to a station they are working at. |
| `maxAssistTimeMultiplier` | `1.5` | `1.0`–`3.0` | Ceiling on `ISmithingAssistSource` assistance shortening anvil hammer blow recovery (`1.0` disables assistance). |

*Deprecated keys kept for existing TOML compatibility (no effect since 1.3.0):* `readyDelayMs` (`1500`, `0`–`10000`), `timingToleranceMs` (`120`, `0`–`2000`), `maxLatencyCompensationMs` (`400`, `0`–`5000`).

### `[work]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `heatPreparationWeight` | `0.70` | `0.0`–`1.0` | Weight of Forge heat preparation in Forge Score (the remainder is quench control). |
| `coolingMultiplier` | `1.0` | `0.25`–`4.0` | Scales how fast hot pieces cool in air (frozen into each committed job). |
| `heatingMultiplier` | `1.0` | `0.25`–`4.0` | Scales how fast the forge heats billets and pieces on the reheat rest. |
| `leaseIdleSeconds` | `30` | `5`–`600` | Seconds of inactivity before a smith's station lease expires. |
| `jobPrioritySeconds` | `300` | `0`–`86400` | Seconds a committed billet belongs exclusively to its smith after last touch before anyone can finish or cancel it. |
| `overheatBurns` | `false` | `boolean` | When `true`, metal held at `>= 0.95` heat for 3 seconds burns and becomes **Faulty**. When `false`, overheating only builds scale. |

### `[quality]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `minimumDurabilityMultiplier` | `0.75` | `0.05`–`10.0` | Durability multiplier at Forge Score `0`. |
| `maximumDurabilityMultiplier` | `1.25` | `0.05`–`10.0` | Durability multiplier at Forge Score `100`. |
| `faultyDurabilityMultiplier` | `0.50` | `0.05`–`10.0` | Durability multiplier for **Faulty** items. |
| `minimumEfficacyMultiplier` | `0.85` | `0.05`–`10.0` | Efficacy multiplier at Anvil Score `0`. |
| `maximumEfficacyMultiplier` | `1.15` | `0.05`–`10.0` | Efficacy multiplier at Anvil Score `100`. |
| `faultyEfficacyMultiplier` | `0.70` | `0.05`–`10.0` | Efficacy multiplier for **Faulty** items. |
| `toolAttackEfficacyFactor` | `0.5` | `0.0`–`1.0` | Share of efficacy deviation applied to mining tools' attack damage (`1.0` = full deviation). |
| `scaleArmorToughness` | `true` | `boolean` | Also scale armor toughness by efficacy on armor pieces that already have toughness. |

### `[recycling]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `recyclingEfficiency` | `1.0` | `0.0`–`1.0` | Fraction of recognized metal recovered when melting down equipment. |
| `scaleRecyclingByDurability` | `true` | `boolean` | Scale recovered units of worn gear by remaining durability `(maxDamage - damage) / maxDamage`. |

### `[trough]`

| Option | Default | Range | Effect |
| --- | --- | --- | --- |
| `troughQuenchesPerBucket` | `4` | `1`–`64` | Number of quenches provided by one bucket (`1,000 mB`) of water. |
| `troughCapacityBuckets` | `2` | `1`–`16` | Maximum water storage of a Smith's Trough in buckets. |
| `quenchTimeMultiplier` | `1.0` | `0.25`–`4.0` | Scales every process profile's quench duration. |

### `[grindstone]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `enableSmithGrindstone` | `true` | `boolean` | Enable or disable refinement at the Smith's Grindstone. |
| `scorePerRefinement` | `5` | `1`–`100` | Score points gained per completed pass. |
| `baseLevelCost` | `1` | `0`–`100` | Base XP level cost at score `0`. |
| `scorePerExtraLevel` | `20` | `1`–`100` | Score increment that adds `+1` XP level to the pass cost. |
| `passTicks` | `40` | `10`–`400` | Ticks an edge must be held against the wheel to complete one pass. |

### `[villagers]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `enableVillagerTrades` | `true` | `boolean` | Enable Armorer, Toolsmith, and Weaponsmith trades for smithing tools, guide, and forged gear. |
| `allowFaultyVillagerItems` | `false` | `boolean` | Allow villager-sold forged gear to roll **Faulty**. |

### `[automation]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `enableAutomation` | `true` | `boolean` | Allow hoppers/pipes to insert items into the forge and fluid into the trough. |
| `forgeMetalFaces` | `["up", "east", "west"]` | `List<String>` | Relative faces of a north-facing forge accepting metal (`up`, `down`, `north`, `south`, `east`, `west`). |
| `forgeFuelFaces` | `["down", "south"]` | `List<String>` | Relative faces of a north-facing forge accepting solid fuel. |
| `troughFluidInput` | `true` | `boolean` | Allow pipes to pump water into the Smith's Trough. |

### `[guide]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `grantGuideBookAutomatically` | `true` | `boolean` | Grant the Smithing Guide once when a player first obtains tongs or a hammer. |

### `[integrations]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `spartanWeaponry` | `true` | `boolean` | Use bundled Spartan Weaponry & Spartan Fire recipes (`false` falls back to auto-detection). |
| `epicFight` | `true` | `boolean` | Enable bundled Epic Fight smithing recipes and bokken crafting recipe. |
| `epicKnights` | `true` | `boolean` | Enable curated Epic Knights ecosystem recipes, ranged efficacy, and visor pairs. |
| `epicKnightsDisabledAddons` | `[]` | `List<String>` | Specific Epic Knights addon mod IDs (e.g., `"slavicarmory"`) to leave native while others stay integrated. |
| `epicKnightsRangedEfficacy` | `true` | `boolean` | Apply smithing efficacy once on supported Epic Knights firearm/projectile launches. |
| `epicKnightsHelmetPairs` | *(54 default pairs)* | `List<String>` | Server-authorized Swappable Helms `item_A-item_B` visor swap pairs. |
| `terraFirmaCraft` | `false` | `boolean` | Leave TerraFirmaCraft / Epic Knights of TerraFirma untouched when `false`; `true` allows auto-detection (overridden if bridge mods are loaded). |
| `overgeared` | `true` | `boolean` | Coordinate heated metals, active Overgeared forging/casting ownership, quality, and repair with Overgeared and its add-ons. |
| `mazusFurnaces` | `true` | `boolean` | Coordinate Bloomery progression, `>= 900 C` fuel minimums, raw-ore gating, and kiln/bloomery bridge recipes with Mazu's Furnaces. |
| `simpleWeapons` | `true` | `boolean` | Enable built-in smithing compatibility for Simple Weapons for Better Combat (`1.20.1`). |
| `advancedNetherite` | `true` | `boolean` | Enable built-in metal families, upgrade routes, and quality support for Advanced Netherite. |
| `twilightForest` | `true` | `boolean` | Enable built-in metal families (`ironwood`, `knightmetal`, `fiery`) and compat recipes for The Twilight Forest (`steeleaf` stays excluded). |
| `iceAndFire` | `true` | `boolean` | Enable built-in metal families (dragonsteel) and equipment recipes for Ice and Fire (`1.20.1`). |
| `cataclysm` | `true` | `boolean` | Enable built-in metal families, upgrades, and boss-weapon quality support for L_Ender's Cataclysm. |
| `botania` | `true` | `boolean` | Enable built-in metal families, upgrade state preservation (`phantomInk`, `AncientWill*`, `ironsbotany_mana`), and equipment/quality compatibility for Botania and Iron's Botany. |
| `ironsSpellbooks` | `true` | `boolean` | Enable spell data preservation and equipment/upgrade compatibility for Iron's Spells 'n Spellbooks. |
| `silentGear` | `true` | `boolean` | Isolate modular Silent Gear tools/parts from smithing quality & recycling while keeping companion ingots meltable. |
| `tetra` | `true` | `boolean` | Isolate modular Tetra tools from smithing quality & recycling while keeping companion ingots meltable (`1.20.1`). |
| `tinkersConstruct` | `true` | `boolean` | Isolate Tinkers' Construct tools from smithing quality & recycling while keeping alloy ingots meltable (`1.20.1`). |
| `simplySwords` | `true` | `boolean` | Integrate Simply Swords weapons (auto-detection + quality on runic/unique weapons). |
| `fireVanillaCraftEvent` | `true` | `boolean` | Also fire vanilla `PlayerEvent.ItemCraftedEvent` upon smithing completion (`ItemSmithedEvent` always fires). |
| `inheritQualityOnCraft` | `true` | `boolean` | Carry quality and Maker's Mark when a crafting recipe transforms one graded piece (dyeing, remakes). |

### `[lootQuality]`

| Option | Default | Type / Values | Effect |
| --- | --- | --- | --- |
| `mode` | `STANDARD` | `OFF`, `STANDARD`, `RANDOM` | `OFF`: ungraded; `STANDARD`: loot scores clamped to `35`–`69`; `RANDOM`: villager distribution (Masterwork possible). |
| `excludedLootTables` | `[]` | `List<String>` | Loot table IDs (`ns:path`) or namespaces excluded from loot quality grading. |

### `[signing]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `enableSigning` | `true` | `boolean` | Enable Maker's Mark engraving at the Smith's Anvil. |
| `openAfterQuench` | `false` | `boolean` | Automatically open the Maker's Mark screen immediately upon collecting a newly forged piece. |
| `allowResigning` | `true` | `boolean` | Allow the original smith to edit an already signed title/inscription. |
| `maxTitleLength` | `32` | `1`–`64` | Maximum title length in characters. |
| `maxInscriptionLines` | `3` | `0`–`6` | Maximum inscription lines (`0` disables inscription lines). |
| `maxInscriptionLineLength` | `48` | `8`–`128` | Maximum character length per inscription line. |

---

## Client config (`immersive_smithing-client.toml`)

### `[tooltips]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `showNumericQualityScores` | `false` | `boolean` | Show raw `0-100` scores in Shift-expanded item quality tooltips. |

### `[camera]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `mode` | `CINEMATIC` | `CINEMATIC`, `WORLD` | `CINEMATIC` glides into a framed close-up at stations; `WORLD` keeps first-person view (`SHOULDER` from 1.3.0 is treated as `CINEMATIC`). |
| `transitionSpeed` | `1.0` | `0.0`–`3.0` | Multiplier for camera flight speed (`0.0` cuts instantly). |
| `side` | `RIGHT` | `RIGHT`, `LEFT` | Preferred side for the Work View camera and HUD panel (`LEFT` mirrors for left-handed layout). |
| `framing` | `STANDARD` | `STANDARD`, `LOWER` | Framing preset for Cinematic work views (`STANDARD` uses the default overhead workshop angle; `LOWER` lowers the camera closer to eye level while keeping clear sight of the work and front reheat rest). |
| `fov` | `55` | `30`–`90` | Work View field of view in degrees (never overwrites Minecraft's saved FOV). |

### `[accessibility]`

| Option | Default | Type / Range | Effect |
| --- | --- | --- | --- |
| `reducedScreenShake` | `false` | `boolean` | Disables camera impact shake on hammer blows. |
| `reducedFlashes` | `false` | `boolean` | Reduces bright flash & spark particles on stations. |
| `particleAmount` | `NORMAL` | `NORMAL`, `REDUCED`, `MINIMAL` | Scales particle emission density (`REDUCED` halves, `MINIMAL` at most 1). |
| `highContrastMinigames` | `false` | `boolean` | High-contrast chalk outlines and solid heat bars. |
| `largeMinigameTargets` | `false` | `boolean` | Larger cursor and thicker target outlines (server hitboxes unchanged). |
| `colorblindSafeTargets` | `false` | `boolean` | Blue/orange palette for heat bands and guides instead of green/red. |
| `timingCueSounds` | `true` | `boolean` | Play cue sounds when a billet is ready to draw, a piece turns cold, or a quench completes. |
| `soundCueVolume` | `0.8` | `0.0`–`1.0` | Volume of timing cue sounds. |
| `feedbackLabelMs` | `2500` | `500`–`10000` | Duration in milliseconds that in-world feedback labels stay visible beside the workpiece. |
| `reducedMotion` | `false` | `boolean` | Instant camera cuts, no camera shake, and reduced tool/station/body motion. |
| `showWorkGuides` | `true` | `boolean` | Show chalk target guides, socket cues, and hovered part outlines. |
| `expandedStatus` | `false` | `boolean` | Show numeric heat `%`, per-operation progress `%`, and marked indicators in the Work View HUD. |
| `holdToAct` | `true` | `boolean` | When `true`, hold button to stay submerged/grinding; when `false`, click once to start and again to stop. |
| `effectSoundVolume` | `1.0` | `0.0`–`1.0` | Volume of station action sounds (blows, bellows, hiss, scrape). |
| `stationNotices` | `true` | `boolean` | Stack station notices above the hotbar (`false` falls back to vanilla action bar). |
| `noticeSeconds` | `8` | `2`–`60` | Lifetime in seconds of stacked station notices. |

### `[presentation]`

| Option | Default | Values | Effect |
| --- | --- | --- | --- |
| `workAnimations` | `FULL` | `FULL`, `REDUCED`, `DISABLED` | Controls playerAnimator smith body animations (yours and visible remote smiths). |
| `stationMotion` | `FULL` | `FULL`, `REDUCED` | Controls GeckoLib bellows, grinding wheel, tongs, and hammer motion range. |
| `tutorialMotion` | `NORMAL` | `NORMAL`, `REDUCED` | Reduces camera pans and turns inside Ponder demonstrations. |

### `[patternBook]`

| Option | Default | Type | Effect |
| --- | --- | --- | --- |
| `favorites` | `[]` | `List<String>` | Recipe IDs starred in the Pattern Book (updated automatically by the UI). |
| `lastPattern` | `""` | `String` | Recipe ID used by the *Repeat last* button (updated automatically). |
