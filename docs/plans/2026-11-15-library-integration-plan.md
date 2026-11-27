# Library integration plan (1.3.1): Patchouli, Ponder, GeckoLib 4, playerAnimator

> 1.3.2 (2026-11-26) removed Diegesis. Where this plan names it as the camera's owner, read Smithing's own work view
> (`client/station/WorkView`; `docs/API.md`, *The work view*). Kept as the plan of 1.3.1.

Source: `Immersive_Smithing_Patchouli_Ponder_GeckoLib_PlayerAnimator_Integration_Handoff.md` (repo root, 15 Nov 2026).
Status and evidence: `docs/library-integration/REPORT.md` (implemented; the verification record and the remaining
limitations are there).

## 0. Baseline reconciliation

- HEAD is the reviewed commit `3120195` (1.3.0) **plus the uncommitted 1.3.1 Diegesis work**: the focused work views are
  Diegesis stations (`work/station`, `client/station`); `FocusController`, `WorkCamera`, `WorkFocusScreen`, `CameraMixin`,
  `FocusPacket` and **Shoulder view are gone**; network protocol is already **7**. That work is preserved.
- Consequences for the handoff:
  - "All three work views" becomes the two that exist: **Cinematic** (a Diegesis station) and **World**. Every view row of
    the handoff's ownership table is mapped onto these two (Shoulder's row has no counterpart).
  - Camera ownership (handoff 4.2) belongs to **Diegesis** through `StationFocus`; documentation transitions leave the
    station through `StationFocus.leave()` and wait for Diegesis to report the camera back.
  - The protocol increment is **7 → 8** (the next free number).
- Baseline checks of this exact tree (recorded 2026-11-15, before this work): GameTests 155/155 plain and `-PcompatMods`,
  client smoke test, Ultima gate and two-client harness passed. `compileJava` passes at the start of this work.

## 1. Dependency matrix (Stage A)

| Mod id | Coordinate | Side for Smithing | Range in `mods.toml` |
| --- | --- | --- | --- |
| `patchouli` | `vazkii.patchouli:Patchouli:1.20.1-85-FORGE` (`:api` compileOnly, full runtimeOnly) | BOTH | `[1.20.1-85-FORGE,1.20.1-86)` |
| `geckolib` | `software.bernie.geckolib:geckolib-forge-1.20.1:4.8.4` (bundles mclib 20 as jar-in-jar) | BOTH | `[4.8.4,4.9)` |
| `ponder` | `net.createmod.ponder:Ponder-Forge-1.20.1:1.0.91` (**bundled, JarJar**) | CLIENT | `[1.0.91,1.1)` |
| `flywheel` | `dev.engine-room.flywheel:flywheel-forge-1.20.1:1.0.5` (required by Ponder; **bundled, JarJar**) | CLIENT | `[1.0.5,2.0)` |
| `playeranimator` | `dev.kosmx.player-anim:player-animation-lib-forge:1.0.2-rc1+1.20` | CLIENT | tested release |

Verified from the artifacts: Patchouli's channel requires both sides; GeckoLib's server accepts only clients with it;
Ponder's client accepts a server without it (`ABSENT`); playerAnimator has no channel; Flywheel ignores display tests.
Create 6.0.8 (Forge 1.20.1) bundles exactly Ponder 1.0.91 and Flywheel 1.0.5, so a pack with Create resolves one copy.

**Distribution decision (15 Nov 2026, the user's choice):** Ponder 1.0.x and Flywheel 1.0.x for Forge 1.20.1 have no
standalone player download (Ponder's README points developers to the Create Maven; Modrinth has no Create-team Ponder
project, and its Flywheel project stops at 0.6.x for 1.19.2). As plain external dependencies they would make the mod
uninstallable without Create, so the shipped jar bundles them with Forge's JarJar (both MIT), exactly as Create does;
FML keeps one copy when Create is present. This deviates from handoff 3.2's "ordinary external dependencies", which
targets the animation libraries: Patchouli, GeckoLib and playerAnimator stay external. The shipped jar is the jarJar
task's (no classifier, reobfuscated); the plain jar is `-slim`.
Duplicate profile jars (GeckoLib in the Boomsticks profiles, playerAnimator in Better Combat, Patchouli in TerraFirma) are
removed from `epicKnightsJars` because the main configuration now provides them.

## 2. Architecture

```
common  work/presentation/   PresentationEvent fields, EventLedger (dedup), SmithActivity, RigContracts, PoseClips
        network/packet/      WorkEventPacket v2, SmithPosePacket, KnowledgePacket   (protocol 8)
        guide/               GuideData (25 chapters -> entry ids), Lessons (catalog + atlas, component, tag, entry)
client  client/presentation/ SmithingPresentation (coordinator), PresentationClock/Contexts, EffectDispatcher,
                             ActorPoses (+ SmithPoseDriver), StationRigs, ToolRenderContext
        client/presentation/anim/   PlayerAnimatorPoseDriver (only playerAnimator user)
        client/presentation/geo/    station + tool Gecko renderers, GeoClip sampler (only GeckoLib client user)
        client/guide/        GuideNavigator, KnowledgeView, Patchouli components (only Patchouli user)
        client/compat/ponder/ SmithingPonderPlugin, scenes, TutorialActorElement, PonderNavigation (only Ponder user)
```

Rules: common state uses Smithing ids and plain data; library calls stay in their adapter package; a bone has one
transform owner per phase; two paths never draw the same tool or piece in one view.

### Ownership table (two views)

| Concern | Owner |
| --- | --- |
| Camera, FOV, flights, clear view | Diegesis (`StationFocus`) |
| Outcomes, costs, heat, shaping, quench, fitting, results | existing server systems |
| Workpiece deformation, heat zones | `WorkpieceRenderer` (unchanged) |
| Bellows, wheel, trough tongs, tool articulation | Gecko station/tool rigs, phase from `PresentationClock` |
| Local focused tool trajectory (anvil hammer, forge tongs) | `SceneTools` + Gecko work rig (local smith only; Diegesis hides their body) |
| Visible torso/arms (third person, observers) | playerAnimator layer `immersive_smithing:work` (priority 1200) |
| Accepted impacts, sparks, completion cues, loops | `EffectDispatcher` (one ledger, see REPORT) |
| Tutorial time, replay | Ponder scene time via `PresentationClock` context |

## 3. Protocol 8

- `WorkEventPacket`: dimension, pos, station instance, **server serial** (unique per server run), type (validated),
  actor entity id + UUID, **hand**, client sequence, x/y/z, strength, data, **piece key** (hash of job/piece id),
  **game time**. `GRIND` now carries the contact smith.
- `SmithPosePacket` (S2C): an actor's station hold (dimension, pos, instance, kind, hand, since) on lease changes and
  to new trackers (`PlayerEvent.StartTracking`). Continuous states already synced by block entities (grindstone
  contact, trough quencher/immersion, held loaded tongs) are derived, not re-sent.
- `KnowledgePacket` (S2C): generation, process profiles (NBT), pattern map, material families with heat bands, fuel
  rule and source examples; sent at login, datapack sync and `/immersivesmithing reload`. Bounded counts.
- Client: validation → `EventLedger` (dimension + serial, bounded) → bounded pending queue (20 ticks / 32 events) for a
  missing actor or block entity → coordinator. Wrong dimension/instance dropped without loading chunks.

## 4. Stages and checkpoints

A. deps, metadata, compile, dev client boot, dedicated server minimal boot, Create coexistence.
B. protocol 8 + coordinator + effect dispatcher + pose driver + first rigs, verified with the two-client harness.
C. all rigs (forge bellows/tongs, anvil rig, trough rig, grindstone wheel, 4 tongs + 4 hammers), all clips × hands,
   all events of handoff §9, lifecycle resets, render contexts.
D. Patchouli book (6 categories + Process Atlas; 25 migrated subjects; live cards; contextual help) and Ponder (26
   catalog lessons + 13 atlas lessons, structures, storyboards, actor element, navigation, lang export).
E. tests, docs, final matrix on the final tree.

## 5. Risks and decisions

- GeckoLib 4.8.4 controllers run on a model-wide clock; scene-time determinism, pause and late-observer phases need
  explicit phase control. Decision: rigs register their controllers, but bone phases are evaluated by Smithing's
  `GeoClip` sampler over GeckoLib's baked animations in `GeoModel#setCustomAnimations`, from `PresentationClock`.
- Ponder deep links: `PonderUI.of(ItemStack, PonderTag)` jumps to the first scene carrying a tag; each lesson gets a
  hidden lesson tag (not in the index) on its primary component. No Ponder internals are subclassed.
- Ponder scene text must exist in lang files: the pack-test agent exports Ponder's English map
  (`PonderLocalization#provideLang`) and `tools/ponder_lang.py` merges/validates it.
- Patchouli components are instantiated reflectively from page JSON; every component guards its own failures and
  draws a readable fallback.
- Epic Fight battle mode renders its own player model; the work layer is simply not visible there (documented).
- Translations: new book/tutorial text is English; entry titles reuse the existing translated chapter titles.
