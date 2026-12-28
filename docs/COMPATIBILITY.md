# Compatibility

Immersive Smithing `1.3.6` targets **Forge `1.20.1`** and **NeoForge `1.21.1`**. All third-party mod integrations are optional, data-driven, server-authoritative, and toggleable under `[integrations]` in `immersive_smithing-server.toml`.

## Supported loaders & dependencies

| Mod / Library | Forge `1.20.1` (Java 17) | NeoForge `1.21.1` (Java 21) | Side | Required | Role |
| --- | --- | --- | --- | --- | --- |
| **Minecraft** | `1.20.1` | `1.21.1` | Both | Yes | — |
| **Loader** | Forge `47.4.23` (`[47,)`) | NeoForge `21.1.268` (`[21.1.150,21.2)`) | Both | Yes | — |
| **Patchouli** | `1.20.1-85-FORGE` | `1.21.1-93-NEOFORGE` | Both | Yes | Live Smithing Guide book |
| **GeckoLib 4** | `4.8.4` (`[4.8.4,4.9)`) | `4.8.3` (`[4.8.3,5.0)`) | Both | Yes | 3D tools, forge bellows, and grindstone wheel rigs |
| **JEI** | `15.20.0.135` (`[15.0,)`) | `19.44.0.403` | Client (or Both) | Optional | `Smithing` category, hides replaced recipes, Work View `R`/`U` lookups |
| **Jade** | `11.13` | `15.0.5` | Both | Optional | Live station tooltips and per-player Grindstone XP quotes |
| **Ponder** | `1.0.91` (`[1.0.91,1.1)`) + Flywheel `1.0.5` | `1.0.69` (`[1.0.0,2.0)`) + Flywheel `1.0.7` | Client | Optional | Ships inside Create (`1.20.1`); unlocks **41** animated guide demonstrations |
| **playerAnimator** | `1.0.2-rc1+1.20` (`[1.0.2-rc1,1.0.3)`) | `2.0.4+1.21.1` (`[2.0.0,3.0)`) | Client | Optional | Full-body two-handed animations at stations |
| **Apotheosis** | Any | Any | Both | Optional | Loads after Apotheosis so affix loot receives standard loot quality; structural upgrades preserve affixes and sockets |

## Multiplayer, sync, and protection mods

- **Protocol version `9`:** Client and server versions and network protocol (`9`) must match exactly.
- **Server authority & sync:** Clients send player input intents only (`WorkActionPacket`, `FOCUS`, `RELEASE`). On login and on every `/reload` or `/immersivesmithing reload`, the server rebuilds `SmithingData`, syncs recipes, sends the active server TOML via `ConfigSyncPacket` (even when running in Shared `config/` mode), and sends `KnowledgePacket` for the Smithing Guide.
- **Tag conventions:** Forge `1.20.1` uses `forge:ingots/<metal>` / `forge:<metal>` material families and `recipes/` + `tags/items/`; NeoForge `1.21.1` uses `c:ingots/<metal>` / `c:<metal>` families and `recipe/` + `tags/item/`.
- **Claim & protection mods:** Taking any station lease runs `player.mayInteract` and the loader's right-click block event at the station block, so claim mods, spawn protection, and Adventure Mode govern who can open or work a station.

## Per-mod ownership matrix

Where multiple smithing, metallurgy, or combat mods overlap, Immersive Smithing resolves authority per recipe and per item stack:

| Mod / Ecosystem | Material Stock | Manufacturing Stage | Quality & Stats | Recycling |
| --- | --- | --- | --- | --- |
| **Overgeared + Add-ons** | Cold ingots/nuggets usable in Forge (`heat` / parts blocked) | Owned by Overgeared for any item/recipe Overgeared claims | Native Overgeared quality/polish only (no double multipliers) | Overgeared-owned gear yields natively or via Overgeared routes |
| **Mazu's Furnaces (+ Compat)** | Cold metal + verified preheated Overgeared ingots | Mazu kilns/bloomeries/Nether Forge smelt ore & alloys; Immersive Smithing shapes & quenches | Standard Immersive Smithing (or Overgeared if Overgeared owns output) | Durability-scaled `(maxDamage - damage) / maxDamage`; bounded by invested units |
| **Simple Weapons (`1.20.1` only)** | Companion metals (`simplecorinthium`, `oreganized`, `enlightened_end`, `twilightforest`) + vanilla | Forged via bundled compat recipes (`katar`/`crowbill` shapes); `deeperdarker` (`warden`) & wood/stone/flint stay native | Single attribute multiplier (`Overpower`/`Moxie`/`Random Crits` isolated) | Metal families recycle by tier units (`warden` recovers 9 netherite) |
| **Spartan / Simply Swords / Epic Knights / Epic Fight** | Shared loader metal families (`forge:*` / `c:*`, dragonsteel, cataclysm, etc.) | Forged (yields to `overgearedspartan`, `overgearedxsimplyswords`, `overgeared_epic_knights`, TFC bridges) | Single attribute/projectile efficacy pass | Recovered units minus free-repair/unlimited-output guards |
| **Twilight Forest / Advanced Netherite / Cataclysm / Botania & Iron's Botany / ISB / Ice & Fire** | Mod metal families (`ironwood`, `knightmetal`, `fiery`, `netherite_*`, `ignitium`, `cursium`, `witherite`, `ancient_metal`, `black_steel`, `manasteel`, `elementium`, `terrasteel`, `mithril`, `pyrium`, dragonsteel) | Forged (adds consume-base upgrades & removes bypasses); `steeleaf`, cloth robes, & Manaweave excluded; Cataclysm boss weapons & non-forged mage gear stay native | Eligible forged + `#quality_eligible` boss/mage gear (`DataComponents` on `1.21.1`); preserves `phantomInk`, `AncientWill*`, `ironsbotany_mana`, & `ISB_Spells` | Matches invested metal (minus non-metal upgrades/templates) |
| **Durability Rarity (`1.20.1` upstream; `CUSTOM_DATA` supported on `1.21.1`)** | Standard forge metals | Standard forging & structural upgrades | External `rarity_class` / `rarity_max_durability` govern max durability; Immersive Smithing scales wear per hit & efficacy without random rerolls | Standard durability-scaled recovery |
| **Silent Gear / Tetra / Tinkers' Construct** | Alloy ingots meltable & castable as forge stock | Native modular station crafting untouched (`isModularEquipment`) | Isolated (no smithing quality, crafting inheritance, or grindstone pass) | Isolated from forge recycling (keep Smeltery / Salvager routes) |

## Overgeared and add-ons

Toggle: `integrations.overgeared = true`.

Tested across **Overgeared** (`1.7.2` / `1.20.1-1.6.37` on Forge `1.20.1`; `1.21.1-1.7.2.2` / `1.21.1-1.6.20` on NeoForge `1.21.1`) alongside **Overgeared Spartan** (`0.67` on `1.20.1`, `0.68-neo` on `1.21.1`), **Overgeared X SimplySwords** (`1.0.1-1.20.1`, `1.1.0-1.21.1`), and **Overgeared x Epic Knights** (`1.20.1-1.1.1`, `1.21.1-1.2.0`):

- **Per-recipe authority (`OvergearedCompat`):** Any equipment or forged component produced by an active Overgeared recipe (`overgeared` namespace recipes or recipes consuming Overgeared tool heads/cast/blueprint markers) is marked owned. Immersive Smithing deactivates overlapping direct recipes (`iron_sword`, Spartan/Simply Swords steel weapons, or Epic Knights Overgeared bridges when the add-on is loaded) and reactivates direct integration automatically when the add-on is absent.
- **Hot & unfinished part isolation:** Unfired/clay tool casts (`#overgeared:tool_casts`), heated tongs/ingots (`#overgeared:heated_metals`, `#c:hot_items` / `#forge:hot_items`), crude steel, failed pieces, and uncompleted tool heads (`#overgeared:tool_parts`) are blocked from entering Smith's Forge stock or recipe auxiliaries and keep Overgeared's own quench/polish/assembly stages.
- **Verified preheated ingot handoff:** `overgeared:heated_iron_ingot` and `overgeared:heated_copper_ingot` can enter Immersive Smithing forge stock ONLY as a verified preheated handoff into their ordinary metal family, scaling preheat contribution from Overgeared's heated timestamp (`HeatedSince` / `overgeared:heated_time` component) so cooled ingots expire to zero bonus. Datapack material definitions and `ISmithingMaterialProvider` overrides always take precedence over this fallback mapping. When an external bridge (such as `Overgeared x Epic Knights`, `knights_of_terrafirma`, or `gtceu`) owns manufacturing, clicking the forge with managed metals reports which mod owns that metal.
- **No double scaling or free repair:** Stacks carrying Overgeared quality/polish/creator data (`ForgingQuality`, `Polished`, `Creator` / `1.21.1` Overgeared data components) never receive a second durability or attack multiplier, duplicate quality roll, or free grindstone pass from Immersive Smithing. Damaged gear cannot be repaired for free across Grindstone/Overgeared transitions.

## Mazu's Furnaces & Mazu/Overgeared Compatibility

Toggle: `integrations.mazusFurnaces = true`.

Tested with **Mazu's Furnaces** (`0.2.0` on both Forge `1.20.1` and NeoForge `1.21.1`) and **Mazu's Furnaces/Overgeared Compatibility** (`0.1.1` on both loaders):

- **Early-game progression (`smiths_forge_from_bloomery`):** When Mazu disables the vanilla furnace, an alternate conditional recipe (`compat/mazusfurnaces/smiths_forge_from_bloomery`) crafts the Smith's Forge from an Early Clay Bloomery / Bloomery instead of stalling progression.
- **Station roles & raw ore gating:** Mazu's Pit Kiln (`<= 700 C`) fires clay casts (`MazusKilnAdapter`) and cannot smelt metal; Immersive Smithing's Smith's Forge rejects low-temperature pit-kiln fuels (sticks/saplings/etc. below `900 C`) via `MazusFurnacesCompat.isForgeFuelAllowed` and blocks raw ore smelting (`#forge:raw_materials` / `#c:raw_materials`) so players smelt ore in Mazu's Bloomery / Iron Furnace / Nether Forge before forging or recycling ingots.
- **Coexistence with `mazusfurnaces_overgeared_compat`:**
  - When `mazusfurnaces_overgeared_compat` is installed, Immersive Smithing automatically yields overlapping kiln/bloomery/nether-forge adapter recipes (`clay_tool_cast_firing`, `bloomery_crude_steel`, `bloomery_heated_iron`, `nether_forge_heated_netherite_alloy`) to the add-on's routes.
  - When both Mazu's Furnaces and Overgeared are loaded *without* the compatibility add-on, Immersive Smithing activates conditional fallback recipes (`compat/mazusfurnaces_overgeared/*`) preserving cast `ToolType` / `CastData` / `DataComponents` across kiln firing, bloomery steelmaking with required coal/coke + separate fuel, heated iron reheating, and Nether Forge netherite alloying.
  - **Upstream compatibility note:** `mazusfurnaces_overgeared_compat 0.1.1` compiles against Overgeared `1.6.x`'s `ModItems.CLAY_TOOL_CAST` field (`1.20.1-1.6.37` / `1.21.1-1.6.20`), which was removed in Overgeared `1.7.2+`. Immersive Smithing also guards third-party `Recipe#getResultItem` calls against `LinkageError` during reload.
- **Durability-scaled & bounded recycling:** `recycling.scaleRecyclingByDurability = true` scales recovered metal units of worn gear by `(maxDamage - damage) / maxDamage` (bounded strictly to never exceed invested metal, across manual insertion and automation hoppers/pipes).

## Simple Weapons for Better Combat

Toggle: `integrations.simpleWeapons = true`.

- **Loader availability:** CurseForge project **`681693`** (**Simple Weapons for Better Combat** `1.4.4`) ships for **Forge `1.20.1` only**; no `1.21.1` upstream release exists (explicitly marked unavailable on NeoForge `1.21.1`). Note this is distinct from *Simply Swords*.
- **Full inventory & shapes (`docs/compatibility/inventory/simple-weapons/`):** Covers all **`104` equipment items** across **`13` tiers** (`iron`, `golden`, `diamond`, `netherite`, `wooden`, `stone`, `flint`, `corinthium`, `electrum`, `ironwood`, `knightmetal`, `fiery`, `adamantite`, `pendorite`, `warden` tiers distributed per family; `simple_weapons:crowbill` creative tab icon item classified `non_equipment`).
  - Added new anvil patterns (`katar`, `crowbill`), tags (`#immersive_smithing:katars`, `#immersive_smithing:crowbills`), process/workpiece profiles (`katar_blade`, `beaked_head`), and matching **Process Atlas** Ponder scenes + Smithing Guide entries.
  - **Without add-ons (`simple-weapons`):** `16 forge_default` (`iron` + `golden` metals), `24 native_nonmetal_recipe` (`wooden`, `stone`, `flint`), `8 native_transformation`, `56 material_unavailable`.
  - **With released add-ons (`simple-weapons-addons`):** Tested live with `simplecorinthium 1.2.2`, `oreganized 4.3.2`, `deeperdarker 1.3.3`, `enlightened_end 5.0.14`, `twilightforest 4.3.2508`, and `random_crits 1.2.5`: **`64 forge_default`**, `24 native_nonmetal_recipe`, `8 native_transformation` (`warden` weapons upgraded via `deeperdarker:warden_upgrade_smithing_template`), and `8 material_unavailable` (**Oh The Biomes You'll Go / `pendorite` has no `1.20.1` Forge release**, distinct from OH The Biomes We've Gone).
- **Verified combat behavior (with and without Better Combat + Random Crits):** All 8 families (`scythe` bleed trigger & tier duration, `greatsword` 3rd-hit `Overpower`, `spear` mounted bonus, `dagger` backstab/stagger/knockback, `katar` target-count lifesteal, `scimitar` missing-health + Sharpness, `crowbill` armored slowness/bonus damage, `katana` `Moxie` attack-speed stacks & reset) were verified in GameTests against native controls and across two quality grades so efficacy scales attack damage once without multiplying bleed/heal ticks.

## Built-in mod integrations

### Automatic equipment detection

When `recipes.autoDetectEquipment` is enabled, Immersive Smithing inspects every standard `ShapedRecipe`, `ShapelessRecipe`, `SmithingTransformRecipe`, and supported upgrade serializer whose output is single-stack, damageable equipment:

- **Primary metal:** Determined by `Item#isValidRepairItem`. Small fittings of another metal become auxiliary components as long as they total fewer units than the main metal; recipes with non-metal primary materials (diamond, leather, bone, wood) stay native.
- **Shields:** A metal shield crafted over a wooden base shield costs only its metal (`minecraft:shield` stays in `#immersive_smithing:non_smithable_shields`).
- **Finished pieces in crafting:** Growth upgrades add base + new metal; cross-metal upgrades price added metal + `consume_equipment` base piece; remakes without added metal keep native crafting with quality inheritance alongside a direct forge recipe. Custom serializers (e.g., Simply Swords' `smithing_reroll`) stay native.

### Spartan Weaponry, Spartan Shields, Spartan Fire, Spartan Cataclysm, and Immersive Armors

- **Forge `1.20.1`:** Bundled conditional compat recipes cover **Spartan Weaponry `3.2.1`** (`24` weapon types × vanilla/Forge/dragonsteel metals), **Spartan Cataclysm `1.1.2`** (`120` explicit recipes across `ignitium`, `cursium`, `witherite`, `ancient_metal`, `black_steel`), **Spartan Shields `3.1.1`**, and **Immersive Armors `1.7.1+1.20.1`**.
- **NeoForge `1.21.1`:** Updated compat data covers **Spartan Weaponry Unofficial `1.2.4`** (`362` recipes using `spartan_weaponry_unofficial` naming, `..._smithing` replacements, singular category tags, and `immersive_smithing:spartan_type_enabled`), **Spartan Shields Unofficial `3.2.1`**, and **Immersive Armors `1.7.7+1.21.1`**.
- Arrows and bolts stay un-smithed; bows/crossbows and thrown Spartan weapons apply efficacy once without double-scaling. Toggle: `integrations.spartanWeaponry`.

### Epic Fight & Simply Swords

- **Epic Fight (`integrations.epicFight`):** Verified on **Forge `1.20.1` (`20.14.17`)** and **NeoForge `1.21.1` (`21.17.3.1`)**. Covers metal `dagger`, `longsword`, `greatsword`, `spear`, `tachi`, `glove`, plus `uchigatana` and wooden `bokken` crafting. Quality applies once in vanilla and battle mode across main-hand and off-hand.
- **Simply Swords (`integrations.simplySwords`):** Verified on **`1.70.2-1.20.1`** and **`1.70.2-1.21.1`**. Auto-detects metal weapons onto matched patterns (`twinblade`, `warglaive`, `chakram`), preserves `smithing_reroll`/runic/unique routes natively while allowing quality and Grindstone refinement (`#immersive_smithing:quality_eligible`), and prevents double-scaling on `#immersive_smithing:weapon_scaled_projectiles`.

### Epic Knights and add-ons

Curated support (`integrations.epicKnights`) covers **Epic Knights** (`magistuarmory`: `10.15` on `1.20.1`, `10.17` on `1.21.1`) and its ecosystem add-ons (`magistuarmoryaddon`, `slavicarmory`, `antiquelegacy`, `ekotsk`, `epic_knights_ice_and_fire`, `epic_knights_ores_and_alloys`, `darkagesarmory`, `epicknights_open_helms`, `quick_swap`, `artillery_addon`, `medieval_boomsticks` `1.2`/`1.01`, `thirtyyearswar`, `epic_knights__japanese_armory`, `bronzeaddition_epicknights`, `fletchery`, `foxrallsvisors`). Structural upgrades transfer enchantments/trims/dyes/name/lore/proportional wear; gilding/darkening/heraldry/visor swaps keep native transforms and quality inheritance; `integrations.epicKnightsHelmetPairs` and `integrations.epicKnightsRangedEfficacy` guard Swappable Helms and ranged launches. Coexistence bridges (`knightsofterrafirma`, `gtceu`, `overgeared_epic_knights`) yield ownership automatically.

### Extended weapon, armor, and modular gear mods

- **The Twilight Forest** (`integrations.twilightForest`, `4.3.2508` / `4.7.3196`): Adds `ironwood`, `knightmetal`, and `fiery` forge families and `23` compat recipes (`ironwood` preserves native Fortune/Knockback/Protection/Aqua Affinity/Feather Falling data on forge output; both `fiery_*` ingot routes and direct `fiery_iron_*` / `fiery_fiery_*` tear bypass recipes are suppressed cleanly). `steeleaf` stays excluded (`autoMetalExclusions`, non-forged, non-recyclable).
- **Advanced Netherite** (`integrations.advancedNetherite`, `2.1.3` / `2.3.1`): Supports `netherite_iron`, `netherite_gold`, `netherite_emerald`, and `netherite_diamond` via structured base-equipment upgrade smithing recipes (`consume_equipment`) and suppresses the native smithing table transforms while preserving base data.
- **L_Ender's Cataclysm** (`integrations.cataclysm`, `3.31` / `3.33`): Supports `black_steel`, `ancient_metal`, `witherite`, `cursium`, and `ignitium` forge/upgrade recipes; marks boss weapons (including `the_incinerator` with `0` max durability / `DataComponents.ATTRIBUTE_MODIFIERS` on `1.21.1`) eligible for loot/Grindstone quality via `#immersive_smithing:quality_eligible` without letting them enter smithing crafting.
- **Iron's Spells 'n Spellbooks** (`integrations.ironsSpellbooks`, `1.20.1-3.16.4` / `1.21.1-3.16.4`): Supports `mithril` / `pyrium` gear (including `spellbreaker` and `netherite_mage_*` upgrades) and preserves `ISB_Spells` / spell container components across upgrades and Grindstone refinement (`QualityEligibility`, `UpgradeStackData`).
- **Botania & Iron's Botany** (`integrations.botania`): Governs `botania` and `ironsbotany` equipment alongside built-in `manasteel`, `elementium`, and `terrasteel` (`addition` upgrade) material families; keeps `botania:manaweave_*` robes native (`#immersive_smithing:non_smithable_equipment`), enables loot grading and Grindstone refinement on `botania:glass_pickaxe` and Iron's Botany mage gear/staves/wands (`#immersive_smithing:quality_eligible`), preserves Phantom Ink (`phantomInk`), Ancient Wills (`AncientWill*`), and stored mana (`ironsbotany_mana`) across structural upgrades, and renders inline Smith's Forge summary cards for replaced crafting/smithing recipes inside third-party Patchouli guidebooks (`PatchouliReplacedRecipes`).
- **Durability Rarity (`durabilityrarity`, Modrinth `ilPrFR9W`)**: Ships upstream for Forge `1.20.1` (`1.3`; no NeoForge `1.21.1` release exists, as NeoForge releases start at `1.21.5+`, though `DurabilityRarityCompat` also preserves `DataComponents.CUSTOM_DATA` rarity tags on `1.21.1`). Coexists independently with zero random rerolls or duplicate multipliers: Durability Rarity's `rarity_class` and `rarity_max_durability` govern maximum durability while Immersive Smithing scales wear per hit via fractional carry, preserving external rarity tags on Grindstone passes and rescaling `rarity_max_durability` proportionally across structural smithing upgrades (`DurabilityRarityCompat`).
- **Ice and Fire** (`integrations.iceAndFire`, `2.1.13-1.20.1` on Forge `1.20.1`): Ships `45` explicit recipes for vanilla metal armors/weapons and `fire/ice/lightning_dragonsteel`, while leaving dragonscale/chitin/troll-leather armors native.
- **Modular gear coexistence** (**Silent Gear** `3.6.7` / `4.2.6` on both loaders; **Tetra `6.17.0`** & **Tinkers' Construct `3.12.1.231`** on `1.20.1`): `ModularGearCompat` (`integrations.silentGear`, `integrations.tetra`, `integrations.tinkersConstruct`) isolates modular tools, armor, parts, and conversion outputs (`silentgear:sword`, etc.) from Immersive Smithing recipe detection, quality scaling, crafting-table quality inheritance, Grindstone refinement, and recycling — while registering companion metal ingots (`crimson_iron`, `crimson_steel`, `azure_silver`, `azure_electrum`, `tyrian_steel`, `cobalt`, `manyullyn`, `hepatizon`, `queens_slime`, etc.) as meltable/castable forge stock.

### Pack hooks and known notes

- **Progression mods:** Listen to `com.otectus.immersivesmithing.api.event.ItemSmithedEvent` (or `ItemCraftedEvent` when `integrations.fireVanillaCraftEvent = true`). See [API.md](API.md).
- **Epic Knights: Addon 2.6 + Epic Knights: Ice and Fire 1.0 (upstream):** Both write AutoConfig to `config/epicknightsaddon/`; install one or clear that config directory if testing both.
- **Camera / animation / focus mods:** `CameraMixin` disables Cinematic mode cleanly (`camera_unavailable`) if another camera mod blocks camera placement for 3 consecutive frames, and `FocusCoordinatorBridge` coordinates shared close-up workstation focus cleanly when present.
- **Armor trims:** Never modified or suppressed by Immersive Smithing.
