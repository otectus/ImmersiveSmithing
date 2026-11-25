# Immersive Smithing — full Patchouli, Ponder, GeckoLib and playerAnimator integration

**Implementation handoff · 15 November 2026**

**Repository:** https://github.com/otectus/ImmersiveSmithing  
**Reviewed baseline:** `main`, commit `312019595fd2f585ec59bb9bc620e9cab8d2e831`  
**Baseline release:** Immersive Smithing 1.3.0  
**Target:** Minecraft 1.20.1, Forge 47.4.23, Java 17

## 1. Assignment and finished experience

Implement all four integrations as a coherent release. Deliver production code, finished animation assets, a complete in-game manual, a full Ponder tutorial collection, migration support, documentation, and verification. Adding dependencies, empty adapters, a demonstration scene, or one animated hammer does not complete this assignment.

The player should be able to read the Smithing Guide, watch the exact operation demonstrated, close it, and recognize the same workstation, tool motion, material changes, and feedback in the world. Another player watching the smith should see corresponding body and tool movements. Controls must remain responsive, including when an animation is interrupted.

Give each library a clear responsibility:

| Library | Responsibility in Smithing |
| --- | --- |
| **Patchouli** | The complete Smithing Guide: reference, recipes, material behavior, controls, troubleshooting, and links to demonstrations. |
| **Ponder** | Short, replayable demonstrations of every workstation and every distinct process family. |
| **GeckoLib 4** | Authored workstation mechanisms, tool articulation and local work-scene rigs, combined with Smithing’s procedural workpiece rendering. |
| **playerAnimator** | The smith’s visible body movements, with correct hands, interruption, blending and multiplayer playback. |
| **Existing Smithing systems** | Crafting rules, input, camera, reach checks, ownership, accounting, workpiece deformation, heat, quality, completion and persistence. |

This is a presentation, teaching and integration project. Preserve the 1.3.0 crafting rules and player effort. Do not reintroduce the old forge/anvil minigames, add animation-driven timing requirements, or replace the functional pattern-selection interface with a guidebook.

Use these defaults without waiting for another design decision:

- Implement directly in Immersive Smithing. Keep adapters small and organized; extracting a shared Immersive-series library is outside this task.
- Provide the complete experience in the standard client installation.
- Keep the existing registered items, blocks, block entities, recipe identifiers, workpiece format and quality semantics.
- Use standalone Ponder. Create itself is not a requirement.
- Use playerAnimator for the selected Forge 1.20.1 target. Isolate it behind an adapter so a later port can change animation backends.
- Add no unrelated UI, particle, camera or animation dependency.
- Produce finished Minecraft-style art and animation. Reuse and improve the existing materials and silhouettes; avoid replacing the workshop with an unrelated visual style.

### What “full” means

All four stations, all four hammer/tongs tiers, all three work views, both dominant hands, local and remote players, all 25 existing guide subjects, and all 13 bundled process profiles are covered. Modded equipment must continue through the same data-driven systems. Tutorials must explain both the successful path and recoverable mistakes.

This document distinguishes inspected behavior from proposed implementation. New class names and asset names below are suggested Smithing-owned names, not claims that those classes already exist in a library.

## 2. Start from the current code

The reviewed tree already contains the hands-on overhaul. Its workflow is:

1. Pin a recipe in the forge’s pattern book.
2. Commit at the tray; reserve metal and escrow exact components.
3. Heat the billet across three zones with bellows and turning.
4. Draw it with tongs and shape it on the anvil.
5. Flip and reheat as necessary without discarding work.
6. Lower into the trough and lift after quenching.
7. Fit required components, then collect the result.
8. Optionally refine the finished item at the grindstone.

The baseline uses network protocol **6** and workpiece schema **3**. The available stages are `BILLET`, `SHAPING`, `SHAPED`, `QUENCHING`, `COOLED`, and `FITTING`. A finished item is an output stack; do not invent a new persisted completion stage merely to drive an animation.

Read the current checkout before editing. If its HEAD differs, compare it with the reviewed commit and adapt the plan to the new code. Never revert intervening changes to match this document.

### Source map

Java paths below are relative to `src/main/java/com/otectus/immersivesmithing/`.

| Existing location | Integration work |
| --- | --- |
| `client/ClientSetup.java` | Register client adapters, renderers, resource reload listeners and tutorial plugin once. |
| `item/SmithingGuideItem.java`, `client/ClientHooks.java` | Route the existing guide item and chapter-opening calls into Patchouli. |
| `guide/GuideData.java`, `client/screen/GuideScreen.java` | Migrate all guide subjects and numeric chapter links; retire the replaced presentation. |
| `event/CommonEvents.java` | Preserve one-time guide granting and server data synchronization. |
| `client/screen/PatternBookScreen.java` | Keep operational recipe selection/casting; add relevant help and demonstration entry points. |
| `client/screen/MakersMarkScreen.java` | Keep inscription workflow and add contextual help. |
| `client/work/FocusController.java`, `WorkCamera.java` | Keep camera ownership and implement safe transitions to/from documentation. |
| `client/work/SceneTools.java` | Reuse precise contact targeting; replace overlapping visual motion with the coordinated rig. |
| `client/work/WorkEffects.java`, `client/ClientPacketHandler.java` | Introduce one presentation dispatcher while preserving accepted-event effects. |
| `client/work/WorkpieceRenderer.java`, `WorkpieceShape.java`, `BladeWorkpieceModel.java`, `WorkpieceVisuals.java`, `HeatColors.java` | Keep procedural geometry, shape families, heat zones and final silhouette handling. |
| `client/renderer/Smiths*Renderer.java`, `StationModels.java`, `TongsItemRenderer.java` | Hybrid GeckoLib rendering; remove only the static/moving parts actually replaced. |
| `client/HammerClientExtensions.java`, `TongsClientExtensions.java`, `mixin/client/HumanoidModelMixin.java` | Resolve first-/third-person ownership and remove duplicate pose application. |
| `work/SmithingActionService.java`, `WorkLeases.java`, the four station action classes | Preserve validation, leases, sequence budgets and authoritative transitions. |
| `work/WorkEvents.java`, `network/packet/WorkEventPacket.java`, `network/ModNetwork.java` | Versioned presentation synchronization and event deduplication. |
| `recipe/`, `work/ProcessProfiles.java`, `ProcessResolver.java`, `ThermalRules.java`, `QuenchRules.java` | Supply accurate reference/tutorial data through read-only views. |
| `src/gameTest/`, `src/packTest/`, `tools/visual-test/`, `tools/packtest/` | Extend existing regression, client, multiplayer and modpack verification. |

Read `docs/API.md`, `docs/cinematic-overhaul/MIGRATION.md`, `docs/cinematic-overhaul/REPORT.md`, and `docs/visual-refinement/README.md`. Also inspect applicable repository instructions.

**Verification provenance:** the reviewed commit message reports 149 GameTests and a client smoke test. It explicitly says the two-client and Ultima gates were not rerun after the final visual refinement. Those are historical repository claims, not verification of this integration. This handoff was produced by static source review and library research; no new build or gameplay test has been run for it.

## 3. Dependencies, versions and distribution

### 3.1 Starting pins

Use these published/documented versions as the initial reproducible development matrix. Resolve their actual artifacts, inspect their embedded metadata and compile against those artifacts before finalizing version ranges.

| Component | Starting version | Development artifact |
| --- | --- | --- |
| Patchouli | `1.20.1-85-FORGE` | `vazkii.patchouli:Patchouli:1.20.1-85-FORGE`; use its `:api` classifier for compilation. |
| Ponder | `1.0.91` | `net.createmod.ponder:Ponder-Forge-1.20.1:1.0.91` |
| Flywheel, needed by Ponder | `1.0.5` | `dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.5` |
| GeckoLib | `4.8.4` | `software.bernie.geckolib:geckolib-forge-1.20.1:4.8.4` |
| playerAnimator | `1.0.2-rc1+1.20` | `dev.kosmx.player-anim:player-animation-lib-forge:1.0.2-rc1+1.20` |

Patchouli’s current 1.20.1 source branch has a higher development build number than the published release checked here. Do not select an unreleased snapshot by reading that number. Use the release artifact/source tag.

Ponder and Flywheel pins come from the official Forge 1.20.1 development configuration. They are a starting pair, not a claim that the entire Smithing/modpack combination has already been tested. GeckoLib must remain on its **4.x API** for this implementation.

Use the official Maven repositories:

- Patchouli: `https://maven.blamejared.com`
- Ponder and Flywheel: `https://maven.createmod.net`
- GeckoLib: `https://dl.cloudsmith.io/public/geckolib3/geckolib/maven/`
- playerAnimator: `https://maven.kosmx.dev/`

Keep repository content filters where practical. Pin versions in `gradle.properties`. Do not add dynamic `+` versions or unreviewed snapshots.

Patchouli’s documented Forge arrangement is `compileOnly fg.deobf(...:api)` plus `runtimeOnly fg.deobf(...)`. Use ForgeGradle-deobfuscated dependencies for the mod artifacts. Ponder’s official setup also exposes a separate Flywheel API artifact; add it to compilation only if the selected Ponder/API surface requires it. Smithing does not need to implement a Flywheel rendering backend.

Check GeckoLib’s resolved POM and release instructions for its math-library requirement on this Minecraft branch; supply `com.eliotlash.mclib:mclib:20` if required and absent. Account for the libraries’ own bundled/transitive dependencies rather than copying the entire Create dependency example. Create, Registrate, Fabric ports and BendyLib are not automatically requirements of this task.

### 3.2 Runtime policy

Implement and test this side policy:

| Dependency | Client | Dedicated server |
| --- | --- | --- |
| Patchouli | Required | Required for the chosen shared book registration/data setup. |
| GeckoLib | Required | Required because common block-entity/item classes will implement its animatable interfaces. |
| Ponder | Required | Not required by Smithing; no Ponder classes in common initialization or networking. |
| Flywheel | Required through Ponder | Not required by Smithing. |
| playerAnimator | Required | Not required by Smithing; server sends library-independent presentation state. |

Use side-aware dependency declarations. Confirm that the selected published libraries and Forge handshake permit this minimal server installation. Test both the minimal server set and the common pack arrangement with all libraries installed. If a published artifact imposes an additional server requirement, document the verified reason and align metadata and installation instructions; never leave a class-loading failure as a user discovery.

Declare the actual mod IDs `patchouli`, `ponder`, `flywheel`, `geckolib`, and `playeranimator` as appropriate. Match metadata ranges to the tested runtime versions, which need not be textually identical to Maven coordinates. Start with a narrow proven matrix and widen only with evidence.

Publish these as ordinary external dependencies. Do not shade, relocate, or embed private copies of the animation libraries. This also avoids multiple playerAnimator instances in a pack.

### 3.3 Existing development profiles

The baseline already mentions GeckoLib, playerAnimator and Patchouli in compatibility-test dependency lists. Those entries are not an authored Smithing integration.

Promote them to the main integration configuration and remove duplicate resolutions from profiles such as Medieval Boomsticks, Better Combat and TerraFirmaCraft. Inspect `remapDevMods` and its generated `build/devmods` output: a common Maven dependency plus a copied profile jar must not leave two versions in a run.

The project already configures mixin refmap remapping. Preserve that configuration and verify both development and production jars; avoid pasting a second conflicting setup.

### 3.4 Create coexistence

Prove two configurations:

1. Smithing + the selected libraries, **without Create**.
2. Smithing + those libraries + a compatible Forge 1.20.1 Create 6.x build.

Verify that the launcher/Forge resolves one compatible Ponder and Flywheel, including where Create supplies embedded dependencies. Do not copy Create’s old internal Ponder packages.

Older Create 0.5.x installations use a different dependency generation. Investigate any actual supported-pack requirement before claiming compatibility. If the selected standalone Ponder/Flywheel pair cannot coexist with an older Create line, state the exact unsupported combination in release notes and provide clear dependency diagnostics. Never install two incompatible Flywheel versions or silently omit the requested tutorials.

## 4. Shared presentation architecture

### 4.1 Keep one source of truth

Introduce a small client presentation coordinator, for example `client/presentation/SmithingPresentation`, with adapters for GeckoLib and playerAnimator. Keep tutorial data and guide navigation in separate packages.

A useful division is:

- **Authoritative gameplay:** existing server action services, station state and workpiece data.
- **Read-only presentation snapshots:** semantic station/actor state, animation phase, contact and identity.
- **Presentation coordinator:** event ordering, prediction reconciliation, lifecycle and effect ownership.
- **Render adapters:** GeckoLib work rigs, playerAnimator player layers, existing procedural geometry.
- **Knowledge adapters:** Patchouli pages and Ponder demonstrations built from read-only data.

Do not pass library animation controllers into common recipe or workpiece classes. Common state must use Minecraft/Smithing identifiers and simple data types, not client renderer objects.

Suggested local interfaces such as `StationVisualState`, `SmithPoseDriver`, `SmithingKnowledgeView`, and `TutorialPresentationContext` may be introduced where they remove duplication. Avoid a general-purpose plugin framework.

### 4.2 Ownership table

| Visual concern | Sole owner |
| --- | --- |
| Focused camera position, obstruction handling, FOV and restoration | `FocusController` / `WorkCamera` |
| Server outcome, cost, heat, shaping, quench, fitting and result | Existing server systems |
| Workpiece deformation and heat-zone shading | Existing procedural workpiece renderer, called by a shared render path |
| Bellows, wheel and tool articulation | GeckoLib adapter |
| Precise local tool trajectory/contact | Smithing work rig with GeckoLib assets and procedural target correction |
| Visible player torso/arms | playerAnimator adapter while its Smithing layer is active |
| Accepted impact sounds, sparks and completion feedback | One coordinated effect dispatcher |
| Demonstration time and replay state | Ponder presentation context |

A bone must have one transform owner per phase. A keyframe and a procedural modifier may be composed deliberately, but their order and coordinate spaces must be defined. Two render paths must never draw the same tool or workpiece in one view.

### 4.3 Event and state synchronization

The existing `WorkEventPacket` includes station position, type, actor entity ID, client action sequence, coordinates, strength and an extra integer. It does **not** contain every identity/time field needed for robust long-lived observer animations.

Audit and extend the protocol deliberately:

- Identify station state by dimension, block position and existing station instance ID.
- Identify an active work session/job and its visual revision without changing saved workpiece identity.
- Identify the actor reliably across entity replacement; use UUID plus a validated currently resolved entity where appropriate.
- Carry the actual acting hand and semantic action where they cannot be derived safely.
- Include a server-time basis or phase information for continuous poses and late observers.
- Validate bounded values and enums. Never accept arbitrary animation resource paths, vectors, or timing instructions from an untrusted client.
- Preserve actor action sequence correlation, but do not treat a client-local sequence as a globally unique event ID.
- Use a server event/revision identity to deduplicate repeated events. Include dimension, station instance and session generation in cache keys.

If adding fields/packets changes the wire contract, increment protocol **6 to 7**, or the next free protocol if the branch has advanced. Update both endpoints, documentation and mismatch tests. Do not retain protocol 6 with an incompatible encoding.

Use transition packets for one-shot actions and compact snapshots for continuous state. Reuse existing block-entity synchronization whenever it already supplies what is needed. Add a bounded S2C pose/state snapshot only for missing actor state. Do not broadcast poses every render frame, synchronize bone transforms, or send an entire inventory/NBT payload to animate a hand.

For a player or chunk that starts being tracked mid-action, send/derive the current persistent pose and phase. Resume a live grinding/carrying/immersed state; do not replay an old strike or every event since the job began. Snapshot distribution must cover observers tracking the actor as well as the station where necessary.

Handle packets arriving before their actor or block entity exists with a short, bounded pending queue. Drop expired, wrong-dimension and wrong-instance events without loading chunks.

### 4.4 Prediction and impact

Keep immediate local anticipation for responsive input. The existing `SceneTools` separates predicted hammer motion from accepted impact effects; retain that principle.

1. Local input may begin a wind-up associated with its action sequence.
2. The server independently validates the intent and resolves gameplay.
3. An accepted event reconciles the pending motion and produces one impact.
4. A refusal/timeout cancels or retracts the anticipated action without successful sparks, deformation or success audio.
5. Remote observers play only accepted actions or authoritative continuous state.

A slow packet must not block the server waiting for a client animation. An animation callback must never send a second crafting action, consume items, award XP or complete a recipe.

Preserve the existing hammer feel as a starting point: the source uses a 110 ms wind-up, 70 ms downstroke, bounded anticipation hold and 160 ms rebound. Convert into the adapter’s time domain carefully rather than rounding away the contact. Tune visuals against the existing recovery limits; do not rebalance server timing to fit an asset.

For delayed accepted hits, allow a bounded visual catch-up or shortened approach and one contact cue. Do not replay a full old wind-up after the next action is already underway. Use pause-aware game/presentation time, not an unbounded wall-clock clock that advances across pauses or world switches.

### 4.5 Lifecycle and interruption

Reset the relevant visual state on:

- focus exit, movement away, invalid reach or line of sight;
- lease loss, job replacement/cancel, station replacement or block removal;
- held-tool changes, incompatible hand use, death, respawn or logout;
- dimension change, chunk/entity unload and tracking loss;
- resource reload, tutorial close/restart, or replacement of the player entity;
- animation backend failure or missing assets.

Clear only Smithing’s player layer. Stop Smithing loops and remove its temporary render context. Never clear another mod’s animation stack.

Distinguish **actor activity** from **station state**. Leaving the trough does not reverse a server-owned quench or magically return its piece. Cancel the actor pose while the trough continues rendering its actual contents. Likewise, stopping grinding must release contact through the existing gameplay path; a visual stop alone cannot continue earning progress.

## 5. Patchouli: a complete Smithing Guide

### 5.1 Preserve the existing book

Keep `immersive_smithing:smithing_guide`, its recipe, advancement, inventory stacks, creative-tab placement and one-time grant behavior. `CommonEvents` currently records the grant using `immersive_smithing_guide_granted`; do not rename/reset that persisted flag.

Replace the old guide screen as the standard guide presentation. Retain `ClientHooks.openGuide(int)` as a compatibility entry point and map chapter numbers through the existing `GuideData.CHAPTERS` order. A non-positive/open-last request should retain sensible last-location behavior. Existing chapter links must open the corresponding new entry.

Use the public Patchouli API for opening the book or an entry. The 1.20.1 API provides client-side `openBookGUI(bookId)` and `openBookEntry(bookId, entryId, page)` through `PatchouliAPI.get()`. Do not depend on `GuiBook` internals or duplicate its search/bookmark implementation.

Suggested book ID: `immersive_smithing:smithing_guide`.

For this Minecraft version the book definition belongs at:

`src/main/resources/data/immersive_smithing/patchouli_books/smithing_guide/book.json`

A starting definition, to be completed and validated against the pinned release:

```json
{
  "name": "book.immersive_smithing.title",
  "landing_text": "book.immersive_smithing.landing",
  "version": 1,
  "use_resource_pack": true,
  "i18n": true,
  "dont_generate_book": true,
  "custom_book_item": "immersive_smithing:smithing_guide",
  "use_blocky_font": true,
  "pause_game": false
}
```

Content belongs under:

`src/main/resources/assets/immersive_smithing/patchouli_books/smithing_guide/en_us/`

Use `categories/`, `entries/` and `templates/` there. Add other locale directories as needed. Do not place all content under `data/` or use obsolete extension-book semantics.

Preserve an accessible manual even if a resource pack breaks one custom component: log one useful error and show explanatory fallback content. Missing a required library should produce Forge’s dependency error, not an improvised partially functional installation.

### 5.2 Information architecture and content parity

Use a warm, legible workshop field guide: short entries, clear icons, diagrams, generous spacing and real item previews. Suggested categories are **First Workshop**, **Forge**, **Anvil and Quench**, **Finished Equipment**, **Materials and Integrations**, and **Help and Controls**.

The table is the minimum content inventory. Preserve stable leaf IDs corresponding to the existing chapter names; category folders may be added with an explicit migration map.

| Existing subject / suggested entry leaf | Required content and demonstration link |
| --- | --- |
| `getting_started` | Complete first-item checklist, station order, required tools, link to the full first-sword demonstration. |
| `smiths_forge` | Label every target: basin, firebox, tray, bellows, rest, book and component tray; load/unload and break restrictions. |
| `fuels_and_ignition` | Solid fuel, ignition, lava, recovery, banking and actual current fuel requirements. |
| `material_families` | Family lock, material units, sources, material-specific heat bands and loaded-mod examples. |
| `pattern_book` | Search, categories, favorites, missing requirements, pin versus commit, escrow, cancel and refund. |
| `heating_the_billet` | Three zones, bellows, turning, workable versus ideal heat, scale and overheat/burning policy. |
| `smithing_tongs` | Commit/draw, transport, cooling, dropped/death recovery, rest use, explicit recycling confirmation. |
| `smiths_anvil` | Placement, retrieval, occupancy/leases, finished output, break recovery; repairs/names remain on the vanilla anvil. |
| `shaping` | Part order, front/back, light/heavy blows, saturation, marks, correction, reheating and process families. |
| `smiths_trough` | Fill, immersion, successful lift, early lift, re-dip, late retrieval and water accounting. |
| `fitting` | Escrowed components, sockets, fitting order, the final result, and recipes without fitting. |
| `work_views` | Cinematic, Shoulder and World parity; real bound keys, keyboard operation, exit and comfort settings. |
| `makers_mark` | Authorship, inscription limits, eligibility and preservation through supported transformations. |
| `equipment_quality` | Forge/anvil scores, grades and actual configured effects, with before/after item examples. |
| `faulty_equipment` | Causes under the current server policy, consequences and recovery; distinguish inherited faulty items. |
| `reforging` | Recoverable material, deliberately lost data, non-recyclable gear and safe two-step confirmation. |
| `casting` | Free versus reserved metal, ingots/nuggets/remainders, inventory limits and no crafting-quality reward. |
| `smiths_grindstone` | Eligibility, aspect choice, quote, hold/stop, completion-only XP charge, limits and retrieval. |
| `tool_tiers` | All stone/iron/diamond/netherite tools, repair/enchantments and what tiers actually change. |
| `netherite` | Current direct-forging policy, fuel requirement, distinction from modded structural upgrades. |
| `modded_equipment` | Detection, retained native routes, exclusions, progression ownership and active resolved recipes. |
| `epic_knights` | Exact-base upgrades, fractional accounting, cosmetic preservation, visors, rare gear, firearms and external workflow ownership. |
| `automation` | Real insertion faces, water feed and comparator behavior; hand-work requirements. |
| `jei` | Smithing category, current recipe visibility, recipe/use navigation and tutorial entry points when JEI is present. |
| `troubleshooting` | Symptom → reason → next action, including missing recipes, wrong heat/face/part, missing components, busy station and operator diagnostics. |

Add an accessible **Process Atlas** covering the 13 profiles in section 6. Do not gate controls, troubleshooting, interruption recovery or core safety information behind advancements. Use progression gating only for genuinely optional discoveries, and ensure a pre-existing world can reveal already relevant entries.

Do not mechanically paste all current guide paragraphs. Some broad text needs reconciliation: the general modded-equipment discussion and the dedicated Epic Knights chapter describe different upgrade cases, and fuel behavior is more specific than an old “burns only while melting” summary. Reconcile each statement with current action services, source policies and configuration.

### 5.3 Live recipe and material reference

Use static pages for explanations and dynamic components for facts that vary by server or datapack.

Provide Smithing-owned templates/components for:

- a resolved smithing recipe: output, metal units, material, exact auxiliary alternatives, consumed base equipment, process profile, and native-route/progression notes;
- a material card: accepted source examples, fuel restrictions, named heat bands and a readable three-zone diagram;
- a process card: required parts, face, prerequisites, blow class and fitting sockets;
- a quality/refinement card: current configured effects, cap and a clear explanation of the current quote;
- a “Watch demonstration” button.

Use Patchouli’s `ICustomComponent` and public component context APIs where needed. Add real widgets so keyboard focus and narration work. Mark runtime state fields `transient` in Gson-deserialized components. Do not implement an invisible mouse-only click rectangle.

Build the reference from the **same resolved server recipe/configuration generation** used by the functional UI. Recipe-manager synchronization alone may not include material/profile/config details: audit what already reaches the client and extend a bounded read-only knowledge snapshot for the missing data. Never use local server-config defaults to contradict a remote server.

Share public reference data, not another player's inventory, private escrow contents or undiscovered personal progression. Player-specific availability and refinement quotes must use the same permissions and current context as the operational interface. A tutorial example is not authorization to select or craft its recipe.

Do not fetch or rebuild all recipes every frame. Rebuild indexes on relevant reload/sync events, paginate large catalogs, and invalidate cached quotes, ingredients and profile references by generation. Preserve intentional in-flight recipe snapshots; a new guide lookup describes the new generation and must not rewrite a committed job.

If data is unavailable, show “Reference data is still loading” or a clearly labeled bundled example. Do not show invented costs as live facts.

For disabled/replaced routes, display why and the route the player should use. A mod being installed does not prove a specific recipe is active. Do not hide essential troubleshooting simply because an integration is disabled.

### 5.4 Contextual navigation

Add explicit, discoverable help to the pattern book and work-view HUD. It should open the relevant entry for the current station, part or refusal reason. Keep ordinary use/attack controls unchanged.

Add Ponder access from station/tool item tooltips through Ponder’s normal mechanism, from the appropriate manual entry, and from a clear work-view help action. Show actual bound keys rather than hard-coded letters.

Opening documentation during work must:

1. stop a held action through the existing intent path;
2. release focus/lease where appropriate and restore the ordinary camera;
3. remember only a navigation destination, not permission to resume work;
4. open the guide or scene;
5. return to the prior guide entry/page on Back;
6. require a fresh valid work interaction before re-entering focused crafting.

The existing overlay allowlist in `FocusController` covers chat, inventory, pattern book and engraving. Do not simply add Patchouli/Ponder to that list and keep pumping/grinding invisibly underneath. Reading on a multiplayer server does not freeze its furnace, workpiece or other players; explain continuing heat/cooling where relevant.

Use supported API boundaries for back navigation. Do not create a brittle Patchouli-internal GUI subclass to recover a page. Persist a small Smithing-owned entry/page navigation token.

### 5.5 Localization and content maintenance

Migrate existing translated content where it remains accurate. Translate new strings when translations are available; otherwise fall back cleanly to English. Never ship raw translation keys, clipped text, or a blanket claim that all locales are complete.

Support resource-pack replacement of art/text and documented extension of the manual. Put live numbers and key names into runtime components, not translator-maintained prose. Add a content audit that checks entry references, icons, templates, links and all 25 chapter mappings.

## 6. Ponder: a complete visual apprenticeship

### 6.1 Integrate the standalone API

Use the `net.createmod.ponder` API from the pinned Forge 1.20.1 artifact. Create a Smithing `PonderPlugin` and register it once with `PonderIndex.addPlugin(...)` during client initialization. Register scenes, tags and shared text through the plugin callbacks.

The inspected 1.20.1 API exposes `PonderSceneRegistrationHelper`, `addStoryBoard`, `forComponents`, and `onPonderLevelRestore`. Confirm signatures against the resolved 1.0.91 source artifact before implementing. Do not copy Create’s obsolete embedded Ponder registration code.

Store compressed structure templates under `assets/immersive_smithing/ponder/<path>.nbt`, as required by the inspected standalone schematic loader. Author storyboard code and localization alongside them. Include reproducible generation/export instructions for the structures.

Ponder’s `PonderUI.of(ResourceLocation)` looks up a registered **component key**. It is not a universal “open scene by arbitrary scene ID” function. Implement and test a navigation registry mapping Smithing help topics to component/storyboard registrations. Use a dedicated registered tutorial component key or a supported filtered storyboard route for precise links. Keep any required foundation-API use inside one adapter.

Provide tags for First Workshop, Forge, Shaping, Quenching and Fitting, Refinement, and Recovery. Station/tool associations should be meaningful; avoid attaching dozens of unrelated scenes to every item.

### 6.2 Required scene catalog

Each row is a deliverable. A scene may contain multiple chapters, but each listed lesson must have a reachable starting point. Most individual lessons should take roughly 20–60 seconds; the complete first-item demonstration may be longer and chaptered.

| ID / topic | What the player must see and learn |
| --- | --- |
| `first_workshop` | Place the four stations with usable access space, identify the hammer/tongs, and show the production route. Layout is a suggestion, not a new multiblock rule. |
| `first_sword` | A complete valid baseline item from loading and pinning through commit, heat, draw, shape, reheat, quench, fit and collection. |
| `forge_targets` | Isolate and label every physical interaction target; show hands/tools contacting the correct locations. |
| `fuel_and_ignition` | Solid fuel and ignition, lava alternative, recover unused fuel, and a banked fire resuming work. |
| `materials_and_units` | A family-consistent load, unit accounting, an incompatible family refusal, and casting to empty/reuse the forge. |
| `plan_commit_cancel` | Pinning spends nothing; commit reserves metal and exact components; one confirmed cancel refunds once. |
| `even_heat` | Three independently colored/labeled zones, a bellows stroke, billet repositioning, ideal heat and draw readiness. |
| `overheat_and_scale` | Insufficient heat, uneven heat, scale buildup and the configured burn policy; show corrective action. |
| `draw_and_transport` | Tongs close around the piece, draw it, carry it and place it accurately; progress stays with the item. |
| `anvil_basics` | Required part, correct face, prerequisite order, light versus heavy blow, clean contact and visible deformation. |
| `turn_and_reheat` | Flip to the other face, retrieve with tongs, reheat on the rest, return with progress intact. |
| `marks_and_recovery` | A wrong/heavy finishing blow or overworked part, readable refusal/mark feedback, then valid correction. |
| `quench` | Fill, lower through the actual waterline, hold, observe settling cues, lift and show the resulting state. |
| `quench_interruptions` | Lift before immersion, lift early, re-dip and retrieve later; distinguish progress, cost and quality consequences. |
| `fitting` | Components already in escrow, their actual sockets, each fitting action, completion and collection; contrast a no-fitting piece. |
| `grindstone` | Insert, inspect quote, choose aspect, hold contact, cancel a pass without charge, complete one pass with one charge. |
| `quality_and_mark` | Inspect resulting scores/grade, demonstrate a valid inscription, and explain what preserves authorship. |
| `recycle_and_cast` | Confirm recycling, show what is recovered/lost, cast only free metal and retain a remainder. |
| `tool_tiers` | Show the four tiers and their real differences without implying free quality bonuses. |
| `work_views_and_controls` | The same operation in Cinematic, Shoulder and World views, keyboard targeting, secondary action and immediate exit. |
| `shared_workshop` | One smith working, an observer, busy-station feedback, release and valid handover without duplicated pieces. |
| `interrupted_work` | Carry/drop recovery and station-break recovery where allowed; demonstrate saved progress rather than a reset. |
| `automation_boundaries` | Valid metal/fuel/water feed faces and comparators, followed by the actions that still require a smith. |
| `recipe_routes` | Active smithing replacement, native cosmetic/reshape route, excluded or external workflow, and how to find the current answer. |
| `netherite` | Direct forging and actual heat-source requirements, clearly separated from exact-base structural upgrades. |
| `epic_knights_upgrades` | Conditional installed-mod example: exact base and components, preservation rules, native cosmetic routes and safe handling of loaded equipment. |

Scene text should say what matters at the moment: “Heat the cooler end,” “This part is on the other face,” or “The XP is charged when the pass finishes.” Avoid paragraphs floating over tiny action.

Use restrained camera changes. Show the material or tool before its consequence. Pause long enough for each label to be read. Never hide the contact behind a text box or make the lesson depend on audio.

### 6.3 Process Atlas: all 13 profiles

Provide a dedicated, directly reachable profile lesson or chapter for each shipped profile. Shared scene-building code is encouraged, but instantiate real profile-specific targets, faces, prerequisites, geometry and fitting data.

| Profile | Demonstration emphasis |
| --- | --- |
| `straight_blade` | Long blade progression and finishing. |
| `short_blade` | Compact workpiece, distinct target spacing and silhouette. |
| `curved_blade` | Curved silhouette and its actual operation sequence. |
| `curved_thrown` | Curved thrown-weapon form and completion route. |
| `polearm_head` | Head/tang or socket operations and required fittings. |
| `chopping_head` | Spreading/eye/edge work as defined by the profile. |
| `pick_head` | Opposing ends, eye and face changes where required. |
| `hammer_head` | Head shaping and eye/fitting operations. |
| `digging_plate` | Plate expansion and tool-head finishing. |
| `armor_plate` | Dishing/plate shaping and straps or other declared fittings. |
| `shield_hardware` | Shield hardware workflow and its component assembly. |
| `ranged_hardware` | Small mechanisms/hardware and the declared nonmetal components. |
| `generic` | Safe fallback operation for an item without a specialized profile. |

These descriptions are teaching goals; the profile JSON determines the actual required actions. Do not fabricate punching, fitting or flipping operations absent from a profile.

Add a coverage audit that enumerates the loaded profile/pattern mappings. Every bundled profile and all 44 baseline anvil patterns must resolve to a suitable lesson; a pattern can share its profile lesson. Custom datapack profiles get a truthful generic lesson plus a generated process card, and may supply a documented tutorial mapping. Do not silently teach straight-blade actions for every modded item.

### 6.4 Use real visuals in a safe demonstration world

Ponder must display the same revised station mechanisms, hot workpiece rendering, tongs, hammer and fitting components used in normal play. Introduce a small presentation context that accepts either live snapshots or deterministic tutorial snapshots.

Do not run `SmithingActionService` against the real client world to make a scene move. Demonstrations must not:

- send work, focus, crafting, cast or inscription packets;
- reserve resources, create real leases, give items, charge XP or unlock completion rewards;
- modify the player’s inventory, actual held tools, station NBT or persistent world data;
- enqueue effects in global world caches keyed only by an overlapping block position;
- continue global sounds/animations after the scene closes.

A Ponder level is client-side, but “client-side” alone is not a sufficient isolation check. Scope caches, sound instances, effects and animation clocks to the actual presentation context/level identity. Do not use only `level.isClientSide()` to distinguish a scene from the real world.

The navigation transition may send the legitimate stop/release intents described in section 5.4 before opening the scene. After that boundary, tutorial playback must send no gameplay mutation intents. Test that the tutorial causes no additional world changes; ordinary server ticking, such as an unattended piece cooling, can continue independently.

The existing station renderers call `WorkEffects.seen(...)`. Refactor that path so tutorial block entities cannot register persistent real-world ambient loops. Apply the same rule to player pose lookups and the global `FocusController`.

Tutorial actors are local preview actors only. If Ponder’s standard scene elements cannot run the player model through playerAnimator, add a scoped Smithing scene element that can. Give it synthetic, isolated animation state and no real-player registration/network side effects. Do not require a multiplayer connection to render a demonstrator.

### 6.5 Deterministic playback and data accuracy

All tutorial visuals must respect Ponder’s pause, replay, speed and chapter navigation. Drive animation phase from scene time; do not let a Gecko controller or global player animation tick continue while the scene is paused. On restore, reset all Smithing scene state through the plugin lifecycle, including bone transforms and emitter state.

Animate tutorial workpieces using the same pure geometry and rules helpers where feasible. Construct validated example snapshots; do not write a second approximate production simulator. At specific teaching beats, validate that the displayed state could result from the demonstrated actions.

Use bundled baseline examples for the tutorial’s stable choreography and label them **Example** where a pack can change the values. Pair those lessons with live Patchouli recipe/process cards. For server-specific lessons, resolve the example through the synchronized knowledge generation and validate that its route exists. If unavailable, show the generic lesson and explain the missing example instead of a broken item or misleading cost.

Ponder is not a JEI replacement. Do not auto-generate thousands of storyboards for every resolved recipe. Associate common mechanics with profiles and let the manual/JEI supply the exact recipe.

Return to the original guide topic after a scene. Test replay, repeated opening, deep links, next/previous scenes, translation reload, and closing during every animation phase.

## 7. GeckoLib: mechanisms, tools and work rigs

### 7.1 Hybrid renderer design

Integrate GeckoLib 4 into all four station render paths and both tool families. Use `GeoBlockEntity`/`GeoItem`, per-instance animation caches, registered controllers and the corresponding GeckoLib renderers/layers as appropriate to the pinned API.

Retain the baked station shells where they are static and inexpensive. Move genuinely animated parts into Gecko models. Keep materials, contents and the changing workpiece procedural.

Do not set every block to `ENTITYBLOCK_ANIMATED` while still expecting Minecraft to draw its baked shell. Choose explicitly for each station:

- preferred: baked static shell plus a Gecko-driven dynamic assembly and the existing content renderer;
- full Gecko station body only if it improves the asset and all block/item render contexts, lighting and bounds are handled.

Remove the corresponding moving mesh from the old model/render call when it moves to Gecko. Never render the original bellows board and its animated replacement together.

The existing renderer rotates into `StationLayout` coordinates. Gecko renderers also have facing/orientation conventions. Define one transform chain and test all four facings; avoid applying the facing rotation twice.

### 7.2 Asset and motion inventory

Author editable source models and exported runtime assets. Suggested locations:

- `assets/immersive_smithing/geo/`
- `assets/immersive_smithing/animations/`
- `assets/immersive_smithing/textures/entity/workstations/`
- `assets/immersive_smithing/textures/item/tools/`
- editable sources under a documented `art/` or existing repository art directory.

Use stable names and an asset manifest listing bones, clips, controlling parameters, coordinate spaces and render owners.

| Asset / rig | Required authored motion | Retained procedural content |
| --- | --- | --- |
| Forge dynamic assembly | Bellows handle/board compression and recovery; visible bellows body response; tool reach for turning/drawing; subtle component/book presentation where justified. | Fire, deposits, molten level/tint, three-zone billet heat, rest piece, reserved ingredients and actual pinned result. |
| Anvil work rig | Hammer anticipation/contact/rebound; flip/placement tool motion; fitting-hand/tool movement and stamp contact. The anvil itself stays solid. | Shape deformation, chalk guides, marks, completed blade silhouette, actual sockets/components and output. |
| Trough work rig | Tongs close, lower through the waterline, hold and lift; coherent carried-piece attachment and restrained settling. | Water height, fluid tint, heat, quench progress and budgeted steam/ripples. |
| Grindstone assembly | Wheel rotation about the existing axle, contact pose, begin/end transitions and settling consistent with actual state. | Actual inserted item, quote/progress, contact sparks and refinement result. |
| Tongs, all four tiers | Open, grip, hold, release and carry; jaw separation suitable for different piece widths. | Loaded workpiece identity, shape, orientation, heat and persisted contents. |
| Hammers, all four tiers | Shared authored work-rig motion with tier-appropriate appearance; coherent held/inventory displays. | Actual stack, durability, enchantment glint and server recovery rules. |

Avoid fake moving mechanisms on a station that has none. For the anvil, animate the work tools and rig anchors rather than making the block bounce. Do not add a clamp, pedal, door or gameplay affordance just because a model needs animation.

Use shared geometry/animation where tiers differ only in material. Preserve the existing tier silhouettes and item identity. A tool can use a Gecko item renderer while the coordinated scene rig owns its transform; do not run a second independent strike clip inside that item.

### 7.3 Bone contract and attachment math

A possible common rig contract is `root`, `tool_anchor`, `workpiece_anchor`, and station-specific bones such as `bellows_handle`, `bellows_body`, `wheel`, `jaw_left`, and `jaw_right`. These are proposed names; choose final names once and validate them automatically.

Keep rigid support bones separate from moving bones. Record:

- station-local origin and units;
- bone pivot and rest transform;
- facing transform ownership;
- hand/tool grip offsets for each tool family;
- attachment transform for a billet versus a long blade or broad plate;
- which transforms are authored versus procedurally adjusted.

Use `StationLayout` for physical contact anchors and existing work targets for hit locations. Do not duplicate slightly different coordinates in camera, tutorial, particle, hand and model code.

Render a carried workpiece through its actual loaded data at the workpiece anchor. Preserve all shape, heat and orientation information. Never extract, recreate or rewrite the stack just to obtain a preview.

A model cache must not share mutable animation state across different block entities, stacks or tutorial worlds. Two tongs with different pieces must not display each other’s contents. Use GeckoLib’s supported item-instance facilities where needed; any presentation ID must remain separate from Smithing workpiece/job identity and must not erase existing NBT.

### 7.4 Animation controllers and phase

Separate sustained state from one-shot reactions:

- sustained: wheel/contact, carrying, immersed hold, bellows recovery phase;
- one-shot: accepted pump, turn, placement, draw, strike, flip, fitting and stamp;
- completion: brief cosmetic settling/reveal while the authoritative output already exists.

Do not reset a clip every render frame or create an animation controller per event. Loop phase should be reconstructible from a snapshot for a new observer. Apply action transitions once and blend from the current pose.

Keep the exact hammer tip and tongs grip aligned using bounded procedural correction on top of keyframes. Do not replace procedural deformation with a finite set of premade workpiece meshes. Modded blades, armor plates, tiny heads and generic profiles must keep their distinct shape.

Gecko sound/particle keyframes may identify a cosmetic timing marker, but they must not independently emit an impact already produced by `WorkEffects`. Route them through the same event identity or leave those handlers non-emitting. Each accepted strike produces one audible contact and one effect burst.

### 7.5 Render correctness

Verify inventory, ground, fixed/item-frame, third-person, first-person, GUI and in-scene tool contexts. Preserve glint, tint, overlay and correct lighting. Do not show loaded pieces twice when both the item renderer and scene attachment could render them.

Keep the existing 48-block station view-distance behavior as the initial ceiling and preserve its near/far detail reductions. Update render bounds for moving tools without using infinite bounding boxes. Cull invisible/distant cosmetic detail.

Use ordinary compatible render types for the baseline. Keep emissive heat legible without requiring a shader mod. Shader support must degrade gracefully; particles and bright surfaces cannot be the only source of state information.

Resource reload must rebuild model/animation references, invalidate tutorial previews and clear stale bone/controller state. Missing optional cosmetic assets should fall back to a stable pose and readable workpiece; log the resource ID once. A malformed asset must not corrupt the world or consume a crafting action.

## 8. playerAnimator: complete smith body animation

### 8.1 Adapter and registration

Register a Smithing-owned layer for **each** client player instance, local and remote. The inspected 1.20 branch supplies:

- `PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(...)`;
- `PlayerAnimationAccess.getPlayerAssociatedData(...)`;
- `ModifierLayer`, `KeyframeAnimationPlayer`, and fade modifiers;
- `PlayerAnimationRegistry` with assets under `assets/<modid>/player_animation/`.

Use the factory or the registration event, not both for the same layer. Register once per player construction and reuse the layer; do not add a new layer for each hammer blow.

Use a namespaced key such as `immersive_smithing:work`. Keep library calls in a client-only adapter. Put semantic pose data in Smithing-owned types so gameplay/networking does not depend on playerAnimator classes.

The project is maintained conservatively and newer successor APIs differ. Implement the explicitly selected playerAnimator target; do not substitute a newer loader/library or stop at a compatibility stub.

### 8.2 Required pose library

Create finished clips and variants for the following actions. Clips may share tracks, but each action must be semantically recognizable and use the correct hand.

| Pose / action | Required behavior |
| --- | --- |
| Ready at forge/anvil/trough/grindstone | Relaxed short transitions; no perpetual dramatic idle sway. |
| Bellows pump | Reach, press and recover with the actual handle motion. |
| Turn billet | Grip and shift/turn the piece at the current tray position. |
| Draw/place/take | Reach with tongs, secure grip, lift or lower, and release at the correct contact. |
| Carry workpiece | Stable tool grip, restrained upper-body pose, legs free to walk. |
| Reheat placement/retrieval | Align with the forge rest, including differently sized pieces. |
| Light strike | Clear anticipation, precise downward contact and controlled recovery. |
| Heavy strike | Distinct stronger anticipation and recovery without extending gameplay cooldown. |
| Flip | Controlled tongs/hand motion that follows the actual face change. |
| Lower/hold/lift at trough | Pose synchronized to actual immersion and lift state. |
| Fit component | Reach for the declared component/socket and seat it; distinguish from hammering. |
| Grind enter/loop/exit | Hold the item against the wheel, maintain contact, withdraw immediately when stopped. |
| Stamp/engrave | Brief contact after accepted inscription; do not lock the player through text entry. |
| Collect/finish | Small retrieval/settling motion; preserve immediate movement and item access. |
| Refusal/cancel | Safe retraction or neutral reset; no success flourish. |

Supply right- and left-handed behavior, including a valid offhand hammer/tongs arrangement. Determine the hand from actual accepted work and inventory state, not a hard-coded main-hand assumption. Do not mirror labels, asymmetric tool geometry or the workpiece’s logical face accidentally.

### 8.3 Blend without taking over movement

Animate arms and limited torso motion. Leave legs and ordinary movement unkeyed/transparent unless a strictly local, stationary scene uses an explicit pose. Preserve head look where it does not break contact.

PlayerAnimator calls the torso `torso`; its `body` channel is the whole-model transform. Use the correct names. Do not animate root translation to move the player to the station. No change to collision, reach, yaw packets, hitboxes or actual entity position is justified by this integration.

Keep grips believable using bounded upper-body/contact correction. For an observer at an awkward angle or a player moving away, blend out instead of stretching arms across the world. An unsupported contact pose must never expand valid gameplay reach.

Use short fades as starting values: approximately 2–4 ticks into ordinary activity and 3–6 ticks out. Safety-critical exits such as death, dimension changes and a combat takeover clear immediately or within one presentation tick. Tune these visually without delaying gameplay.

### 8.4 First-person and camera ownership

“Full playerAnimator integration” does not mean forcing its third-person model into the cinematic camera.

Use this view policy:

| View | Player/body ownership | Tool/contact ownership |
| --- | --- | --- |
| Cinematic work view | Hide or suppress duplicate local arm/tool paths as needed; remote players still see the actor animation. | Coordinated local work rig with exact station contact. |
| Shoulder work view | Render the local player pose when visible, with restrained torso movement. | One visible tool path selected for the camera; test clipping and duplication. |
| World first person | Preserve the native first-person control model; use the shared tool presentation with correct handedness. | Existing targeting plus the revised tool rig; no surprise camera movement. |
| Ordinary third person / remote observer | playerAnimator upper-body layer. | Held Gecko tool attached to the player, with the same action phase. |
| Ponder demonstration | Isolated preview actor state. | Scene-time-driven presentation adapters. |

Explicitly configure or suppress playerAnimator’s first-person model feature so it does not draw a second pair of hands. Do not rely on the library’s default mode accidentally matching Smithing’s camera. Test first-person-body/camera mods separately before claiming compatibility.

The baseline `HumanoidModelMixin` supplies hammer/tongs poses, and `SceneTools` can call vanilla player swing. Gate or replace the overlapping Smithing pose when the playerAnimator layer owns the action. Preserve ordinary combat swings outside Smithing. No double torso rotation, extra attack swing or duplicated held hammer is acceptable.

### 8.5 Animation conflicts

Use a documented layer priority and transparent tracks. Do not choose an extreme priority merely to defeat every other mod, and never remove another mod’s layers.

Test Better Combat, Epic Fight, and an emote animation source as distinct compatibility cases. Better Combat can share playerAnimator; Epic Fight has a separate rendering/animation model and must not be assumed compatible just because recipes work.

During valid station work, prevent ordinary attack input from triggering an unrelated weapon animation. On exiting work or entering a real combat action, Smithing must yield immediately through the existing input/focus rules.

For an alternate renderer that cannot consume the Smithing layer correctly, implement a targeted compatibility adapter where its public API supports it. Otherwise disable only the conflicting body layer for that renderer/mode, keep the local workstation/tool experience and accurate observer fallback, and document the tested limitation. Do not disable all four integrations or silently claim perfect third-party compatibility.

No extra Emotecraft or BendyLib dependency is required for the standard installation. Test optional coexistence if those mods are present.

## 9. Semantic event coverage and effect ownership

Map all existing events explicitly. The table describes visual responses, not new gameplay transitions. Derive context from the authoritative station/action snapshot; the same event type can mean different things at different stations.

| Existing event | Coordinated response |
| --- | --- |
| `STRIKE` | One local/remote hammer contact and rebound; accepted deformation, sound and sparks agree. |
| `REFUSED` | Retract or settle the predicted action; preserve readable refusal feedback and any intentional refusal sound, without a success burst. |
| `PUMP` | Actor presses the handle as the bellows compresses; fire response follows actual air/heat. |
| `TURN` | Tongs/hand follows the accepted tray position and the rendered billet. |
| `DRAW` | Grip, withdraw and transition to carrying the actual piece. |
| `PLACE` | Contextual placement onto anvil, forge rest or grindstone; release visual attachment at the correct point. |
| `TAKE` | Contextual retrieval from those holders; no stale piece remaining on the station. |
| `FLIP` | Turn to the accepted face, preserving the same workpiece and target coordinate convention. |
| `FIT` | Seat the correct component/socket and update its visual presence. |
| `COMPLETE` | Reveal/settle the real output; context distinguishes trough completion from anvil completion. |
| `LOWER` | Begin the trough lowering pose; continuous depth follows authoritative immersion state. |
| `LIFT` | Lift/retrieve and stop immersion pose according to the returned state. |
| `GRIND` | Contact effects for the active pass; do not restart the actor’s loop on every effect packet. |
| `STAMP` | One accepted stamping contact and matching feedback. |
| `RECYCLE` | Release the held piece and show the actual recovered pool/state; no cosmetic duplicate item. |
| `COMMIT` | Show the newly committed billet and reserved components; distinct from merely pinning a recipe. |
| `CANCEL` | End tray activity and show the authoritative emptied/refunded state. |
| `COLLECT` | Retrieve the output and remove its station rendering immediately. |
| `SHAPED` | A restrained milestone cue; preserve the strike that caused it rather than starting a second competing swing. |
| `REFINED` | Stop contact, show the updated finished item and play one completion cue. |

Specific source details that matter:

- `GRIND` is emitted by `contactEffects` with **no actor**. It is not sufficient for identifying the grinding player. Derive that player from synchronized accepted contact/session state; never guess the nearest player.
- A no-fitting trough result can emit `COMPLETE` instead of the ordinary cooled-piece `LIFT`. Its final visual transition still needs a coherent lift/removal.
- A strike may also cause `SHAPED`, and fitting may cause `COMPLETE`. Coalesce related presentation beats without suppressing legitimate different events.
- Several existing events use sequence zero. Deduplication cannot use `(actor, sequence)` alone.
- Strike coordinates describe the workpiece contact convention, while other events use station-local anchors. Do not reinterpret all packet coordinates as world positions.
- `WorkAction.BOOK` opens the operational pattern book. Keep that action’s meaning; add separate client help navigation rather than changing it into the Patchouli manual.

Audit the current mix of server `playSound`, `ClientEffects`, `WorkEffects`, item swings and new animation markers. Make a small ownership ledger for every impact/loop. Consolidate only duplicates introduced or exposed by this integration; retain distinct environmental sounds such as a trough splash where appropriate.

## 10. Accessibility, polish and performance

### 10.1 Comfort and usability

Reuse the existing client settings and their saved keys: reduced motion, reduced flashes, particle amount, sound volume, work guides, high contrast, larger targets, colorblind-safe indicators and camera mode.

Add only a few controls if needed:

- player work animations: full / reduced / disabled;
- workstation/tool cosmetic motion: full / reduced;
- tutorial camera motion: normal / reduced;
- tutorial effect volume, if it cannot sensibly follow the existing work-effect volume.

These are client presentation options. Disabling a pose must not disable actions, change quality, alter recovery or cause multiplayer mismatch. Keep critical contact/state cues readable in every setting.

Reduced motion should preserve semantic movement—lowered versus raised, gripping versus empty—while removing sway, long sweeps and unnecessary bobbing. Use static steps or restrained transitions in lessons. Never communicate ideal heat, wrong face or completion through color alone.

Every new help/tutorial control needs a visible focus state, narration label and keyboard activation. Use actual bound key names and preserve Escape/Back behavior. Verify readable pages at GUI scales 1–4 and the project’s small-window regression case. Split pages instead of shrinking essential text into illegibility.

### 10.2 Visual and audio finish

Keep the current forged-metal, timber, leather and water palette. Improve material response and timing rather than applying blanket glow or excessive particles.

Require visible contact in representative screenshots/video: hammer tip meets metal, tongs jaws surround the piece, hands reach the handle, the piece crosses the real waterline, and the edge meets the grindstone. Keep text and hands away from the next required target.

Preserve the player’s skin, slim/classic arms, armor and supported cosmetic layers. Do not replace the player with a fixed smith NPC skin outside tutorials.

Use a restrained sound vocabulary and the existing sound controls. Audio markers follow accepted action identity. Hearing the scene twice must not double its volume, and replaying a tutorial must not leave a looping hiss in the world.

### 10.3 Performance contract

Retain or improve the existing bounded rendering/effect design:

- no recipe scanning, JSON parsing, model loading or controller allocation in per-frame paths;
- no per-frame network messages or continuous chunk loading;
- no unbounded event, actor, sound or preview caches;
- do not evaluate invisible idle mechanisms unnecessarily;
- cap and distance-scale particles and simultaneous station loops;
- avoid per-frame mesh allocation for procedural pieces;
- lazy-load/compile tutorials where supported; do not compile every recipe into a scene on login;
- reset per-world and per-scene data on disposal.

Benchmark on the same machine/settings before and after, with shader state recorded. Include empty stations, 32 active forges, a mixed workshop, a close-up with several observers, and a replayed tutorial. Measure median and p95 frame time, allocations/heap trend and packet rates; historical FPS from another tree is not a substitute.

Use a repeatable p95 regression greater than roughly 10% in an idle workshop or 15% in an active workshop as a profiling trigger, not a reason to hide the new feature. Run enough repetitions to distinguish noise. Record any remaining material regression and its cause rather than calling performance “optimized” without measurements.

## 11. Compatibility and migration requirements

### 11.1 Saved worlds and items

Do not change workpiece schema 3 merely to store animation state. Presentation clocks, active clips, tutorial progress and controller objects are not persistent crafting data.

Preserve loading of legacy schema 1/2 pieces through the existing migration path and preserve unreadable records raw. Cover pieces held in tongs, on anvils, on the forge rest, in troughs and in dropped form.

Keep all item/block/entity registry IDs stable. Existing guide stacks must open the new manual, and the existing grant flag must prevent duplicate rewards. Do not duplicate a guide grant through a new Patchouli login feature.

Saved active jobs retain their reservation, exact escrow, recipe snapshot and component provenance. Reloading an animation must never refund, re-charge or assemble them.

Keep maker’s marks, quality, approved transferred equipment data and loaded equipment behavior intact. Rendering a preview must not mutate a stack, normalize its unknown NBT away, or change which upgrade/recycling route is allowed.

### 11.2 Gameplay invariants

Explicitly prove these still hold:

- all work remains server-authoritative;
- reach, line of sight, station instance, alive/spectator checks, leases, monotonic action sequences and rate budgets still apply;
- one valid action consumes resources once, and one completed item emits the existing completion event once;
- pinning does not spend resources; committing escrows; cancellation refunds exactly once;
- grinding charges only on a valid completed pass;
- animation duration, frame rate, reduced motion and tutorial speed cannot change quality or costs;
- rejected actions cannot make clients retain a false successful result;
- a client cannot choose its result, score, heat or recipe by sending a pose;
- all existing crafting/progression ownership rules and source-recipe policies remain authoritative.

### 11.3 Modpack coverage

At minimum, run the existing applicable profiles and inspect their resolved dependencies:

- Spartan Weaponry, Spartan Shields and Immersive Armors;
- Epic Knights and the supported addon groups, including the current Medieval Boomsticks profile;
- Epic Fight and Simply Swords;
- Better Combat/playerAnimator coexistence;
- TerraFirmaCraft/external-workflow profiles where available;
- JEI and Jade;
- Create 6.x with standalone Ponder/Flywheel;
- the actual Ultima modpack gate used by this repository.

Do not require these optional content mods to run Smithing’s manual or baseline tutorials. Missing content must not produce missing-item scenes. Use feature detection and active recipe/workflow information, not mod-presence checks alone.

Test the production renderer with a current supported Embeddium/Oculus setup if that is part of the target pack; select exact compatible versions during implementation. If a GeckoLib shader compatibility component is required for that optional combination, document and test it as such. It is not an automatic new dependency for everyone.

## 12. Implementation sequence

Complete every stage; each is an integration checkpoint, not a separate reduced deliverable.

### Stage A — baseline and dependency gate

1. Inspect the actual branch/instructions and record HEAD, current versions and a clean baseline.
2. Run the existing build and relevant regression suite before edits.
3. Resolve the pinned libraries, dependency sides, transitive requirements and duplicate test-profile jars.
4. Boot a production client, a minimal dedicated server and a client connected to it.
5. Prove standalone Ponder without Create and dependency coexistence with the selected Create build.
6. Record resolved versions and sources in the project documentation.

Do this before investing in assets against an unproven dependency combination.

### Stage B — shared state and one complete vertical slice

1. Add client adapters, the presentation coordinator and read-only knowledge view.
2. Establish snapshot/event identity, actor/hand synchronization and versioned networking.
3. Implement one iron-sword flow end to end: one real manual entry, linked Ponder scene, animated forge/anvil tools, actor poses, quench/fitting and cleanup.
4. Verify two clients and interrupted/denied input.
5. Refine the ownership/clock abstractions based on that result.

The slice is a proving step. Continue immediately to full coverage.

### Stage C — complete rendering and actor coverage

1. Finish all four station rigs and all eight tiered tools.
2. Preserve procedural workpieces and modded silhouette handling.
3. Implement every event in section 9 and every actor action in section 8.
4. Finish all views, hands, observer snapshots, interruption paths and conflict handling.
5. Run visual and multiplayer regression checks before expanding scene content.

### Stage D — complete manual and tutorials

1. Migrate all 25 subjects and numeric chapter links.
2. Add live recipe/material/process/quality cards and accessible contextual navigation.
3. Complete every catalog lesson and all 13 profile lessons/chapters.
4. Add supported conditional integration examples and generic custom-profile behavior.
5. Audit translation fallback, links, icons, resource-pack overrides, Ponder restoration and zero gameplay side effects.

### Stage E — final release verification and delivery

1. Run the full matrix below on the final code/assets.
2. Resolve regressions and rerun the affected checks.
3. Update README, changelog, dependency declarations, migration notes and API documentation.
4. Produce a final integration report with version matrix, commands, results, screenshots/clips, performance data and any precise remaining limitations.

Do not stop after a successful compile. Do not call the implementation complete with placeholder clips, empty chapters, untested server loading or only a first-sword scene.

## 13. Verification matrix

Use existing harnesses first and add targeted tests for new contracts. Avoid tests that merely mirror an implementation constant. These changes affect synchronization, rendering and persistence; meaningful regression coverage is required.

### 13.1 Build and automated checks

Start with the repository’s actual task names. The current project includes these entry points:

```bash
./gradlew build
./gradlew runGameTestServer
./gradlew runGameTestServer -PcompatMods
./gradlew runClient -PsmokeTest
./gradlew runClient -PstationBenchmark=library-integration
```

Also compile/run the pack-test source set and inspect the current scripts before invoking `tools/visual-test/multiplayer_visual_test.py` and the Ultima runner. Their server/library paths and pack inputs are environment-specific; do not paste another machine’s absolute paths.

Update guide tests that depended on `GuideScreen.pageButton(...)` to exercise the real Patchouli UI through stable test helpers. Do not keep the old screen as an unused parallel implementation just to satisfy obsolete tests.

| Area | Required automated evidence |
| --- | --- |
| Dependency/class loading | Minimal dedicated server starts without client-only library classes; full client boots; production jar works outside the dev classpath. |
| Assets | Every referenced geometry, animation, bone, texture and player clip exists; no duplicate moving meshes; malformed/missing resource handling is bounded. |
| Manual | All 25 chapter mappings, entry/category/template references, Ponder links and icons resolve. Required text has no raw keys. |
| Process coverage | All 13 bundled profiles and 44 baseline patterns map to a lesson; custom/unknown profiles receive valid fallback reference behavior. |
| Network | Wrong instance/dimension, stale/out-of-order/duplicate event, invalid enum, missing actor and protocol mismatch behave safely. |
| Authority | Refused actions do not trigger success effects or costs; animation inputs cannot craft; one completion event and one XP/resource charge. |
| Snapshot behavior | Late tracking reconstructs continuous state without replaying old one-shots; two actors cannot share a controller accidentally. |
| Tutorial isolation | After the explicit stop/release navigation transition, scene loading/playback/replay/close sends no gameplay mutation packets and causes no real inventory/XP/station changes. Distinguish independent server ticking from tutorial effects. |
| Navigation | Help during held input stops the action; Back returns correctly; work requires revalidation. |
| Lifecycle | Disconnect, death, dimension change, unload and resource reload clear owned layers, loops and caches. |
| Persistence | Legacy pieces, unreadable raw records, active escrow, guide grant flag and tool contents survive upgrades. |
| Config/data reload | Live cards, scene mappings and cached references refresh without rewriting active jobs. |

Test event deduplication using real sequences including zero-sequence events and compound `STRIKE + SHAPED` / `FIT + COMPLETE` outcomes. A test that only replays one synthetic strike ID is insufficient.

### 13.2 Real-client interaction and visual checks

Record actual framebuffer screenshots or short clips; do not substitute mockups.

Verify:

- all four station facings and all three work views;
- both dominant hands and valid offhand combinations;
- classic/slim player models, armor, enchanted tools and distinct tool tiers;
- a long blade, short blade, broad armor/shield piece, small mechanism and generic modded shape;
- exact hammer/tongs/water/wheel contact without duplicate props;
- correct glint, tint, emissive heat, water transparency and night lighting;
- all manual categories, dynamic cards and contextual links;
- all Ponder scenes, pause, replay, chapter navigation and reduced-motion playback;
- keyboard-only workflow and bound-key text;
- GUI scales 1–4, the repository’s 320×240 case, and a normal widescreen window;
- client effects reduced/disabled, audio muted, and actor animations disabled;
- resource reload while idle, carrying, working, reading and watching a scene.

Check content accuracy against real gameplay: perform the tutorial’s actions in survival and confirm the promised next step and recovery route. Pay particular attention to pin versus commit, cooling, early quench, exact-base upgrades, native cosmetic recipes and completion-only grindstone charges.

### 13.3 Dedicated multiplayer acceptance

Use two real clients on a dedicated server; include a third observer or a second late-joining connection for tracking tests.

| Scenario | Required result |
| --- | --- |
| Smith performs the complete workflow | Actor and observer see matching operation, hand, piece and contact; one output. |
| Observer enters range halfway through grinding/quenching | Correct current station/actor state; no replay of expired startup/impact events. |
| Observer tracks player but not station, then station loads | No crash or stretched pose; bounded pending state resolves or expires. |
| Two players contend for an anvil/job | Server lease policy wins; refused player shows no successful contact or theft. |
| Smith opens help during a held action | Action ends correctly; no hidden grinding/pumping; reader returns safely. |
| Smith changes tool, dies, disconnects or changes dimension | Own pose/loops clear; persisted piece and accounting follow existing rules. |
| Station is replaced at the same coordinates | Old events cannot animate or affect the replacement. |
| Latency/jitter and delayed accepted events | Responsive anticipation, bounded catch-up, no doubled sounds or permanent held pose. |
| Recipe/config reload during active job and open guide | Job stays pinned to its valid snapshot; new references reflect current generation. |
| Reconnect with old/new protocol mismatch | Clear rejection without partial state or silent packet misinterpretation. |

Include packet-count and bounded-cache checks during repeated work. Do not infer multiplayer correctness from an integrated singleplayer server.

### 13.4 Final-tree rule

Rerun client, dedicated multiplayer and relevant modpack gates **after the final asset/render change**. Keep the report’s tested commit and artifact hash explicit. If the execution environment cannot run a required graphical or modpack check, list that check as unverified with the exact blocker and runnable instructions. Never convert a compile result or an older screenshot into a claimed gameplay pass.

## 14. Required deliverables and definition of done

Deliver the following within the repository:

- Complete dependency/build/runtime metadata and documented installation sides.
- Client presentation coordination and synchronized actor state, with protocol changes documented.
- All station/tool Gecko assets and their editable sources.
- All playerAnimator clips, handedness support and compatibility behavior.
- A complete Patchouli book replacing the old guide presentation while preserving the existing item and links.
- The full Ponder catalog and Process Atlas, with structures, storyboards and localization.
- Data-driven live reference components and documented tutorial/profile extension points.
- Targeted automated regression tests and updated real-client/multiplayer harness coverage.
- Migration and release notes.
- `docs/library-integration/REPORT.md`, recording evidence and any remaining limitations.

The report should include a simple coverage manifest: entry ID → Ponder topic → process profile → involved assets → verification evidence. Keep this machine-checkable where practical so future profile additions cannot silently lose documentation.

The release is complete only when:

- every scope row in this document is implemented or has a specific, technically justified compatibility limitation recorded;
- no standard-installation feature is left as a placeholder or silently disabled;
- gameplay authority, persistence, quality and accounting remain correct;
- client and observer animations are coherent without competing render owners;
- lessons teach the actual current mechanics and link correctly;
- all required feasible checks pass on the final tree, with unavailable checks explicitly unverified.

Do not present an optional third-party incompatibility as failure of the entire requested integration, but do not conceal it. The default Forge 1.20.1 installation must deliver all four integrations fully.

## 15. Research sources and version boundaries

These sources establish the inspected baseline and API direction. Read the resolved artifact/source for the exact version being compiled; a moving GitHub branch or current wiki may describe changes newer than that artifact.

### Smithing source

- [Reviewed commit and its verification notes](https://github.com/otectus/ImmersiveSmithing/commit/312019595fd2f585ec59bb9bc620e9cab8d2e831).
- [Build configuration](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/build.gradle) and [version properties](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/gradle.properties).
- [Guide chapter inventory](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/guide/GuideData.java).
- [Datapack and Java API](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/docs/API.md).
- [Action validation](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/work/SmithingActionService.java).
- [Semantic work events](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/work/WorkEvents.java) and [current packet](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/network/packet/WorkEventPacket.java).
- [Focus lifecycle](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/client/work/FocusController.java), [scene tools](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/client/work/SceneTools.java), and [accepted-event effects](https://github.com/otectus/ImmersiveSmithing/blob/312019595fd2f585ec59bb9bc620e9cab8d2e831/src/main/java/com/otectus/immersivesmithing/client/work/WorkEffects.java).

### Patchouli

- [Published releases](https://github.com/VazkiiMods/Patchouli/releases): checked Forge 1.20.1 release 85.
- [Release README and Maven/API guidance](https://github.com/VazkiiMods/Patchouli/blob/release-1.20.1-85/README.md).
- [Minecraft 1.20 book/resource layout changes](https://vazkiimods.github.io/Patchouli/docs/upgrading/upgrade-guide-120/).
- [Book definition format](https://vazkiimods.github.io/Patchouli/docs/reference/book-json/).
- [Public API](https://github.com/VazkiiMods/Patchouli/blob/1a3eb97229a4763ec9d205ef0f102e1239de9c5a/Xplat/src/main/java/vazkii/patchouli/api/PatchouliAPI.java), [custom components](https://github.com/VazkiiMods/Patchouli/blob/1a3eb97229a4763ec9d205ef0f102e1239de9c5a/Xplat/src/main/java/vazkii/patchouli/api/ICustomComponent.java), and [release component context](https://github.com/VazkiiMods/Patchouli/blob/release-1.20.1-85/Xplat/src/main/java/vazkii/patchouli/api/IComponentRenderContext.java). The pinned branch snapshot is API research, not the selected release binary.

### Ponder and Flywheel

- [Official Forge 1.20.1 dependency configuration](https://wiki.createmod.net/developers/depend-on-create/forge-1.20.1): supplies the Ponder 1.0.91 / Flywheel 1.0.5 starting coordinates; the complete Create example contains dependencies Smithing need not inherit.
- [Standalone Ponder repository](https://github.com/Creators-of-Create/Ponder).
- [Inspected 1.20.1 plugin interface](https://github.com/Creators-of-Create/Ponder/blob/09e008a1406737d2a13beb7d36503a7e6d80258d/Common/src/main/java/net/createmod/ponder/api/registration/PonderPlugin.java).
- [Scene registration](https://github.com/Creators-of-Create/Ponder/blob/09e008a1406737d2a13beb7d36503a7e6d80258d/Common/src/main/java/net/createmod/ponder/api/registration/PonderSceneRegistrationHelper.java), [scene compilation/resource loading](https://github.com/Creators-of-Create/Ponder/blob/09e008a1406737d2a13beb7d36503a7e6d80258d/Common/src/main/java/net/createmod/ponder/foundation/registration/PonderSceneRegistry.java), and [UI entry points](https://github.com/Creators-of-Create/Ponder/blob/09e008a1406737d2a13beb7d36503a7e6d80258d/Common/src/main/java/net/createmod/ponder/foundation/ui/PonderUI.java).
- [Forge dependency metadata](https://github.com/Creators-of-Create/Ponder/blob/09e008a1406737d2a13beb7d36503a7e6d80258d/Forge/src/main/resources/META-INF/mods.toml). This branch snapshot is not asserted to be the exact 1.0.91 release commit.

### GeckoLib

- [GeckoLib 4.8.4 Forge 1.20.1 release](https://www.curseforge.com/minecraft/mc-mods/geckolib/files/8285794).
- [GeckoLib 4 installation](https://github.com/bernie-g/geckolib/wiki/Installation-%28Geckolib4%29).
- [GeckoLib 4 block-entity integration reference](https://github.com/bernie-g/geckolib/wiki/Geckolib-Blocks-%28Geckolib4%29/eeb44118c3d41e2d74d90efc899f70d8d08c5d55). Verify details against the selected 4.8.4 source jar rather than newer GeckoLib 5 documentation.

### playerAnimator

- [Forge 1.20 release file](https://www.curseforge.com/minecraft/mc-mods/playeranimator/files/4587214).
- [Inspected 1.20 branch README](https://github.com/KosmX/minecraftPlayerAnimator/blob/a17ecb85e7978e63286697bc0f5ff8a7348ef055/README.md).
- [Per-player factory](https://github.com/KosmX/minecraftPlayerAnimator/blob/a17ecb85e7978e63286697bc0f5ff8a7348ef055/minecraft/common/src/main/java/dev/kosmx/playerAnim/minecraftApi/PlayerAnimationFactory.java), [player-associated access](https://github.com/KosmX/minecraftPlayerAnimator/blob/a17ecb85e7978e63286697bc0f5ff8a7348ef055/minecraft/common/src/main/java/dev/kosmx/playerAnim/minecraftApi/PlayerAnimationAccess.java), and [modifier layer](https://github.com/KosmX/minecraftPlayerAnimator/blob/a17ecb85e7978e63286697bc0f5ff8a7348ef055/coreLib/src/main/java/dev/kosmx/playerAnim/api/layered/ModifierLayer.java).
- [Keyframe playback and first-person configuration](https://github.com/KosmX/minecraftPlayerAnimator/blob/a17ecb85e7978e63286697bc0f5ff8a7348ef055/coreLib/src/main/java/dev/kosmx/playerAnim/api/layered/KeyframeAnimationPlayer.java).

**Final instruction to the implementing agent:** use the dependencies to make the current hands-on workflow clearer, more physical and more coherent. Finish the integration across the whole mod, verify the real player experience, and preserve the server’s ownership of the craft.



