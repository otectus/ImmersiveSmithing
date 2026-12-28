# Commands

Immersive Smithing registers one root command, `/immersivesmithing`, with nine subcommands for operators and pack authors.

**Required permission level:** `2` (operator / cheats enabled).

## Subcommand reference

| Command | Arguments | Effect |
| --- | --- | --- |
| `/immersivesmithing reload` | *(none)* | Re-reads the active server config (`world` or `shared`), validates it, and runs a full datapack reload. Aborts safely before changing anything if the config has a syntax error. Syncs updated recipes, materials, and config to all connected clients. |
| `/immersivesmithing config` | *(none)* | Displays whether the server is running in `WORLD` or `SHARED` config mode, the active file path, whether `config/immersive_smithing-server.toml` exists, and any config parse errors or restart notes. |
| `/immersivesmithing material <item>` | `<item>` (Item ID) | Shows the material family, unit value, and matching rule if `<item>` is a forge metal source — or its recycling family, effective recovered units, raw units, and rule if `<item>` is recyclable equipment. Flags ambiguous items claimed by two families. |
| `/immersivesmithing recipe <item>` | `<item>` (Item ID) | Lists every active smithing recipe producing `<item>` (ID, material family, metal units, patterns, new vs structural upgrade, recoverable units, auxiliary ingredients, source recipe), any native recipes disabled for it, and all auto-detection decisions considered for `<item>`. |
| `/immersivesmithing quality` | *(none)* | Inspects the item in the caller's main hand and prints its quality label, Forge Score, Anvil Score, Faulty flag, durability multiplier, and efficacy multiplier. |
| `/immersivesmithing report` | *(none)* | Writes `logs/immersive_smithing_report.txt` (relative to the server directory) containing every auto-detection decision, retained native recipe, material ambiguity, and disabled recipe reason, and logs the summary. |
| `/immersivesmithing process` | *(none)* | Writes `logs/immersive_smithing_process_report.txt` listing every active smithing recipe's resolved process profile, how that profile was selected (`EXPLICIT`, `PATTERN`, `CLASSIFIER`, `FALLBACK`, `UNKNOWN_EXPLICIT`), and whether its client workpiece profile exists. |
| `/immersivesmithing catalog <modid>` | `<modid>` (Mod ID; tab-completes loaded mods) | Writes `logs/immersive_smithing_catalog_<modid>.json` auditing every item registered under `<modid>`: its anvil pattern, acquisition disposition and reason, smithing recipes, disabled native recipes, quality eligibility, and recycling content. |
| `/immersivesmithing session` | *(none)* | Lists every currently open Pattern Book session and every smith's active station hold (`lease`, dimension, coordinates, and `focused` vs `world view`). |

## Common pack-maker workflows

### Investigating why a modded item isn't forgeable
1. Hold or inspect the item and run `/immersivesmithing recipe <modid:item_name>`.
2. Check the **Decisions** output: it explains whether the recipe was skipped as `NON_METAL_PRIMARY`, `CUSTOM` serializer, blacklisted, or owned by an external workflow/curated integration.
3. Run `/immersivesmithing material <modid:ingot_name>` to verify the metal family and unit mapping.
4. For a full mod audit, run `/immersivesmithing catalog <modid>` and inspect `logs/immersive_smithing_catalog_<modid>.json`.

### Applying server config changes live
- In **Shared mode** (`config/immersive_smithing-server.toml`), Forge/NeoForge's file watcher does **not** reload the file automatically — run `/immersivesmithing reload` after saving edits.
- In **World mode** (`<world>/serverconfig/immersive_smithing-server.toml`), `/immersivesmithing reload` reloads both the config and datapacks in one step so recipe, blacklist, and integration changes immediately take effect and sync to clients.
