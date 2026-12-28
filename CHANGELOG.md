# Changelog

## 1.3.6 - 2026-12-25

Enforces single authoritative server-side workpiece ownership across every smithing transfer, improves lower front reheat-rest visibility and tongs unloading, clarifies Smith's Grindstone refinement quotes and **Durability Rarity** coexistence, and expands **Botania / Iron's Botany** and third-party Patchouli book integration across **Forge `1.20.1`** and **NeoForge `1.21.1`** (incorporating `1.3.5`'s Smith's Grindstone model fix). Network protocol remains **`9`**.

### Added
- **Safe Smithing Tongs unloading (`SmithingTongsItem`, `WorkpieceTransfer`):** Sneak-using loaded Smithing Tongs in the air safely sets the carried workpiece aside into your inventory as a `Hot Workpiece` with all heat, shaping progress, and tongs durability/enchantments preserved (refusing cleanly when your inventory is full). Right-clicking in the air with empty tongs grips it back. Added contextual tongs tooltip and a *"Where did my piece go?"* troubleshooting page in the Smithing Guide.
- **Cinematic camera framing preset (`camera.framing`):** Added `camera.framing` (`STANDARD` or `LOWER`, default `STANDARD`) in `immersive_smithing-client.toml` for players who prefer a lower, closer workshop camera angle while validating full line-of-sight and room collision against the station and front reheat rest.
- **Botania & Iron's Botany integration switch and quality coverage (`integrations.botania`):**
  - Added `integrations.botania` (`ServerConfig.BOTANIA_INTEGRATION`, default `true`) governing the `botania` and `ironsbotany` equipment namespaces alongside existing built-in Manasteel, Elementium, and Terrasteel material families.
  - Added `botania:manaweave_*` robes to `#immersive_smithing:non_smithable_equipment`, and added `botania:glass_pickaxe` plus Iron's Botany's non-forged mage swords, staves, wands, and Gaia mage armor to `#immersive_smithing:quality_eligible` so they support loot grading and Smith's Grindstone refinement.
- **Workstation camera focus coordination (`FocusCoordinatorBridge`):** Added a zero-dependency client bridge so other close-up workstation cameras can coordinate cleanly with Immersive Smithing's Work View.

### Changed
- **Reheat rest visibility & forge state clarity (`SmithsForgeRenderer`, `WorkTargets`, `WorkHud`, `SmithsForgeBlock`, `SmithingJadePlugin`):**
  - Extended reheating workpiece geometry on the lower front reheat rest so its tang protrudes visibly past the front mouth bar (distinct from the top billet tray), widened the `REST` target box, and added a live tongs cue and item-named target label (`Reheat rest: <Item>`).
  - Updated the forge HUD and Jade overlay to show 3-zone heat bars and a workable take prompt for pieces on the reheat rest, distinguish `Out of fuel` vs `Fire is out` vs `Needs hotter fuel (such as lava)`, and open Cinematic Work View when right-clicking a forge holding a cold piece on the rest with empty tongs.
- **Smith's Grindstone refinement clarity & Durability Rarity coexistence (`GrindstoneActions`, `WorkHud`, `SmithingJadePlugin`, `ClientEvents`, `DurabilityRarityCompat`):**
  - Grindstone placement quotes, aspect switches, Work View / World HUDs, and Jade overlays now show current → projected score (`X → Y/100`), grade tier, effective lifespan / effectiveness `%`, XP level cost (charged only when a pass completes), `100/100` cap, neutral `50/50` Standard start for ungraded gear, and Faulty/ineligibility reasons.
  - Clarified in Shift tooltips and the Smithing Guide that Forge Score extends effective lifespan by scaling wear per hit while keeping the item's nominal max durability number unchanged (and never repairs existing damage).
  - Preserved external **Durability Rarity** tags (`rarity_class` and rescaled `rarity_max_durability`) across Grindstone passes and structural smithing upgrades without random rarity rerolls or duplicate bonuses.
- **Scoped station key conflict contexts (`WorkKeys`):** Scoped keyboard part-selection, flip, heavy-blow, and help bindings (`WORK_VIEW`, `STATION_HELP`) to active Work Views and looked-at stations so they do not conflict globally outside workshops, and aligned the default *Work at station* key to `Y` across both loaders.

### Fixed
- **Workpiece reheating reliability & single authoritative ownership (GitHub `#1`):**
  - Unified server-side workpiece moves through `WorkpieceTransfer` preflight-and-commit transactions, preserving committed billet process UUIDs across `ForgeJob.draw()` and broadcasting authoritative inventory updates after every transfer.
  - Prevented loaded-tongs clicks on the forge's Pattern Book or Bellows from dumping a carried workpiece onto the reheat rest, and prevented a sticky pinned recipe from silently auto-committing a second billet onto the top tray when clicking the tray with empty tongs while a piece is already reheating on the lower front rest.
  - Flushed pending hotbar slot changes (`ServerboundSetCarriedItemPacket`) before `WorkActionPacket` in Work View, enforced explicit main/off-hand flags without cross-hand fallback stealing, added occupied-rest-aware `REST_TAKE` / `REST_PLACE` routing, guarded station slots against silent overwrite and stacked (`count > 1`) tongs against payload multiplication, and synced unreadable raw slot occupancy (`JobUnreadable`, `RestUnreadable`, `QuenchUnreadable`) to clients.
- **Empty-molten forge status with occupied reheat rest (`SmithsForgeBlock.describe`):** Right-clicking a forge whose molten reservoir is empty while a workpiece is on the lower front reheat rest now reports the reheating piece and fire state instead of `"The forge is empty"`.
- **Botania & Iron's Botany upgrade NBT preservation (`UpgradeStackData`):** Preserved Botania armor Phantom Ink (`phantomInk`) and Terrasteel Helm Ancient Wills (`AncientWill`, `AncientWill_*`) alongside Iron's Botany stored item mana (`ironsbotany_mana`) across structural smithing upgrades.
- **Replaced crafting and smithing recipes in third-party Patchouli books (`PatchouliReplacedRecipes`, `PatchouliPageDoubleRecipeMixin`, `PatchouliPageDoubleRecipeRegistryMixin`):** When a `minecraft:crafting` or `minecraft:smithing` recipe referenced by a Patchouli guidebook (such as Botania's *Lexica Botanica* or Iron's Botany's *Chronicle of the Green Mage*) has been replaced by an active Smith's Forge route, Patchouli now indexes the forged output item for book search/lookup, suppresses false-positive missing-recipe startup warnings, and renders an inline Smith's Forge summary card with metal cost and auxiliary component tooltips instead of a blank recipe slot.

## 1.3.5 - 2026-12-20

### Fixed
- **Smith's Grindstone model Z-fighting (`smiths_grindstone`):** Inset the horizontal axle top face (`y = 10.96`) cleanly beneath the top plane of the two wooden uprights (`y = 11.0`) across Forge `1.20.1` and NeoForge `1.21.1` to eliminate top-surface flickering.

## 1.3.4 — Guidebook, iron recognition, escrow & station reliability

Improves in-game guidebook interaction, forge rim hit detection and HUD clarity, material override precedence with Overgeared/Mazu/external-workflow setups, and station escrow/lease reliability across both **Forge `1.20.1`** and **NeoForge `1.21.1`**. Network protocol remains **`9`**.

### Fixed

- **Handheld Smithing Guide & station pass-through:**
  - Wired `ClientBridge.setOpenGuideHandler(ClientHooks::openGuide)` during NeoForge `1.21.1` `ClientSetup` so right-clicking a handheld `Smithing Guide` in air opens the Patchouli book.
  - Updated `SmithsForgeBlock`, `SmithsAnvilBlock`, `SmithsTroughBlock`, and `SmithsGrindstoneBlock` to pass main-hand `SmithingGuideItem` right-clicks through to the item instead of treating the book as station input, and excluded `SmithingGuideItem` from `WorldViewInput` focus interception.
- **Pattern book rim targeting, forge HUD & guide wording:**
  - Widened `StationLayout.forgePart` rim classification (`x <= 3.0 + 1e-3` for `BOOK`, `x >= 13.0 - 1e-3` for `SUPPLY` above `y > 10.05` and `z <= 13.0 + 1e-3`) and matching `WorkTargets.BOOK` box (`x` up to `3.2`) so inner-lip clicks reliably open the Pattern Book across all horizontal facings.
  - Corrected inverted `"left rim"` / `"right rim"` directions in the `Smith's Forge` guide entry (`tools/guide/content.py` / `en_us.json`): the pattern book sits on the right rim and reserved components on the left rim when facing the hearth front.
  - Replaced the misleading empty-forge `"No pattern pinned: open the book"` HUD text with state-accurate messages (`hud.immersive_smithing.forge_empty`, `needs_heat`, `melting`, `loaded`) and fixed `ForgeActions.openBook` so an unlit forge holding preheated metal reports `needs_heat` rather than `still_melting`.
- **Material resolution precedence & targeted refusal hints:**
  - Prioritized datapack material definitions and `ISmithingMaterialProvider` overrides (`SmithingMaterialData.lookup`) ahead of `OvergearedCompat.resolvePreheatedIngot` fallback resolution in `MaterialResolver`.
  - Added specific refusal hints and `HelpTopics` troubleshooting links when a metal is managed by an active external workflow (`external_workflow_metal` naming the owning bridge), when clicking the forge with raw ore that must be smelted first (`smelt_raw_ore_first`), or when clicking `Smith's Anvil` with ingots before forging (`anvil_needs_forge`).
- **Component escrow, priority leases, hand resolution & codec hardening:**
  - Preserved reserved auxiliary components in forge escrow against partial overflow and stack loss (`EscrowInputs`, `AuxInventory`), switched multi-auxiliary matching to order-independent max-flow allocation (`AuxAllocation`), preserved existing owner priority timestamps when a takeover lease is refreshed, and resolved empty/loaded tongs across main/off-hand consistently in Work and World views.
  - Preserved unreadable station/workpiece NBT records cleanly (and kept NeoForge `1.21.1` `HeldWorkpiece` legacy recovery, `SmithingRecipeSerializer` provenance fidelity across network sync, and `SpartanTypeEnabledCondition` reflection safety).

## 1.3.3 — Dual-loader NeoForge 1.21.1 & full mod compatibility

Adds first-class **NeoForge `1.21.1`** support alongside **Forge `1.20.1`**, expanding workstation, weapon, armor, and metallurgy compatibility across the major combat and furnace ecosystems. Network protocol remains **`9`**.

### Added

- **NeoForge `1.21.1` target (`neoforge-1.21.1` branch):** Full data-component port (`ModDataComponents`), `c:*` metal family conventions, singular datapack directories (`recipe/`, `tags/item/`), NeoForge capability hooks, and native `1.21.1` GameTest suite.
- **Overgeared & add-ons (`integrations.overgeared`):** Per-recipe and per-stack ownership coordination across **Overgeared**, **Overgeared Spartan**, **Overgeared X SimplySwords**, and **Overgeared x Epic Knights**. Keeps hot ingots, unfinished tool heads/parts, failed results, and casts out of smithing stock and recipe auxiliaries; supports verified preheated ingot handoff with timestamp freshness decay; prevents duplicate quality/durability multipliers and free grindstone repairs; restores direct smithing automatically when bridge add-ons are absent.
- **Mazu's Furnaces & Mazu/Overgeared Compatibility (`integrations.mazusFurnaces`):** Adds `compat/mazusfurnaces/smiths_forge_from_bloomery` when vanilla furnaces are disabled, enforces the `>= 900 C` fuel ceiling and raw-ore blocking in the Smith's Forge, provides conditional kiln cast firing, bloomery steelmaking/reheating, and Nether Forge alloy bridges when `mazusfurnaces_overgeared_compat` is absent (and yields cleanly when installed), and adds durability-scaled recycling (`recycling.scaleRecyclingByDurability`).
- **Simple Weapons for Better Combat (`1.20.1` only, `integrations.simpleWeapons`):** Covers all `104` registered equipment items across `13` tiers (`simple_weapons 1.4.4`, with `simple_weapons:crowbill` icon marked `non_equipment`) and conditional companion mods (`simplecorinthium`, `oreganized`, `deeperdarker`, `enlightened_end`, `twilightforest`, `random_crits`; notes Oh The Biomes You'll Go / `pendorite` unavailable on `1.20.1`). Adds `katar` (`katar_blade`) and `crowbill` (`beaked_head`) anvil patterns, process profiles, workpiece profiles, 2 new Process Atlas Ponder scenes (`41` total), and Smithing Guide entries.
- **Extended & modular mod compatibility:**
  - **The Twilight Forest (`integrations.twilightForest`):** `ironwood` (preserves native starter enchantments), `knightmetal`, `fiery` (suppresses direct fiery tear bypasses), while keeping `steeleaf` excluded.
  - **Advanced Netherite (`integrations.advancedNetherite`):** Structured base-consuming upgrade routes for `netherite_iron`, `netherite_gold`, `netherite_emerald`, and `netherite_diamond`.
  - **L_Ender's Cataclysm & Spartan Cataclysm (`integrations.cataclysm`):** Upgrade/forging support across Cataclysm metals and `spartancataclysm` (`120` recipes on `1.20.1`); boss/indestructible weapons (including `the_incinerator` on `1.21.1` `DataComponents.ATTRIBUTE_MODIFIERS`) support quality via `#immersive_smithing:quality_eligible`.
  - **Iron's Spells 'n Spellbooks (`integrations.ironsSpellbooks`):** Preserves `ISB_Spells` / spell container components across smithing upgrades and Grindstone refinement.
  - **Ice and Fire (`integrations.iceAndFire`, `1.20.1`):** `45` metal and dragonsteel armor/weapon recipes while leaving dragonscale/chitin/troll-leather armor native.
  - **NeoForge `1.21.1` ecosystems:** Support for **Spartan Weaponry Unofficial `1.2.4`** (`362` recipes, singular item tags), **Spartan Shields Unofficial `3.2.1`**, **Immersive Armors `1.7.7+1.21.1`**, and **Epic Knights `10.17`**.
  - **Modular gear coexistence (`integrations.silentGear`, `tetra`, `tinkersConstruct`):** Isolates modular gear and crafting conversion outputs from smithing recipes, quality, crafting quality inheritance, refinement, and recycling while keeping companion alloy ingots meltable and castable.

### Fixed

- Guarded third-party `Recipe#getResultItem(...)` inspections against `LinkageError` alongside `RuntimeException` so mismatched optional add-on jars cannot crash datapack reload.
- Fixed NeoForge `1.21.1` intrinsic attack-damage inspection (`EquipmentClassifier.hasOwnAttackDamage`) to read `DataComponents.ATTRIBUTE_MODIFIERS` before `Item#getDefaultAttributeModifiers(stack)`.
- Isolated modular conversion outputs (such as `silentgear:gear/convert/iron_sword`) from crafting-table quality/recycling inheritance.

## 1.3.2 — Smithing's own work view; Diegesis is no longer needed

**Diegesis is no longer needed.** The close-up work views are Smithing's own again. They are built from the 1.3.0 view and
keep everything 1.3.1 added: the flights, stations side by side, the hotbar and the tools over it, the fitting close-up,
the pattern book and Maker's Mark over the view, and keyboard play. You can remove Diegesis unless another mod needs it
(Hands-On Delight does). Rules, scores, costs and saves are unchanged. **Update clients and servers together:** the network
protocol is now `9`, and other versions refuse each other at login.

### Added

- **Tooltips in the work view.** Point at the finished piece on the anvil, the piece at the grindstone or the drawing
  pinned at the forge to see its tooltip, quality included. The same works for the hotbar and the tools over it. With
  JEI, its recipe keys work there too, and its page opens over the view and returns to it. R still turns a piece over
  while there is one on the anvil.
- **Where a component goes.** In the anvil's work view, while you fit components, each one still on the tray also shows
  see-through in its socket. The one you aim at is clearer. This needs the work guides on.
- At an anvil with a finished piece, the key legend names the key that collects it.

### Changed

- **The camera in a cramped smithy.** If a block stands where a station's camera would be, or between it and the work (a
  low ceiling, a shelf), the camera comes closer to the work along its line of sight. 1.3.1 left those blocks out of the
  picture instead. Players and mobs between the camera and the work are not drawn while you work. If there is no room
  even close to the work, the view does not open and says why, and using the station works as in World view.
- The HUD steps aside as soon as a view opens and comes back when you leave; it no longer slides. The hotbar stays and
  takes clicks, with the station's tools over it. A piece you take no longer flies into its slot.
- A movement key no longer goes over to another mod's Diegesis station beside a smithing station.
- If another camera mod keeps the work view from placing the camera, the view ends within a moment and says so. Until you
  leave the world, using a station then works as in World view. 1.3.1 relied on Diegesis for its compatibility with camera,
  shader and blur mods.

### Fixed

- A smith who is turned away (by claim or spawn protection, by another smith at the station, or for being out of reach or
  sight) is told why, and the camera does not move. With Diegesis beta.13 and later, 1.3.1's view flew in and back without
  a word.
- The Work at station key never uses the block. In 1.3.1, if another mod took the click first, the key could put the
  ingots in your hand into the forge.
- The Work at station key turns the camera round while it flies back from that station, as a right click does.
- Pointing with the mouse in a work view aims at the part under the pointer. The view read its camera from the last render
  stage of each frame, where Forge passes the projection in place of the camera, so the pointer aimed somewhere else. 1.3.1
  read it the same way.
- An edge held to the wheel, or a piece held in the water, is let go when another screen opens over the view.
- A work view whose scene did not load (from a broken resource pack) stays shut and says so, and using the station works
  as in World view.
- A crafting recipe that only remakes a finished piece without adding metal, such as Simply Swords' sword on a stick, is
  kept next to the forge recipe detected from it again, as documented; 1.3.0 and 1.3.1 disabled it. The native recipes
  that bundled integration recipes name in `replaces` are still disabled exactly.

### For resource packs and other mods

- Scenes are now `assets/immersive_smithing/work_views/<station>.json`, in Smithing's own format: the camera, the
  transition, glances (the anvil's `fitting`), neighbours and the tooltip's `item_zone` (`docs/API.md`). 1.3.1's files in
  `diegesis/stations/` and `diegesis/scenes/` are no longer read.
- The work views are no longer Diegesis stations, so a `StationListener` or a Diegesis behaviour no longer sees them. For
  the work itself, use Smithing's events (`docs/API.md`).
- The new text is also in Spanish, Brazilian Portuguese, Russian and Simplified Chinese. These are machine translations,
  not yet reviewed. Other text added since 1.3.0 is still English in those languages.

## 1.3.1 — Diegesis work views, the Smithing Guide, demonstrations and living stations

### Work views on Diegesis

The stations' work views are now [Diegesis](https://modrinth.com/mod/diegesis-api) stations, the in-world interface
library Hands-On Delight is built on. **Diegesis is required on clients and servers:** Forge, `1.0.0-beta.10` or any later
1.x release (tested with beta.10 and beta.12; the range is `diegesis_version_range` in `gradle.properties`).
Every rule, score, cost and save is unchanged, and World view never opens a work view.

- **Flights.** Using a station for hands-on work flies the camera to its framed view and back when you leave, on
  Diegesis's eased, slightly arcing flight. Your character never moves.
- **Stations side by side.** A movement key, or resting the pointer at the edge of the screen, flies over to the forge,
  anvil, trough or grindstone beside the one you work at (up to three blocks away) without leaving: draw the billet, go
  over to the anvil, then to the trough. Your hold on the station goes with you. Where no station stands that way, a
  movement key leaves, as before. Other mods' Diegesis stations beside a smithing station are reached the same way.
- **Clear view.** Blocks between the camera and the work (a low ceiling, a shelf) are left out of the picture while you
  work, and players or mobs in the way fade; sparks, flames and steam at the work stay. A cramped smithy no longer sends
  you back to World view.
- **HUD and hotbar.** The HUD slides away as the camera flies in and back as it leaves. The hotbar stays and takes
  clicks (a click takes that tool in hand), and the tongs and hammers the station uses show over it from the rest of
  your inventory (a click brings one into the hotbar and into your hand). A piece you take while working there (the
  finished item from the anvil, a refined one from the grindstone) flies into its slot.
- **Fitting close-up.** The anvil's view glides closer while components are fitted and back once the piece is collected.
- **Pattern book and Maker's Mark** open over a work view and return to it.
- **Compatibility** that Diegesis brings: shader packs (Oculus, Iris), Embeddium and Sodium, Real Camera and Leawind's
  Third Person, the Blur mods, and InvMove (you stay standing while you work).
- **Resource packs.** The scenes are `assets/immersive_smithing/diegesis/stations/<station>.json` in Diegesis's scene
  format (the shot, the fitting close-up, neighbours, clear view, HUD); a pack may instead replace a scene with
  `assets/immersive_smithing/diegesis/scenes/<station>.json`. Scenes are presentation only: reach, sight, the hold on a
  station and every rule stay on the server.

### The Smithing Guide, demonstrations and living stations

Four libraries now carry the presentation; every rule, score, cost and save stays with Smithing on the server. Patchouli
and GeckoLib are **required**; playerAnimator and Ponder are **optional**:

| Library | Version (tested) | Install | What it does here |
| --- | --- | --- | --- |
| Patchouli | 1.20.1-85-FORGE | clients and servers | the Smithing Guide |
| GeckoLib | 4.8.4 | clients and servers | the bellows, the grinding wheel, tongs and hammers |
| playerAnimator | 1.0.2-rc1+1.20 | optional, clients | the smith's body (without it, the vanilla swing) |
| Ponder | 1.0.91 | optional, clients: comes with Create 6.0.8 | the demonstrations (without it, Watch is off) |

- **The Smithing Guide is a Patchouli book.** The same item (still given once, still crafted from a book and coal)
  opens a searchable book with bookmarks, in seven categories: First Workshop, The Forge, Anvil and Quench, Finished
  Equipment, Materials and Integrations, Help and Controls, and a **Process Atlas** with a page for every one of the 13
  kinds of piece. All 25 chapters of the 1.3.0 guide are there (and their numbers still open the same subjects); translated
  chapter titles and the passages that still say the same thing keep their translations; new text is English until
  translated.
- **Live pages.** Cards show what *this* server does, never a default it does not use: a recipe's metal, components and
  process (cycling through every route that makes an item); a material's sources in units, its fuel rule and its heat
  bands drawn as a bar; a process's parts, faces, order, fittings and quench; the items a process makes here; what the
  scores do (multipliers, grades, refinement step and price); the forge, trough, tool, automation, signing, casting and
  integration settings; and your own key bindings. Recipe, tag and process-list cards show only the server's own data;
  cards that can fall back to the mod's bundled data while the server's has not arrived say "Example", else "This server".
- **Watch.** Pages have a "Watch" button for their demonstration; Escape from it comes back to that page.
- **Help while working.** A new key, **Smithing help** (H by default): tap it at a station, in a work view or in World
  view, for the page about the last refusal on screen, the part you aim at or select, or the station (at the anvil, the
  Process Atlas page of the piece you are shaping); hold it to watch the demonstration instead. It first ends a held
  action (an edge on the wheel, a piece held in the water) through the ordinary intents and leaves the view; to work
  again, use the station again. The pattern book and the Maker's Mark have a "?" (and the pattern book a ▶) that do the
  same. The key legend shows the key as you bound it. While the guide is open after help, a line at the top says what
  keeps going at the station (the fire and the billet's heat, a cooling piece, a piece in the water): the server never
  pauses for reading.
- **Demonstrations (Ponder).** 26 lessons (the first workshop, a whole iron sword in chapters, the forge's parts, fuel
  and lava, metal and units, plan, commit and cancel, even heat, too cold / uneven / too hot, drawing and carrying, the
  anvil, turning and reheating, marks and clean blows, the quench and interrupted quenches, fitting, the grindstone,
  quality and the maker's mark, recycling and casting, tool tiers, work views and keys, two smiths at one workshop,
  interrupted work, automation, recipe routes, netherite, Epic Knights upgrades) and the 13 Process Atlas lessons. They
  play on the real stations with the real hot piece, tongs, hammer, bellows and wheel, in Ponder's own little world: a
  demonstrating smith (the same body animations as players) works the piece, and every blow, turn, quench and fitting is
  decided by the same rules as the game, so nothing is shown that the game would not do. Nothing in a demonstration
  touches your world, inventory, experience or stations, and nothing is sent to the server. Open them from the guide,
  from the help key, or with Ponder's own key over a station, tongs, a hammer, a hot workpiece or the guide; six topics
  are in Ponder's index.
- **Moving parts (GeckoLib).** The bellows' boards and handle pump with each stroke, the grinding wheel spins up and
  down with contact, and tongs and hammers of every tier are 3D models in hand: the tongs' jaws open, close on the work
  and hold a carried piece (its real shape and heat), and the hammer swings with the blow. Mechanisms are timed from the
  game's clock, so a pause stops them and a player arriving late sees the right moment. Inventory icons are unchanged.
- **The smith's body (playerAnimator).** Players at a station are seen working: pumping, turning and drawing the
  billet, striking light and heavy blows, turning the piece, carrying, lowering and holding it in the water, fitting,
  grinding, stamping, collecting, refusing. Both hands are handled (a left-handed or off-hand action is mirrored), legs
  and walking stay the game's, a short arm correction aims at the actual contact point, and first person is never
  animated (your own view keeps its hands). Other players see the same motions; one arriving mid-work sees the current
  hold, not a replay of old blows. Better Combat's and other mods' animations are above or below by priority.
- **Comfort.** New client options in `[presentation]`: `workAnimations` (FULL, REDUCED, DISABLED), `stationMotion` (FULL,
  REDUCED), `tutorialMotion` (NORMAL, REDUCED: no camera turns in demonstrations). `reducedMotion` still reduces all.

### Changed

- **The old guide screen is gone**: the book replaced it (same item, same advancement, same numbered links).
- **Shoulder view is gone:** Diegesis frames each station from a shot of its own. A client config set to `SHOULDER` is
  read as `CINEMATIC`. `side` now mirrors the work view's shot as well as its status panel; `transitionSpeed` (0 cuts)
  and `fov` apply to every flight (in and out, over to a neighbour, the fitting close-up); `reducedMotion` also keeps the
  HUD from sliding.
- In a work view, Escape, the inventory key or the Work at station key leaves, and the chat and command keys leave and
  open the chat. Chat and the inventory no longer open over the view, as at every Diegesis station.
- Network protocol 8: Diegesis opens and closes the work views, so the focus packet and the focus and release actions
  are gone; presentation events now carry their identity (dimension, station instance, a server serial), the smith and
  hand, the piece and the game time, and two new server-to-client packets carry a smith's hold on a station and the
  server's reference for the guide. 1.3.0 and 1.3.1 refuse each other at login.
- The mod's description no longer mentions the minigames 1.3.0 removed.

### Technical

- `work/station/SmithingStations` registers four Diegesis stations (`immersive_smithing:smiths_forge`, `smiths_anvil`,
  `smiths_trough`, `smiths_grindstone`): server authority, no library slots, tanks, controls or outputs (every item
  moves through Smithing's actions), turned with the block, reach 6 (the `maxStationDistance` default; the hold applies
  the configured value). `SmithingStationLogic` takes the smith's hold on the station when the view opens (reach and
  sight from the real eyes, protection, one smith per station) and gives it back when it closes; a hold the server ends
  (damage, moving away, the station gone, idling) closes the view, with the reason where there is one. Only `com.pockyl.diegesis.api` types are
  used, and only in `work/station` and `client/station`; block entities and saves never refer to the library.
- The client side is `client/station`: one Diegesis behaviour per station (the 1.3.0 pointer and keyboard controls,
  aiming through the frame's own projection), input routed from the station screen, and the scenes with the player's
  options (`StationSceneOptions`). The native `FocusController`, `WorkCamera`, `WorkFocusScreen` and `CameraMixin` are
  removed.
- `DiegesisStationGameTests`: the registration, the server's open condition, the hold taken and given back, a refused
  second smith, and every scene through Diegesis's own codec with every option set. The client pack test opens a work
  view with a real right click, plays the whole piece through the station screen (going over between stations), and
  photographs each view once its camera has arrived.

- **Libraries.** Every library call stays in one adapter package: Patchouli in `client/guide` (the book's pages are
  `GuideCard`s; `GuideNavigator` is every way in), Ponder in `client/compat/ponder` (reached only when it is loaded;
  `SmithingPonderPlugin`, the storyboards, the demonstrating smith `TutorialActorElement`, `PonderNavigation`),
  GeckoLib in `client/presentation/geo` (+ the block entities and tool items as animatables), playerAnimator in
  `client/presentation/anim`. Common code knows only Smithing's own presentation data: `WorkEvents` and
  `work/presentation` (`EventLedger`, `SmithPresence`, `SmithClip`, `SmithingKnowledge`).
- **Presentation events.** One server event per accepted outcome (`WorkEvents`), delivered to players tracking the
  station; the client takes each once (`EventLedger`, by dimension, station instance, piece and serial), waits a moment
  for a station or smith not loaded yet (bounded) and drops stale ones. A refused action never plays a success. Sounds and
  particles have one owner per event, poses another, rigs a third; mechanisms and poses read `PresentationClock`
  (the world's time, or a demonstration's scene time), and every cache is keyed by the block entity or level itself, so
  a demonstration's stations never share state with real ones at the same coordinates.
- **Assets** have editable sources and generators with `--check` modes: `art/smithing_rigs.py` →
  `tools/generate_gecko_assets.py` (rigs and clips), `art/smith_poses.py` → `tools/generate_player_animations.py`
  (56 body clips: 28 motions, full and reduced), `tools/guide/content.py` → `tools/generate_guide.py` (the book and its
  lang lines), `tools/generate_ponder_structures.py` (the demonstration benches), `tools/ponder_lang.py` (the
  demonstrations' text, exported by the client pack test) and `tools/library_coverage.py`
  (`docs/library-integration/coverage.json`: every lesson's entry, scene, profile, assets and evidence).
- **Tests.** `LibraryIntegrationGameTests`: protocol 8 encoding and bounds, exactly version 8, the ledger (repeats,
  replaced stations, bounded memory), the events of a real sword (unique rising serials, the smith and hand on every
  event, one shaping and one completion, one piece identity, a full replay refused), the guide's coverage, the atlas's
  coverage of every bundled profile and pattern, every body clip and rig bone, and the benches. The client pack test
  pages through every spread of the book (no card may draw past its page), opens every lesson through the guide's own
  Watch path, plays each to its end, requires every demonstrated beat to be valid under the rules and no packet to be
  sent, exports the demonstrations' text and checks it is in the lang files, and checks help and Back.

## 1.3.0

### Hands-on smithing: the work happens at the stations

The forge and anvil minigames are gone. Every step is now physical work at the stations, in the world, scored by the
server from what the smith actually does.

- **Pattern book and commit.** Using the forge opens the pattern book; choosing an item pins its plan beside the billet
  tray (nothing is reserved yet). Committing it with empty tongs at the tray checks everything again, reserves the metal,
  takes the exact components into the job's escrow and casts a billet. Cancelling (asked twice) hands the components back
  exactly once and releases the metal.
- **Heating.** Pump the bellows and turn the billet along the tray, cooler end over the hottest coals, until all three
  zones glow evenly in the ideal band; heat bands come from the metal (`thermal`). How well it was heated is recorded
  when it is drawn. Each holder keeps its own clock: nothing cools while a chunk is unloaded or the server is off.
  Between heats a solid-fuel fire banks for a minute instead of going out, so a piece can go back on the rest without a
  new spark.
- **Shaping.** Aimed blows on the marked parts of the piece, as many as the piece's process profile asks, with
  progressive deformation where they land. Some work needs the piece turned over; blows on cooling metal do less; a
  heavy blow (hold Left Alt) speeds rough work. There is no timer: hammers set the recovery between blows (12, 11, 10
  and 9 ticks by tier). Put the piece on the forge's reheat rest whenever it cools, without losing progress.
- **Quench.** Lower the piece into the trough, hold it through the hiss and lift it at the end cue; the window is broad,
  and lifting early keeps the progress.
- **Fitting.** Components (handles, grips, bindings) are fitted at the anvil after the quench, then the piece is
  collected. `ItemSmithedEvent` now fires when the piece is completed: after fitting for pieces with components.
- **Grindstone.** Rest the piece at the wheel, choose the aspect (its exact step and price are shown) and hold the edge
  to the turning wheel for one pass; experience is charged only when a pass completes. Engraving is voluntary: sneak-use
  the anvil with the finished piece (`signing.openAfterQuench` now defaults to off).
- **Views.** A framed **Cinematic** close-up of the station, a **Shoulder** view, or **World** view with no camera
  change. The camera never moves the player, avoids walls and falls back to a safer shot or World view; Escape, a
  movement key, damage or leaving reach ends it at once. Hands, crosshair and outline hide while focused; the station's
  status (heat in words and bands, work left, the next part) is drawn beside it.
- **Accessibility.** Every action works with the mouse or the keyboard (arrow keys choose a part, Space acts, R turns
  the piece over); hold or toggle for held actions; reduced motion (no camera blends or hammer wind-up), expanded
  numeric status, high-contrast and larger guides, colour-blind-safe bands, narration of the selected part.
- **Multiplayer.** One smith works a station at a time (claim and protection mods are respected when a hold is
  taken). A committed job stays its smith's for `work.jobPrioritySeconds` (5 minutes) after they last touch it; then
  anyone may finish or cancel it. Network protocol 6: clients send intents only (station, part, point, sequence
  number); the server checks reach and sight from the real eyes, the station instance, the hold, replays and a rate
  budget, and scores everything itself.
- **Data.** Process profiles (`data/<ns>/immersive_smithing/process_profiles/`) describe each kind of piece: its
  operations, quench and component sockets; 13 built-in profiles cover all 44 built-in anvil patterns. Workpiece profiles
  (`assets/<ns>/immersive_smithing/workpiece_profiles/`) describe how pieces deform. Recipes may name a
  `process_profile`; materials may define `thermal` heat bands. Forge patterns and the anvil patterns' strike fields are
  still read but no longer used. `/immersivesmithing process` writes the recipe-to-profile coverage report.
- **Saves.** Workpieces are schema 3. Pieces from 1.2 migrate: a forged piece keeps its forge score and is shaped again;
  a shaped one keeps both scores and only needs its quench; components are never charged twice. A record that cannot be
  read (a missing mod's item, a future version) is kept as raw data and reported, never deleted. Components a 1.2 forge
  held for an unfinished minigame are dropped at the forge once.
- **Configuration.** New server section `work` (heat preparation weight, cooling and heating rates, station hold
  timeout, job priority, destructive overheating, off by default), `tools.*BlowRecoveryTicks`,
  `trough.quenchTimeMultiplier` and `grindstone.passTicks`. The old `tools.*TimeSeconds` and
  `minigames.readyDelayMs`/`timingToleranceMs`/`maxLatencyCompensationMs` keys stay in the file but are unused;
  `maxAssistTimeMultiplier` now caps how much assistance can shorten blow recovery. New client options: camera mode,
  side, transition speed and field of view, reduced motion, work guides, expanded status, hold to act, effect volume.
- **Sounds.** Twelve new sound events (bellows, turning the billet, the fire, cold and heavy blows, turning the piece,
  fitting, stamping, the quench and its settling, the grinding wheel, a readiness cue), mapped to vanilla sounds so
  resource packs can replace them.
- New and changed text is in English; the other languages fall back to English for those lines until translated.

### Epic Knights ecosystem compatibility

- Active source recipes now resolve per route, with exact source suppression and pack policy precedence.
- Structural upgrades consume the exact decorated/enchanted base plus added metal. Knight chestplate: halfarmor + five plates (45 added steel units).
- Rational component accounting rounds the final charge up once and recoverable content down. Alternate routes, cycles, pack overrides and saved provenance cannot inflate recycling.
- Added reviewed Thirty Years War, Fletchery, Japanese Armory, Ingots Addition and separate Boomsticks release profiles.
- Server-validated native visor swaps preserve metadata; targeted hitscan/projectile adapters use the actual weapon once. Artilleries thrown weapons retain the complete stack through save/load and recovery.
- Overgeared/TerraFirma/TerraFirmaGreg bridges retain native manufacturing and quality ownership.
- Forge/JEI show complete ingredient alternatives, input-derived previews and upgrade behavior. Guide and tooltips are translated in all five languages.
- Protocol 5 includes complete preview inputs and recovery policy. Workpiece schema 2 preserves recovery separately from the metal charged; older saved pieces remain readable.
- Real-mod GameTests, isolated profiles, inventory tooling and runtime evidence are documented in `docs/compatibility/epic-integrations.md`.

### Existing update work: Epic Knights, built-in Epic Fight recipes and lighter stations

### Epic Fight

- **Built-in recipes.** Epic Fight's metal weapons now have bundled forge recipes instead of automatic detection, so
  they need no setup and work with `autoDetectEquipment` off. Daggers cost 9 units and a stick; longswords and tachis
  36 and a stick; greatswords 54 and a plank; spears 18 and three sticks; the glove 2 units of iron and two leather.
  Netherite weapons are forged from netherite in the diamond shape, without template or base weapon.
- **The uchigatana can be forged**: 36 iron, a diamond, two leather and a stick, on the katana pattern.
- **The bokken has a crafting recipe**: two planks laid diagonally and a stick.

### Epic Knights

- **Built-in support for Epic Knights and its add-ons**: Addon, Slavic Armory, Antique Legacy, Ice and Fire, Ores and
  Alloys, Dark Ages, Open Helms with Swappable Helms, Seven Kingdoms, Artilleries and Firearms and Medieval Boomsticks.
  Their metal weapons, armour and shields are forged, each on an anvil pattern of its shape, and each forge recipe
  disables only the native recipes it replaces.
- **Costs follow the mods' own recipes.** Metal components are counted once; equipment bases remain actual inputs (an armet
  consumes a barbute and 27 added steel units). Final charges round up once; recovery rounds down. Hilts, poles, leather strips, base shields and
  fittings of another metal are components.
- **Kept routes.** Gilding, darkening and other transformations, visor swaps, firearm assembly, Medieval Boomsticks'
  own smithing furnace, wooden and leather pieces and loot keep their mod's route. Transformed pieces and visor states
  keep the base piece's quality and recycling value. Relics can carry quality as loot and can't be melted down.
- **Verified integral components melt for their active-recipe content.** Fractional and ambiguous components
  are not unconditional melt sources. New metals: blacked steel and gilded steel.
- **New anvil pattern**: flail, for chain morning stars and evening stars.
- **Every item has a stated route.** The catalog gives each piece of equipment a disposition and a reason; the tested
  profiles have none without support. See [docs/compatibility/epic-integrations.md](docs/compatibility/epic-integrations.md)
  for versions, costs and upstream issues, and [docs/compatibility/INVENTORY.md](docs/compatibility/INVENTORY.md) for
  every item.
- **New server options**: `integrations.epicKnights`, `integrations.epicKnightsDisabledAddons` and
  `integrations.terraFirmaCraft` (default off: TerraFirmaCraft keeps its own metalworking).

### Quality

- **Weapons that can block** (many Epic Knights weapons) now count as weapons: their attack damage gets efficacy. A
  shield is a piece that blocks without dealing damage.

### Datapacks and API

- **`replaces` and `derived_from`** recipe fields name the native recipes a forge recipe stands in for or follows. It
  disables exactly those, and it is active only while one of them is loaded, so a pack that removes the native recipe
  removes the forge route too.
- **`sources_only`** material files add sources to a family defined elsewhere, without creating it.
- **`immersive_smithing:mod_version`** condition for data that matches one version range of a mod.
- **Coverage decisions** (`immersive_smithing/coverage`) record how equipment without a forge recipe is obtained.
- **Curated integrations** are never guessed by automatic detection: their items are forged only from bundled recipes.
- Gilding and other upgrades that add metal now inherit the base piece's recycling value.
- The compatibility report summarises inactive built-in recipes in one line per reason.

### Stations

- **All four stations rebuilt from fewer, larger boxes**: model cuboids and faces went from 37 / 222 to 10 / 44 (forge),
  27 / 162 to 8 / 41 (anvil), 11 / 66 to 7 / 32 (trough) and 11 / 66 to 7 / 38 (grindstone). Outlines and collision
  decompose into 10, 10, 5 and 10 boxes in every facing (they were 22 to 25, 32 to 36, 11 and 13). Straps and bands are painted
  on two new textures instead of modelled.
- The forge's lava and molten pool follow the new firebox and basin.

### Forge screen

- **Search by mod**: a word starting with `@` shows one mod's pieces, as in JEI (`@epicknights helmet`).

### Testing

- New GameTests for coverage, Epic Knights, station shapes and a registry dump, with Gradle profiles for Epic Knights
  alone, each add-on and the largest compatible set (`-PepicKnights`).
- The pack-test agent checks Epic Knights in the client, compares the client's synced recipes with the server's on a
  dedicated server, and measures the stations (`-PstationBenchmark=<label>`). `tools/model_preview.py --check`
  enforces the station model budgets.
- GameTests that switch server options now work on an in-memory copy of the config. Forge's config file watcher
  reloads the file on another thread after every save and could undo a switch mid-test.

## 1.1.1 — Compatibility, vanilla screens and cost fixes

### Cost fixes

- **Recycling discounted pieces.** Newly quenched equipment records the metal actually paid. Recycling is capped at
  that amount before efficiency is applied, closing the discounted-forging metal loop. The accounting survives
  crafting repairs and remakes even with quality inheritance disabled. Older pieces without a payment record keep
  their existing recycling value.
- **Empty recipe lists.** The explanation uses the smith's modified metal cost, so an affordable discounted recipe
  correctly reports a missing component or a progression gate instead of asking for more metal.
- **Jade refinement prices.** The Smith's Grindstone overlay shows server-calculated, per-player quotes including
  cost modifiers. Quotes match the held piece and station and expire when stale. Requires network protocol 3 on
  both client and server; update both sides together.

### Epic Fight and Simply Swords

- **Optional support for Epic Fight and Simply Swords**, alone or together. Their metal weapons are forged on anvil
  patterns that match their shapes: Epic Fight longswords, greatswords, tachis, daggers, spears and gloves, and every
  Simply Swords weapon type. Immersive Smithing's code never references either mod, so nothing changes when they are
  absent.
  The equipment inventory (now [docs/compatibility/INVENTORY.md](docs/compatibility/INVENTORY.md)) lists every piece
  of equipment from both mods, with its route, cost, pattern, native recipes, quality and recycling.
- **New patterns and tags.** Three new anvil patterns: twinblade, warglaive and chakram. There are 17 weapon-type tags
  (`immersive_smithing:longswords`, `katanas`, ...) that any mod can add weapons to.
- **Quality applies exactly once:**
  - in Epic Fight's vanilla and battle modes, in the main hand and the off hand;
  - to Simply Swords' attack-scaled abilities;
  - to its thrown weapons (new entity tag `immersive_smithing:weapon_scaled_projectiles`).
- **Loot-only weapons** are graded as loot and can be refined at the grindstone: Epic Fight's uchigatana, and Simply
  Swords' runic and unique weapons (new tag `immersive_smithing:quality_eligible`). Unique weapons can't be melted
  down by default. Runic weapons recycle for the netherite weapon they were made from.
- **Unchanged acquisition.** Runic upgrades, rerolls and unique weapons keep their usual way of being obtained.
- **New server options:** `integrations.epicFight` and `integrations.simplySwords`, both default on. Switched off,
  the mod is left exactly as it ships.
- **New command:** `/immersivesmithing catalog <modid>` writes the same audit for any mod in the running game.

### Recipe handling

- **Native recipes.** A native crafting or smithing-table recipe is disabled only when a forge recipe replaces that
  very recipe. Every other one is kept, and the compatibility report lists it with the reason.
- **Custom recipe types** (a recipe subclass, Simply Swords' runic reroll) are never converted or disabled.
- **The main metal is the one the item is repaired with.** A gold weapon with iron-nugget fittings is forged from gold
  with the nuggets as components. A diamond weapon with iron fittings is no longer treated as iron equipment.
- **Finished pieces in crafting recipes.** A recipe that adds metal to a finished piece grows from it (Epic Fight's
  longsword is an iron sword and two ingots). A recipe that only reshapes a piece (a sword made into a spear) is kept,
  and the result inherits the piece's quality.
- **Repeatable detection.** Detection reads the recipes as the datapacks loaded them, so a `/reload`, a config change or
  a restart gives the same result and never loses an original recipe.
- **Reworked pieces** keep their enchantments, name, lore, wear and other mods' data, as their native recipe would.
  The new recipe field `keep_base_data` (default `true`) controls this. The piece is assembled from the forge's escrow
  before any metal is charged.
- **Quality inheritance** (`inheritQualityOnCraft`) covers crafting recipes, and the crafting preview now shows the
  inherited quality before you take the piece. Smithing-table upgrades and rerolls keep the piece's quality natively,
  whatever the option says.
- **Loot quality** no longer depends on a forge recipe: `#immersive_smithing:quality_eligible` pieces are graded too.
- **Grindstone.** A piece without a grade starts from Standard, written only with a paid refinement.

### Vanilla look

- **Screens.** Every screen uses Minecraft's own look in place of the Stoneborn workshop theme: vanilla container
  panels, buttons, text fields, scrollers and slots. This covers forge selection and the forge minigame, the anvil
  minigame and the Maker's Mark, the latter now with character counters.
- **Guide.** The Smithing Guide reads like a written book: the page texture, the page arrows and "Page x of y". The
  chapter list and search sit beside it, or alternate with it on small screens.
- **JEI.** The category uses JEI's own slots and arrows.
- **Retired.** The theme's textures and classes are removed (`gui/stone.png`, `gui/slot.png`, `gui/guide.png`,
  `StonebornGui`, `StonebornJei`), and the texture checker fails if they return.
- **Layout fixes.** The forge panel shrinks to its content while forging. Recipe rows read "Costs 3 ingots · 9 ingots
  left".

## 1.1.0 — Progression hooks

- `ISmithingRecipeGate` (IMC `recipe_gate`): another mod may refuse a recipe to a smith with a reason. The Forge screen leaves it out and shows the first reason when nothing is left; the selection is refused again before any metal or auxiliary is taken.
- `ISmithingCostModifier` (IMC `cost_modifier`): adjusts the metal units the forge charges (never below one, never above the recipe's own; the minigame keeps the recipe's shape) and the experience levels a Smith's Grindstone refinement costs (never below zero). `ItemSmithedEvent.getMetalUnits()` reports what was actually charged.
- `ISmithingAssistSource` (IMC `assist_source`): per-player time at the forge and anvil, clamped to the new server setting `minigames.maxAssistTimeMultiplier` (default 1.5). No protocol change.

## 1.0.0 - unreleased

First release as Immersive Smithing, for Minecraft 1.20.1 and Forge 47.

### Modpack integration and the Maker's Mark

- **Maker's Mark.** Every quenched piece records its smith ("Crafted by"). A screen after the quench lets the smith
  title the piece and add up to three lines of inscription; sneak-use the Smith's Anvil with the piece to sign it
  later. Titles and inscriptions are stored as the vanilla name and lore, so every tooltip mod shows them, and the
  server sanitises them. Faulty work cannot be signed. New advancement and guide chapter.
- **Loot quality.** Equipment from loot tables (chests, mob loot, treasure bags) that the forge could have made is
  graded, Standard-only by default (`lootQuality.mode`: `OFF`, `STANDARD`, `RANDOM`; `excludedLootTables`).
- **Quality inheritance.** A crafting or smithing-table recipe that turns one graded piece into another keeps the
  quality, the mark, the title and the inscription (`inheritQualityOnCraft`).

#### Compatibility

- **Consumed-equipment auxiliaries** (`"consume_equipment": true`) and a per-material `upgrade_policy`: `shape`
  (today's netherite rule) or `addition` (pay the addition, rework the base piece). Smithing-table upgrades whose
  base has no metal shape of its own (loot weapons, cloth robes) are no longer skipped: they use `addition`.
- **Crafting upgrade chains**: a recipe that reworks a piece the forge makes with more metal (Botania terrasteel
  armour) becomes a smithing recipe with the base consumed.
- **Predominance rule**: recipes with fewer metal slots than components and under one ingot of metal are skipped.
  Reworking equipment without any metal is no longer reported as skipped.
- **Pack metals**: Cataclysm (black steel, ancient metal, witherite, cursium, ignitium), Ice and Fire dragonsteel,
  Spartan Fire dragonsteel weapons (all 24 types, generated), Iron's mithril and pyrium, Botania's three metals and
  MCA's rose gold, with names, tints, melt rules and policies. Iron's cloth wizard sets, Ars Nouveau robes, Ice and
  Fire sheep armour and elytra-like items are tagged non-smithable. Fire Sticks, Lit It Up and Hardcore Torches fire
  starters ignite the forge; `#forge:coal_coke` is fuel.
- **`ItemSmithedEvent`** on the Forge bus for progression mods and KubeJS; the vanilla `ItemCraftedEvent` is fired
  at the quench as well (`integrations.fireVanillaCraftEvent`).
- **Jade** overlays for the forge, anvil, trough and grindstone.
- Villagers also sell forged silver (Ice and Fire) and black steel (Cataclysm) gear when those mods are present.
- The compatibility report starts with a coverage table per mod and marks recipes that rework a base piece.

### Renamed from Ote's Smithing

This mod was previously called Ote's Smithing (builds 1.0.0 and 1.1.0, mod ID `otes_smithing`). Everything from
those builds is included here, and version numbering starts again at 1.0.0.

- The mod ID and datapack namespace are now `immersive_smithing`, the command is `/immersivesmithing`, the Java
  package is `com.otectus.immersivesmithing` and the jar is `immersive-smithing-1.0.0.jar`.
- **Not compatible with Ote's Smithing worlds or datapacks.** Its stations, tools, workpieces and item quality data
  do not carry over. Datapacks must use the `immersive_smithing` namespace and `data/<namespace>/immersive_smithing/`
  folders. The config files are now `immersive_smithing-server.toml` and `immersive_smithing-client.toml`.
- Remove the Ote's Smithing jar when installing this version; the two mods would otherwise both load.

### Smithing

- Four stations: the Smith's Forge melts metal, the Smith's Anvil shapes it, the Smith's Trough quenches it and the
  Smith's Grindstone refines finished equipment for experience levels.
- Smithing Tongs and Smithing Hammers in stone, iron, diamond and netherite. Higher tiers give more minigame time
  and durability, never extra quality.
- Forge minigame (timing on a sweeping marker) sets the Forge score and durability. Anvil minigame (strikes on
  closing rings) sets the Anvil score and efficacy: attack damage, mining speed or armor.
- Quality labels Crude, Standard, Fine and Masterwork; Faulty items when the anvil timer runs out.
- Material families measured in units (nugget 1, ingot 9, block 81); built-in iron, gold, copper and netherite,
  optional definitions for common modded metals, and automatic families from `forge:ingots` tags.
- Metal equipment can be melted back into the forge, recovering its metal.
- Netherite equipment is forged directly from netherite, and lava is the only heat that melts it.
- Hoppers and pipes can load forges and fill troughs; comparators read both. Minigames and quenching always need a
  player.
- The Smithing Guide in-game book, nine advancements, and Toolsmith, Weaponsmith and Armorer trades.

### Compatibility

- Automatic detection turns single-metal crafting recipes for weapons, tools, armor and metal shields from any mod
  into smithing recipes and disables the crafting recipe.
- Built-in Spartan Weaponry recipes and anvil patterns for every metal weapon of all 24 types. Thrown weapons keep
  their quality, and arrows and bolts take the quality of the bow or crossbow that fires them.
- Metal shields no longer need their wooden base shield.
- Smithing-table upgrades whose result can be smithed, modded netherite gear included, are forged from the metal
  instead. Armor trims are untouched.
- Optional JEI category for every smithing recipe.
- Datapack formats and a Java/IMC API for materials, recipes, recycling values, anvil patterns, efficacy and shield
  handlers ([docs/API.md](docs/API.md)).

### Presentation

- Custom station models with four rotations and matching collision shapes. Finished artwork for every tool tier,
  loaded tongs, hot workpieces, the guide and station items.
- Stations show their contents: billets and fuel in the forge, animated molten metal, heated stock on the anvil and
  the water level in the trough.
- Strike and grinding sparks, ignition embers, and quench splashes and steam. Tongs thrust and hammer strikes are
  animated in first and third person.
- Framed recipe and minigame screens, a parchment guide, a matching JEI category and clearer quality tooltips.
- Client options for numeric quality scores, reduced screen shake and flashes, particle amount, high-contrast
  minigames, larger or colorblind-safe targets and timing cue sounds. None of them widen scoring windows.

### Multiplayer

- Minigames are server-authoritative: clients send only their inputs, and the server checks timing with bounded
  latency compensation and calculates the scores.
- Only one player can work on an anvil's workpiece at a time. Components set aside for a forging are held by the
  forge and leave it exactly once: used on completion or returned on cancellation. If the forge's chunk unloads
  first, they drop at the forge when it loads again.

### Known issues

- Sounds reuse vanilla sound events; there is no custom audio yet.
