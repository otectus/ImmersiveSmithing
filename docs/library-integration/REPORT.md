# Library integration report (1.3.1): Patchouli, Ponder, GeckoLib 4, playerAnimator

> 1.3.2 (2026-11-26) removed Diegesis. Where this report names it as the camera's owner, read Smithing's own work view
> (`client/station/WorkView`; `docs/API.md`, *The work view*). The checks recorded here are 1.3.1's.

Handoff: `Immersive_Smithing_Patchouli_Ponder_GeckoLib_PlayerAnimator_Integration_Handoff.md` (repo root).
Plan: `docs/plans/2026-11-15-library-integration-plan.md`. Coverage manifest: [`coverage.json`](coverage.json), generated
and checked by `tools/library_coverage.py`.

Tested tree: commit `3120195` plus the uncommitted 1.3.1 working tree of 15–16 Nov 2026 (the Diegesis work and this
integration). Shipped artifact: `build/libs/immersive-smithing-1.3.1.jar` (JarJar, reobfuscated); its SHA-256 for each run
is recorded in the verification table below.

## 1. Status

Every scope row of the handoff is implemented, with the deviations and limitations stated in §11. The default Forge
1.20.1 installation delivers all four integrations: the guide, the demonstrations, the station and tool rigs and the
smith's body animations.

| Handoff area | Status | Where |
| --- | --- | --- |
| 3 Dependencies, sides, pins | done; Ponder and Flywheel bundled (§2) | `gradle.properties`, `build.gradle`, `mods.toml` |
| 4 Shared presentation architecture | done | `WorkEvents`, `work/presentation`, `client/presentation` |
| 4.3 Event and state synchronization | done, protocol 8 | `WorkEventPacket`, `SmithPosePacket`, `KnowledgePacket`, `EventLedger` |
| 4.5 Lifecycle and interruption | done | `WorkClientEvents` (logout, clone), `SmithPresence`, reload listeners, `onPonderLevelRestore` |
| 5 Patchouli book (25 subjects, live cards, help) | done | `client/guide`, `tools/guide/content.py`, `tools/generate_guide.py` |
| 6 Ponder (26 + 13 lessons, isolation, navigation) | done | `client/compat/ponder`, `guide/Lessons`, `assets/immersive_smithing/ponder/` |
| 7 GeckoLib rigs (stations, tongs, hammers) | done | `client/presentation/geo`, `art/smithing_rigs.py` |
| 8 playerAnimator (pose table, hands, observers) | done | `client/presentation/anim`, `art/smith_poses.py` |
| 9 Event coverage and effect ownership | done | §4 |
| 10 Accessibility, polish, performance | done (options, reduced motion); benchmark in §10 | `ClientConfig` `[presentation]` |
| 11 Compatibility and migration | done | §9 |
| 13 Verification | see §10; unverified items listed there | |

## 2. Dependencies and sides

| Mod id | Version (pin) | Accepted range (`mods.toml`) | Side | Distribution |
| --- | --- | --- | --- | --- |
| `patchouli` | 1.20.1-85-FORGE | `[1.20.1-85-FORGE,1.20.1-86)` | both | external |
| `geckolib` | 4.8.4 (bundles mclib 20) | `[4.8.4,4.9)` | both | external |
| `playeranimator` | 1.0.2-rc1+1.20 | `[1.0.2-rc1,1.0.3)` | client | external |
| `ponder` | 1.0.91 | `[1.0.91,1.1)` | client | **bundled (JarJar)** |
| `flywheel` | 1.0.5 | `[1.0.5,2.0)` | client | **bundled (JarJar)** |

**Bundling decision (the user's, 15 Nov 2026).** The handoff asks for ordinary external dependencies. Ponder 1.0.x and
Flywheel 1.0.x for Forge 1.20.1 have no standalone player download: Ponder's README points developers to the Create
Maven, Modrinth has no Create-team Ponder project, and its Flywheel project ends at 0.6.x for 1.19.2. External, they
would make the mod uninstallable without Create. The shipped jar therefore nests both with Forge's JarJar, as Create
does (both MIT; production artifacts, unrelocated, `META-INF/jarjar/metadata.json` with the ranges above). FML resolves
one copy of each across all mods. Patchouli, GeckoLib and playerAnimator, the libraries the handoff's no-embedding rule
is about, stay external. The plain jar is `-slim` and is not distributed.

Verified from the artifacts: Patchouli's channel requires both sides; GeckoLib's server accepts only clients with it;
Ponder accepts a server without it; playerAnimator has no channel. A dedicated server runs with the mod, Diegesis,
Patchouli and GeckoLib only (§10; the nested Ponder and Flywheel load there as they do inside Create).

## 3. Architecture

```
common  WorkEvents                   one presentation event per accepted outcome, to the station's trackers
        work/presentation/           EventLedger (dedup), SmithPresence (holds), SmithClip (28 body clips), SmithingKnowledge
        network/packet/              WorkEventPacket v2, SmithPosePacket, KnowledgePacket   (protocol 8)
        guide/                       GuideData (25 chapters -> entries), Lessons (26 catalog + 13 atlas)
client  client/presentation/         PresentationClock, SmithingPresentation (pending queue), ActorPoses, StationVisuals
        client/presentation/anim/    PlayerAnimatorPoseDriver, SmithLayer        (the only playerAnimator user)
        client/presentation/geo/     station and tool rigs, GeoClip sampler     (the only GeckoLib client user)
        client/guide/                cards, GuideNavigator, HelpTopics, GuideAnchors, LessonMappings (the only Patchouli user)
        client/compat/ponder/        plugin, storyboards, SceneKit, TutorialActorElement, ShapingRun, PonderNavigation
                                     (the only Ponder user; reached only when Ponder is loaded)
```

Ownership in the two work views (Cinematic is a Diegesis station; World view keeps the player's camera; Shoulder no
longer exists since the Diegesis step of 1.3.1):

| Concern | Owner |
| --- | --- |
| Camera, FOV, flights, clear view | Diegesis (`StationFocus`) |
| Outcomes, costs, heat, shaping, quench, fitting, results | the server's existing systems |
| Workpiece deformation and heat colours | `WorkpieceRenderer` |
| Bellows, wheel, tongs' jaws, hammer clip | GeckoLib rigs, phase from `PresentationClock` |
| Local focused tool trajectory (work view) | `SceneTools`, sampling the Gecko hammer clip |
| Visible body of every smith (third person, observers) | playerAnimator layer `immersive_smithing:work`, priority 1200 |
| Accepted impacts, sparks, completion cues | `WorkEffects` (one dispatch per accepted event) |
| Station loops (fire, hiss, scrape) | `WorkEffects` loops, real-world stations only |
| Demonstration time | Ponder scene time, through `PresentationClock` |

Caches are keyed by the block entity or level object, never by position alone, so a demonstration's stations never
share state with real ones at the same coordinates; `StationVisuals.forget(level)` runs on Ponder's level restore.

## 4. Event coverage and effect ownership

One server event per accepted outcome (`WorkEvents`, 20 types). The client takes each once (`EventLedger`: dimension,
position, station instance, piece key and serial; bounded to 512), holds an event up to 20 ticks for a station or smith
not loaded yet (at most 32), and drops stale ones (60 ticks). A refused action never plays a success: a refused blow
emits `REFUSED`, other refusals emit nothing.

| Event | Sound and particles (`WorkEffects`) | Body clip (`ActorPoses`) | Rig |
| --- | --- | --- | --- |
| STRIKE | strike, heavy or perfect strike; sparks; ash on overwork | STRIKE_LIGHT / STRIKE_HEAVY | hammer clip (work view) |
| REFUSED | cold strike | REFUSE (own smith only) | |
| PUMP | bellows; flame or smoke | BELLOWS_PUMP (hand toward the handle) | bellows `pump` |
| TURN | billet turn | TURN_BILLET | |
| DRAW, COMMIT | sparks | DRAW, COMMIT | tongs grip |
| PLACE, TAKE | | PLACE/TAKE (anvil), PLACE_LOW/TAKE_LOW (forge rest) | tongs grip/release |
| FLIP | flip | FLIP | |
| FIT | crit particles | FIT | |
| SHAPED | anvil finish | | |
| COMPLETE | work ready (pitch by grade); crit or end-rod | QUENCH_LIFT at the trough | |
| LOWER, LIFT | dripping water on lift | QUENCH_LOWER, QUENCH_LIFT | trough tongs |
| GRIND | sparks along the wheel | (none: see below) | |
| REFINED | | GRIND_EXIT | |
| STAMP | stamp; sparks | STAMP | |
| RECYCLE, CANCEL, COLLECT | | RECYCLE, CANCEL, COLLECT | |

Continuous states are synchronized by the block entities and items themselves and drive the sustained poses and rigs:
a smith in contact with the grindstone plays GRIND_ENTER then GRIND_LOOP and the wheel spins up; a smith whose piece is
in the trough plays QUENCH_HOLD; loaded tongs in hand play CARRY; a smith holding a station stands ready
(`ActorPoses.sustained`). `SmithPosePacket` carries only a smith's hold, so a player arriving mid-work sees the current
hold and never a replay of old blows.

Found and fixed during verification: actions reached through ordinary block use (right-clicking the bellows, drawing or
turning in World view) sent sequence -1, which clients reject, so their sound, sparks and pose never played.
`WorkEvents.send` now sends 0 ("answers no intent"; client intents start at 1). Caught by
`LibraryIntegrationGameTests.aRealSwordEmitsCoherentEvents`.

## 5. The Smithing Guide (Patchouli)

- Book `immersive_smithing:smithing_guide`, i18n, resource-pack contents: 7 categories, 40 entries, 10 templates (58
  generated files). The same item, advancement grant and recipe; `GuideScreen` is removed.
- All 25 chapters of 1.3.0 map to entries (`GuideData.ENTRIES`); chapter numbers still open their subjects.
- Live cards (`GuideCard` subclasses): recipe routes, materials and heat bands, process parts, fittings and quench and
  the items made this way, every process on the server (browser), quality multipliers and refinement price, eight
  settings topics, the player's own key bindings, item tags, and Watch buttons. Each says "This server" or "Example".
- No clipped text: every card tracks how far it draws; the client pack test renders every spread of the book (119) and
  fails if any card passes its page's bottom. Two overflows it found (the process card, the controls card) were fixed by
  giving each its own page.
- Contextual help (`HelpTopics`, `GuideNavigator`): the help key (tap: page, hold: demonstration) in a work view and in
  World view, the pattern book's "?" and ▶ and the Maker's Mark's "?". The topic is the refusal still on screen, else the
  part aimed at or selected, else the station; at the anvil, the piece's own process. Every refusal the server sends has
  a page (checked by the generator). Before opening: the held action stops through the ordinary intents, the work view
  ends, and the book opens once Diegesis has flown the camera back. Only the destination is remembered. While the book is
  open after help, a line says what keeps going at the station (`HelpBanner`).
- Pages are named by anchors (`GuideAnchors`, read from the entry files, so a resource pack moves them with the page).
- Datapack processes: listed in the Atlas's process browser with a live card; taught by the general anvil lesson unless a
  resource pack maps them to a lesson (`assets/<ns>/immersive_smithing/lessons/*.json`, `LessonMappings`).
- Localization: English for all new text. Translated chapter titles and the 26 passages per language that still say the
  same thing keep their 1.3.0 translations (es_es, pt_br, ru_ru, zh_cn); other text falls back to English.

## 6. Demonstrations (Ponder)

- `SmithingPonderPlugin`, registered once from client setup when Ponder is loaded. 39 scenes, one per `Lessons` entry,
  under their items (all tool tiers, index showing the iron ones), six topic tags in the index, and a hidden deep-link tag
  per lesson (`immersive_smithing:lesson/<id>`).
- Benches: six structure templates (`assets/immersive_smithing/ponder/*.nbt`) generated reproducibly by
  `tools/generate_ponder_structures.py`; stations face north, toward Ponder's camera.
- Real visuals: the real block entities, renderers, Gecko rigs and workpiece rendering run in Ponder's level; the
  demonstrating smith (`TutorialActorElement`) is a player model posed by the same playerAnimator clips at scene time,
  holding the same 3D tools.
- Rules, not a second simulation: example pieces come from bundled data; blows are applied at scene time with the
  anvil's real heat through `ShapingRules` (`ShapingRun`, `SceneKit.strike`), quenches through the trough's own state
  change (`SmithsTroughBlockEntity.enterWater`, split out of the server boundary crossing), fittings and lifts as the
  actions do them. A beat the rules refuse is counted; the pack test requires none.
- Isolation: Ponder's level is a separate client-side level whose sounds and block updates are no-ops; nothing
  registers on real players; `ModNetwork.toServer` counts every packet a client sends, and the pack test requires zero
  across compiling, opening, playing to the end and closing all 39 lessons.
- Navigation: `PonderNavigation` opens a lesson with `PonderUI.of(item, lessonTag)` (it slides from the item's first
  scene); closing to the world reopens the guide page it came from, Ponder's own back button returns to the book.
  Ponder opens its screen on the next frame, so the lesson is followed only once its screen has appeared.
- Text: positional (`text_N`), so every storyboard registers the same texts on every server and mod set; server-specific
  answers are arguments. The smoke test exports Ponder's English map; `tools/ponder_lang.py` merges and checks it (461
  lines).

## 7. GeckoLib

- Station rigs: `forge_bellows` (bellows body, board, handle; `pump`), `grindstone_wheel` (wheel); the forge and grindstone
  block entities are `GeoBlockEntity`s. The anvil and trough have no moving mechanism of their own; the trough's tongs and
  the workpiece are drawn by their renderers.
- Tools: every tier of tongs and hammers is a `GeoItem` with a 3D model in hand (`smithing_tongs`: open, grip, release,
  carry; `smithing_hammer`: strike_light, strike_heavy, stamp); inventory, GUI and ground keep the 2D sprites.
- Phase: controllers are registered idle; bones are posed by Smithing's `GeoClip` sampler from the baked animations at
  `PresentationClock` time (GeckoLib 4's model-wide clock cannot pause per world or follow a demonstration's time).
- Sources: `art/smithing_rigs.py` → `tools/generate_gecko_assets.py` (bone and clip contract checked).

## 8. playerAnimator

- Layer `immersive_smithing:work`, priority 1200 (Better Combat's idle layers 1–4 below, its attacks 2000 above), one per
  player. 28 clips × full and reduced (56 files) from `art/smith_poses.py`; legs never keyed; a left-arm action mirrors the
  clip inside its own container so blends between arms stay right; a bounded contact correction aims the working arm.
- First person is `DISABLED` (no second pair of hands). `HumanoidModelMixin` (the 1.3.0 tongs stab) steps aside while the
  layer owns the arms, and `ItemInHandLayerMixin` hides the smith's own tongs in the hand whose tongs a station rig is
  drawing (the trough), so one pair of tongs is on screen.
- Observers: poses come from accepted events and holds; death, a dimension change, logout and resource reload clear
  them at once.

## 9. Compatibility and migration

- Protocol 6 (1.3.0) → 8: 1.3.0 and 1.3.1 refuse each other at login; `LibraryIntegrationGameTests.protocolIsExactlyEight`.
- Saves: no format change. Workpieces, jobs, escrow, the guide grant flag and tool contents are untouched.
- Guide: `GuideScreen` and its `guide.immersive_smithing.<chapter>.text` lines are gone; titles are reused as entry names;
  `ClientHooks.openGuide(n)` opens chapter n's entry.
- Client config: new `[presentation]` options `workAnimations`, `stationMotion`, `tutorialMotion`.
- Create 6.0.8: bundles the same Ponder and Flywheel; one copy is resolved (§10).
- Create 0.5.x for 1.20.1 needs Flywheel 0.6.x; it cannot be installed together with 1.3.1 (two Flywheel majors cannot
  both be loaded). Not tested; use Create 6.x.
- Epic Fight's battle mode draws its own player model; the work layer is not visible there (Epic Fight owns the body).

## 10. Verification

All commands run from the repository root on 15–16 Nov 2026 against the tree described at the top.

| Check | Command | Result |
| --- | --- | --- |
| Compile (all source sets) | `gradlew-quiet.sh . compileJava`, `compileGameTestJava`, `compilePackTestJava` | PASS |
| Generated content current | `tools/generate_guide.py`, `generate_ponder_structures.py`, `ponder_lang.py`, `library_coverage.py`, `generate_gecko_assets.py`, `generate_player_animations.py`, `generate_textures.py --check`, `model_preview.py --check` | all PASS (58 book files; 6 benches; 461 lines; 39 lessons, 13 profiles, 44 patterns, 25 chapters; 8 Gecko exports; 56 clips; 41 textures; stations 40/40 cuboids) |
| Mod consistency | `python3 .mcmod-tools/check_mod.py .` | 0 errors, 0 warnings, 13 notes (tool item models registered in a loop the checker cannot see; unchanged from HEAD) |
| GameTests | `./gradlew runGameTestServer` | PASS: all 165 required (10 new) |
| GameTests with compat mods | `./gradlew runGameTestServer -PcompatMods` | PASS: all 165 required |
| Build | `./gradlew build packTestJar` | PASS; shipped jar nests Ponder 1.0.91 and Flywheel 1.0.5, reobfuscated, refmap and manifest present |
| Minimal dedicated server | `python3 tools/visual-test/multiplayer_visual_test.py --server-only --server-libraries build/prodserver/base/libraries --work-dir build/visual-test/minimal-server-1.3.1` | PASS: started and stopped with the mod, Diegesis, Patchouli and GeckoLib only; no client-only class loading; nested Ponder/Flywheel resolved by FML ([summary](validation/minimal-server-summary.json)) |
| Client smoke test | `./gradlew runClient -PsmokeTest` | PASS on the final tree: 91 checks, none failed ([result](validation/smoke-packtest-result.json); [screenshots](screenshots/)) |
| Two clients, dedicated server | `python3 tools/visual-test/multiplayer_visual_test.py --server-libraries build/prodserver/base/libraries --work-dir build/visual-test/two-client-1.3.1-libraries-2 --fullscreen-clients --timeout 600` | PASS on the production jar (SHA-256 `b061c408…1ec2`): the server ran without playerAnimator, both clients joined (protocol 8), each client's 1187 recipes matched the server's, the peer saw the leader's loaded-tongs and hammer swings, and an anvil pickup with tongs cleared on the server and both clients ([summary](validation/two-client-summary.json)). The first attempt failed one check, `leader_loaded_tongs`, from a harness race (the leader read the server's ready file before the inventory the server set had arrived); the leader now waits a second after the marker ([first attempt](validation/two-client-first-attempt-summary.json)) |
| Ultima modpack gate | `python3 tools/packtest/ultima_pack_test.py --expect spartan,shields,upgrades --label library-1.3.1-b` | PASS on the production jar (SHA-256 `b061c408…1ec2`) in an isolated copy of the 351-jar Ultima instance (which already ships Diegesis, Patchouli, GeckoLib and playerAnimator; Ponder and Flywheel came from our jar): title in 63 s, the agent's 96 checks passed including all 39 lessons played, no stack traces or errors from this mod, no crash report ([summary](validation/ultima-summary.json), [agent result](validation/ultima-packtest-result.json)). The first attempt failed two checks: in the busy pack the client ran several ticks per frame, so the agent looked for Ponder's screen before the frame that opens it, for one lesson (38 of 39 played). The agent now waits for the screen ([first attempt](validation/ultima-first-attempt-summary.json)). A config-screen mod in the pack (Jupiter) logs that it cannot edit custom enum options, ours among many mods' (Ponder's and Flywheel's included); not an error. |
| Create 6.0.8 coexistence | `python3 tools/packtest/ultima_pack_test.py --expect spartan,shields,upgrades --label library-1.3.1-create --extra-mods create-1.20.1-6.0.8.jar` | PASS on the production jar: with Create 6.0.8 (which nests Ponder `[1.0.91,)` and Flywheel `[1.0,2.0)`) and our jar (ranges in §2), the loaded mod list has exactly one `ponder 1.0.91` and one `flywheel 1.0.5`; title in 64 s, the agent's 96 checks passed including all 39 lessons, no errors from this mod, no crash report ([summary](validation/create-coexistence-summary.json), [agent result](validation/create-coexistence-packtest-result.json)) |
| Station benchmark | `./gradlew runClient -PstationBenchmark=library-integration` | RAN; no before/after comparison (see below) ([result](validation/station-benchmark-library-integration.json)) |

Station benchmark, final tree, 1280×720, vsync off, render distance 8, on the laptop's integrated GPU (Mesa Intel UHD
Graphics ADL-S GT1; the 1.2.0 benchmark in `docs/station-optimization/` ran on the NVIDIA RTX 4050, so its numbers are
not comparable):

| Scene | p50 ms | p95 ms | p99 ms |
| --- | --- | --- | --- |
| one station, idle | 11.05 | 21.78 | 23.66 |
| workshop of four, idle / active | 11.73 / 10.95 | 22.43 / 21.77 | 23.61 / 22.91 |
| 32 stations, idle / active | 11.32 / 11.39 | 21.79 / 21.97 | 23.01 / 24.35 |
| 128 stations, idle / active | 11.55 / 11.43 | 22.14 / 21.79 | 24.31 / 23.61 |
| 128 active: turning camera / night / no particles | 11.26 / 11.79 / 10.95 | 21.65 / 21.29 / 21.25 | 22.69 / 24.32 / 22.76 |

On this GPU the frame time does not move from one idle station to 128 active ones with their rigs (within 0.7 ms at
p50, 1.2 ms at p95): the integrated GPU's base world rendering dominates. That bounds the cost of the new rigs here but
is not the handoff's before/after: the tree before this integration was never a separate build (it is uncommitted work
on top of `3120195`), so no same-machine "before" run exists. To produce one: build `3120195` plus the Diegesis work
without the libraries, run both benchmarks alternately on the same GPU (several times each), and compare p95.

Smoke-test checks added for this work (all must pass): `guide_every_chapter_opens`, `guide_help_anchors_and_lesson_entries_resolve`,
`guide_datapack_process_falls_back_to_browser`, `guide_cards_fit_their_pages` (every spread), `tutorials_compile_all_39`,
`tutorial_watch_opens_first_sword`, `tutorial_close_returns_to_guide_page`, `tutorial_deep_links_land_on_their_scene`,
`tutorial_scenes_played_to_end`, `tutorial_beats_valid_under_rules`, `tutorials_send_no_packets`,
`tutorial_lang_in_lang_files`, `help_opens_guide_page`; screenshots `packtest_guide_*` and `packtest_tutorial_*`.

Not verified (no automated harness; to do by hand in a real client): a same-machine before/after benchmark (above);
classic and slim player models and armour on the smith's body; every Ponder control by hand (pause, the chapter bar,
reduced tutorial motion); a resource reload while watching a demonstration; a station replaced at the same coordinates
while an observer watches; latency, jitter and packet rates during repeated work on a remote server; reading the guide
in a language other than English beyond the migrated passages; Create 0.5.x (expected to be refused, §9).

The client smoke test above ran with the pack-test agent as it was before two later fixes to the agent itself (the
leader's wait in the two-client test, the wait for Ponder's screen); the production jar under test did not change, and
the Ultima and Create runs used the final agent.

## 11. Deviations and limitations

1. Ponder and Flywheel are bundled with JarJar instead of being external (§2; the user's decision).
2. "All three work views" are two: Shoulder view was removed by the Diegesis step of 1.3.1 before this work.
3. New guide and demonstration text is English; other languages show English for it (migrated passages and titles keep
   their translations).
4. Ponder's deep link slides from the item's first scene to the lesson; it lands on the right scene, after a short slide.
5. Epic Fight's battle mode replaces the player model; the smith's work poses are not visible in it.
6. Create 0.5.x is not supported with 1.3.1 (Flywheel 0.6 against 1.0); untested.

## 12. Coverage manifest

[`coverage.json`](coverage.json) records, for every lesson: its guide entry and Watch button, its Ponder scene
(components, topic tag, deep-link tag, bench), its process profile and the anvil patterns resolving to it, the body clips
and rigs it shows, and the automated checks that cover it; plus every bundled profile and the 25 chapters. Regenerate
with `python3 tools/library_coverage.py --write`; the default run fails if a bundled profile lacks a lesson, a pattern
lacks a profile, a lesson lacks its entry, Watch button, storyboard, bench or clips, or the manifest is stale.
