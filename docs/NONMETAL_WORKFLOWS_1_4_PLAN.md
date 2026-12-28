# Optional Stone & Gemstone Workflows — Staged 1.4.0 Design Milestone

> **Status:** Staged `1.4.0` feature milestone (scoped separately from `1.3.6` core workpiece stability).
> **Core Rule:** Stone, flint, diamond, and other nonmetal materials are **never** represented as molten metal, never poured into the Smith's Forge basin, never reheated or quenched, and keep their native crafting recipes enabled by default unless a server or modpack explicitly opts in.

## 1. Motivation & Design Boundaries

Community feedback shows clear interest in hands-on crafting for **stone** and **diamond/gemstone** equipment, alongside confusion between workshop tool tiers (`Stone` / `Iron` / `Diamond` / `Netherite` Smithing Tongs and Hammers) and forgeable molten metals (`iron`, `gold`, `copper`, `netherite`, `steel`, etc.).

To answer that demand without breaking early survival or metallurgical realism:
1. **No molten stone or molten gems:** Nonmetal workflows share Immersive Smithing's server-authoritative `ProcessProfile` / `WorkLeases` / `WorkpieceTransfer` / `QualityData` / `WorkView` presentation architecture, **not** `MaterialRegistry` molten units, forge heating, or metal recycling.
2. **Opt-in recipe replacement (`false` by default):** Vanilla crafting recipes for stone and diamond gear remain active by default (`nonmetal.enableStoneWorkflow = false`, `nonmetal.enableGemWorkflow = false`, `nonmetal.replaceNativeStoneRecipes = false`, `nonmetal.replaceNativeDiamondRecipes = false`). If a required profile or station is disabled or absent, native recipes remain untouched.
3. **Standalone first, pack-coordinated second:** Standalone survival progression works without any external mod; when paired with **Immersive Jewelry** or **Runecraft RPG**, nonmetal workflows yield cleanly to jewelry-owned gem-cutting routes and never consume or suppress third-party gem recipes unless explicitly configured.

---

## 2. Early-Survival Stone Knapping & Fitting Workflow (`1.4.0-M1`)

### Progression & Station Access
- **Zero metal gatekeeping:** Must be obtainable on Day 1 before smelting a single iron ingot.
- **Station:** **Knapping Block** (crafted from `2x` any `#minecraft:logs` + `2x` `#minecraft:stone_crafting_materials`, or performed directly on a flat stone work block) + handheld **Striker Stone** (flint or cobblestone).
- **Inputs:** Exact ingredient parity with the native recipe (`#minecraft:stone_tool_materials` / `#forge:cobblestone` / `#c:cobblestones` + auxiliary handle/haft sticks). No unit reservoir and no fuel.

### Gameplay Loop (Pure Minecraft Gameplay Abstraction)
1. **Select & Stage (`KNAP_COMMIT`):** Place raw stone count + reserve auxiliary handle sticks into single-owner station escrow (reusing `AuxAllocation` and `WorkpieceTransfer` single-ID ownership).
2. **Knapping Operations (`ProcessProfile` family `nonmetal/stone_*`):**
   - Uses 2–3 unheated shaping operations on the stone blank (`spall_edge`, `flake_face`, `notch_tang`) with normal/heavy strikes—**no thermal decay, no reheat rest, and no trough quench**.
   - Overworking chips the stone edge (reducing Efficacy / Durability score within standard `0–100` bounds; never destroys the blank by default).
3. **Hafting / Fitting (`FIT`):** Attach reserved sticks/bindings directly on the Knapping Block (or Smith's Anvil if present) to produce the finished Stone tool with standard `QualityData` and `MakersMark`.
4. **No metal recycling:** Worn stone tools cannot be melted in the Smith's Forge and carry no `RecyclingData`.

---

## 3. Gemstone & Diamond Cutting / Fitting Workflow (`1.4.0-M2`)

### Progression & Station Access
- **Station:** **Lapidary Wheel** (or an optional **Lapidary Attachment / Mode** paired with the workshop row; crafted from Smooth Stone, Iron Ingots, Copper Ingot, and Sand/Quartz grit so Copper has an additional standalone workshop role).
- **Inputs:** Exact gem count from the native recipe (`#forge:gems/diamond` / `#c:gems/diamond`, or datapack-defined modded gem equipment families) + auxiliary hafts, bindings, or setting mounts. Never cast, melted, or heated.

### Gameplay Loop (Pure Minecraft Gameplay Abstraction)
1. **Mount Blank (`GEM_MOUNT`):** Reserves exact gem items and auxiliary fittings into a single-UUID `NonmetalWorkpiece` component/tag (`immersive_smithing:nonmetal_workpiece`, schema-isolated from `HeldWorkpiece` so metal stations reject it cleanly).
2. **Facet & Polish Operations (`ProcessProfile` family `nonmetal/gem_*`):**
   - Controlled wheel/chisel passes across facet zones (`rough_table`, `align_bevel`, `polish_edge`) with distinct crystalline audio and particle feedback.
   - Precision and pass control determine **Durability** (structural cleavage resistance -> wear scaling) and **Efficacy** (edge acuity -> mining speed / attack / armor).
   - Optional configurable XP or abrasive grit cost on high-tier gem assemblies.
3. **Setting & Fitting (`FIT`):** Seat the cut gem head or plates onto hafts/linings to assemble the finished Diamond (or datapack gem) equipment.
4. **Refinement & Coexistence:**
   - Finished gem equipment carries standard `QualityData` and can be honed on the **Smith's Grindstone** under existing XP rules.
   - **Immersive Jewelry & other gem mods:** Gem items without equipment tool/weapon/armor recipes, and any namespace listed in `nonmetal.externalGemOwners` (defaulting to `["immersive_jewelry", "silentgear", "tconstruct", "tetra"]`), remain 100% under their native mod's ownership.

---

## 4. Architecture, Persistence & Verification Requirements for `1.4.0`

| Area | Contract |
| --- | --- |
| **Data Schema** | `data/<modid>/smithing_nonmetal_recipes/*.json` and `nonmetal_profiles/*.json`; distinct from `MaterialRegistry` so molten unit accounting cannot mix with count-based stone/gem blanks. |
| **Single Ownership** | Every in-progress blank carries a unique `UUID` routed exclusively through `WorkpieceTransfer`, passing the exact `WorkpieceIntegrityGameTests` single-owner and save/reload invariants. |
| **Loader Parity** | Forge `1.20.1` NBT (`immersive_smithing.NonmetalWorkpiece`) and NeoForge `1.21.1` typed `DataComponentType<NonmetalWorkpiece>` (`ModDataComponents`), singular vs plural datapack folders, zero client classloading on dedicated servers. |
| **UI & Discovery** | Dedicated JEI category (`Stone Knapping` / `Gem Cutting`), Jade station overlay, Smithing Guide chapter + live server cards, `HelpTopics` refusal anchors, and Ponder demonstrations. |
| **Runecraft RPG Balance** | Validated first in standalone vanilla survival, then in an isolated Runecraft RPG profile so early stone access, mid-game iron/steel forging, and late-game diamond/netherite routes remain balanced. |
