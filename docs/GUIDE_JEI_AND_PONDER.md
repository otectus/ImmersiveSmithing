# Guide, JEI, Ponder, and Jade

Immersive Smithing integrates tightly with **Patchouli** (required), **JEI** (optional), **Ponder** (optional, client), and **Jade** (optional) so you can inspect live server recipes, heat bands, controls, and visual demonstrations right in game.

## The Smithing Guide (Patchouli)

The first time you obtain any **Smithing Tongs** or **Smithing Hammer**, you unlock *The Trade* advancement and receive a **Smithing Guide** automatically (controlled by `guide.grantGuideBookAutomatically`). You can also craft extra guides from a **Book** + **Coal or Charcoal**, or buy one from a Toolsmith or Armorer for 1 Emerald. Since `1.3.4`, right-clicking a handheld **Smithing Guide** in your main hand opens the Patchouli book directly both in the air (wired via `ClientBridge` on both loaders) and when aimed at any smithing station (`SmithsForgeBlock`, `SmithsAnvilBlock`, `SmithsTroughBlock`, `SmithsGrindstoneBlock` pass main-hand guide clicks straight through without inserting into station slots or triggering World-view focus interception).

![Open Patchouli Smithing Guide book displaying step-by-step diagrams and Ponder button](/screenshots/docs/immersive-smithing/smithing-guide-ponder-book.webp "Integrated Patchouli Smithing Guide pairs reference chapters with optional Ponder tutorials.")

### Live server-synced pages

Instead of static text that goes stale in modpacks, the Smithing Guide renders live cards synced from the server (`KnowledgePacket` + client recipe manager), labeled **This server** (or **Example** before joining a world):

- **Recipes:** Live recipe cards showing exact metal unit costs, components, process profiles, and which crafting recipes were replaced.
- **Material families & heat bands:** Dynamic material cards listing valid ingots/nuggets/blocks, required fuel tags (such as lava-only metals), and exact workable/ideal heat bands.
- **Process Atlas:** Interactive cards and browser covering all 15 built-in process profiles (plus any custom datapack profiles), listing every anvil operation, face, order, socket, and quench duration.
- **Quality & Refinement:** Live quality multiplier bounds, Faulty penalties, and Grindstone XP formulas matching the server's config.
- **Live Server Settings & Controls:** Shows the server's active forge, trough, tool, automation, signing, casting, and integration rules, alongside your own current remapped key bindings and troubleshooting pages (including *"Where did my piece go?"* for occupied reheat rests and tongs unloading).

### Third-party Patchouli guidebooks (`1.3.6+`)

When another mod's Patchouli guidebook (such as Botania's *Lexica Botanica* or Iron's Botany's *Chronicle of the Green Mage*) references a `minecraft:crafting` or `minecraft:smithing` recipe that Immersive Smithing has replaced with an active Smith's Forge route (`PatchouliReplacedRecipes`):

- **Inline Smith's Forge summary cards:** Instead of leaving a blank or broken recipe slot on the book page, Patchouli renders an inline Smith's Forge summary card showing the forged output item, exact metal unit cost and material family, and interactive auxiliary component tooltips.
- **Restored search & lookup:** Replaced outputs remain indexed on their book entries so Patchouli's item search and in-book lookup links continue working normally.
- **Clean startup logs:** False-positive missing-recipe warnings during book loading are suppressed for recipes cleanly redirected to the Smith's Forge.

### Contextual Help (`H`)

Press **`H`** (the *Smithing help* key, scoped via `STATION_HELP` so it only activates at a focused/looked-at station or while a smithing refusal notice is on screen, avoiding global key conflicts):

- **At a station (Cinematic or World view):** Opens the Smithing Guide directly to the page explaining the station or part you are aiming at — or, if a refusal/warning notice recently appeared on screen (such as "Too cold" or "Wrong fuel"), opens the exact troubleshooting page for that message.
- **In the Pattern Book or Maker's Mark screen:** Click the **`?`** button in the top-right corner to jump straight to that screen's guide entry.

If you were holding a workpiece in the trough or holding an edge against the grindstone when pressing Help, the held action stops safely and the camera smoothly exits back to your eyes before opening the book.

## Ponder Demonstrations (Create / Ponder)

When **Ponder** (`1.0.91`, bundled with Create `6.0.8` on Forge `1.20.1`; or `1.0.69` paired with Flywheel `1.0.7` on NeoForge `1.21.1`) is installed on the client:

- **Watch buttons:** Every major topic in the Smithing Guide (and the Pattern Book's top-right `▶` button) includes a **Watch** button that opens an animated Ponder scene built on real station benches and returns to your exact guide page when closed.
- **Hold `H` to Watch:** Holding the help key (`H`) for `0.6` seconds (`12` ticks) at a station launches its Ponder lesson instead of the book page.
- **41 Lessons total:** `26` catalog lessons grouped across `6` topics (*First Workshop*, *Forge*, *Shaping*, *Quenching & Fitting*, *Refinement*, *Recovery*) plus `15` **Process Atlas** lessons demonstrating every built-in shape family.
- **Client-only & zero-packet:** Demonstrations run strictly on the client, send zero packets to the server, and never interfere with real stations even at matching coordinates.

## JEI Integration

With **Just Enough Items (JEI)** installed:

- **Dedicated `Smithing` category:** Inspect any smithing recipe (both bundled and automatically detected ones). Each entry displays:
  - Input metal items/tags and exact unit cost,
  - Auxiliary components (`count` and whether a base equipment stack is consumed),
  - The station flow (**Smith's Forge -> Smith's Anvil -> Smith's Trough**),
  - The Anvil Pattern name (and `(detected)` tag for auto-generated recipes),
  - Forge Score and Anvil Score reminders.
- **Clean recipe book:** Vanilla and modded crafting/smithing-table recipes disabled by Immersive Smithing are hidden from JEI automatically so you are never misled by inactive recipes.
- **Work-view lookups:** While hovering an item on the hotbar, the tool bar, the pinned forge drawing, the finished anvil output, or the grindstone rest inside a focused Work View, JEI's **Show Recipe (`R`)** and **Show Uses (`U`)** keys open JEI directly over the Work View and return you to the station when you press `Esc`. *(Note: When a workpiece on the Smith's Anvil can still be flipped, `R` prioritizes flipping the piece.)*
- **Station & compatibility info pages:** Station blocks, tongs, hammers, Open Helms visors, and Epic Knights of the Seven Kingdoms unique relics all include dedicated JEI info pages explaining casting, refinement, or native acquisition rules.

## Jade Overlays

With **Jade** installed on both sides, looking at any smithing station displays live server-verified information:

- **Smith's Forge:** Active metal family, molten/reserved/deposit units vs capacity, pinned plan, current billet or lower front reheat-rest item and heat band (even when the molten basin is empty), unreadable slot warnings, castable ingot/nugget amounts, burning/lava status, and solid fuel count.
- **Smith's Anvil:** Current workpiece target, stage, shaping progress `%`, coolest zone heat band, remaining fitting sockets, finished output item waiting for collection, and lock warning if another smith is using it.
- **Smith's Trough:** Quenches remaining (`mB / capacity`) and live quench percentage while a piece is submerged.
- **Smith's Grindstone:** Resting piece, selected aspect (**durability** vs **efficacy**), current → projected score (`X → Y/100`), grade tier, effective lifespan or effectiveness `%`, neutral `50/50` Standard starting note for ungraded gear, `100/100` cap or Faulty/ineligibility reason, and your exact per-player XP level cost for the next pass (reflecting any `ISmithingCostModifier` discounts).
