# stillhere (v1.3.0)

A Minecraft **1.21.1 NeoForge** psychological horror & ARG mod with an inverted emotional arc — beginning in oppressive, terrifying hostility before slowly collapsing into overwhelming guilt, nostalgia, and existential loneliness.

> *"When you stop watching, I am just math in the dark."*

---

## What's New in v1.3.0 (Release-Ready Polish)
- **Dedicated Server & LAN Multiplayer Safety:** Per-UUID `PlayerHorrorProfile` tracking (`Anchor Base`, `MemoryBuffer`, `Post-Death Mercy`, personal meters, and teleport return coordinates across all 13 dimensions), strict client-only Mixins, and verified dedicated server boot.
- **Reactive Title Screen & Playable Phase 5 Ending:** Config-toggleable nostalgic dusk/porch/morning Title Screen reacting to your save progress, plus a full playable Phase 5 Closure credits reflection (`ClosureCreditsScreen`) leading into **`Leave the Lights On`** or **`Archive & Stop`** (peaceful read-only Museum Mode).
- **Data-Driven Music Disc, Keepsakes & 10-Node Silent Advancement Tree:** Verified 1.21.1 Jukebox playback + failsafe crafting recipe for `tape_04_sunday`, 4 dedicated keepsake items (`Still Waiting`, `Unfinished Plank`, `Left Behind`, `For You`), and a complete silent advancement tree under `data/stillhere/advancement/`.
- **Veil Shader Safe Fallback & Performance Hardening:** Automatic vanilla screen-space fallback if Iris/Oculus or GPU shader errors occur, full reset on `F3+T` resource reloads, budgeted per-tick Corruption queue, and safe bed/structure exclusion for `corrupted_player_echo`.
- **Full Localization, Audio Subtitles & Release Branding:** 100% localized `en_us.json` + subtitles on all 60 sounds, original 512×512 `stillhere_logo.png`, bundled `LICENSE`, complete `neoforge.mods.toml`, and `docs/CURSEFORGE_RELEASE_CHECKLIST.md`.

## What's New in v1.2.0
- **Full Audit & Upgrade of All 118 Existing Events + 9 New Realm Events (127 Total):**
  - Eliminated every chat-only or flat event — all `#1`–`#118` now feature multi-sensory audio, particles, animations, block changes, lighting/shader cues, smart contextual triggers (indoors vs. outdoors, cave vs. sky, water proximity, Survival vs. Creative), safe solid-ground/headroom spawning, and active ambient entity caps.
  - Added the diegetic **Field Journal** item (`stillhere:field_journal`) tracking discovered structures, visited memory realms, ARG notes, and the current emotional feel of the world.
  - Added **Empathetic vs. Aggressive Player Agency Feedback** (placing flowers/lanterns at ruins, crouching/nodding back at `OUTLINE` or `old_friend`, feeding waiting wolves -> warm dust motes, soft chimes, lowered Guilt & temporary Corruption pause; attacking entities, breaking structures, or spamming ESC escalates Terror/Guilt/Corruption).
  - Added **Clean Mid-Teleport Persistence** (safe origin restoration on relog/crash inside any `stillhere:*` dimension), smooth audio ducking, and smooth Veil shader transitions with guaranteed cleanup on death/respawn/disconnect/dimension change.
- **Complete Corruption System Overhaul (Zero Cylinder Spam!):**
  - Restricted Event `#88` Void Monoliths strictly to rare region-capped landmarks (`128`-block spacing) and removed all routine Corruption black/white pillar spam.
  - Added **12 custom glitched/corrupted blocks** (`glitch_missing_block`, `static_stone`, `bleeding_cobble`, `unloaded_grass`, `phantom_plank`, `null_glass`, `inverted_log`, `flicker_lamp`, `corrupt_barrier_seam`, `memory_ash`, `wrong_door`, `void_liquid`) with animated/procedural textures, custom sounds, and gameplay quirks.
  - Added **21 real multi-block Corrupted Structures** across Stages 0–4 — including dollhouse sliced houses, floating disconnected hallways, sky staircases, upside-down groves, `void_liquid` craters, tilted ruin clusters, floating sky doorway rings, and **`corrupted_player_echo`** (haunted partial copies of your own Anchor base!).
  - Added environmental corruption mechanics: passive mob freezes/glitches, crop-to-dead-bush swaps behind your back, phantom furnace smelting, subtle chest slot re-sorting, Stage 3–4 gravity dips & step-echo stutters, and underground CRT whine.
- **25 Naturally Spawning Lore Structures (8 Brand-New):**
  - Added `broken_bridge_archive`, `the_forgotten_dockhouse`, `memory_mailbox_row` (4th mailbox bears the player's own username), `old_server_spawn_platform`, `the_unfinished_fence_farm`, `hollow_lighthouse`, `childhood_bunker`, and `corrupted_player_echo` — all registered in NeoForge 1.21.1 worldgen (`structure/*.nbt`, `worldgen/structure`, `structure_set`, `template_pool`).
- **13 Isolated Teleport Dimensions (9 Brand-New: #119–#127):**
  - **4 Terrifying Jumpscare Realms (`#119`–`#122`):** `narrow_hall` (*The Narrow Hall*), `endless_basement` (*The Endless Basement*), `attic` (*The Attic Between Walls*), and `static_clearing` (*The Static Clearing*) — all wired into Conditional Lethality.
  - **5 Nostalgic "Remembering the Past" Realms (`#123`–`#127`):** `treehouse` (*The Half-Built Treehouse*), `last_campfire` (*The Last Campfire*), `unpacked_bedroom` (*The Unpacked Bedroom*), `quiet_pier` (*The Quiet Pier*), and `old_swing` (*The Old Swing*) — serene, timeless "back then" spaces rewarding calm respect with keepsakes, lowered Guilt, and Corruption pauses (or devastating backlash if destroyed).
- **26-Track Full Stereo Soundtrack + 34 Custom SFX:**
  - Added 6 full-length original stereo tracks (`narrow_buzz`, `black_water`, `rafters_creak`, `static_ring`, `summer_ladder`, `last_embers`) + 9 dedicated glitched-block, jumpscare, and empathy SFX (`static_crackle`, `phantom_snap`, `void_slosh`, `ballast_click`, `ceiling_splinter`, `water_erupt`, `lamp_pop`, `static_snap`, `warm_chime`).

---

## Core Design & Safety Guardrails (Unchanged)
- **Timeless "Back Then" Lore:** Unchanged `OUTLINE` model/skin and crisp classic old-Minecraft 64×32 skins on the other 5 GeckoLib entities (`BLANK_PLAYER`, `NULL_CHUNK`, `REMEMBER`, `old_friend`, `THE_HOST`).
- **Strict Filesystem Sandbox:** Optional ARG file drops remain strictly confined to `<game_dir>/stillhere_archive/`.
- **One-Trick Quit Bypass:** Theatrical "don't leave" / Fake Quit screens only ever intercept the **first** Quit attempt per trigger. Clicking Quit a second time, pressing `Alt+F4`, or closing the window **always** exits cleanly.
- **Conditional Lethality + 20-Minute Post-Death Mercy:** Toggleable `allowLethalEvents` (default `ON`) and `deathInventoryMode` (`KEEP_INVENTORY`, `GRAVE_CHEST`, `VANILLA_DROP`) inside Archive Settings.

---

## Requirements & Installation
- **Minecraft:** `1.21.1`
- **Mod Loader:** NeoForge `21.1.268` (or any `21.1.x`)
- **Required Dependencies:**
  - [GeckoLib 4.8.4](https://modrinth.com/mod/geckolib) (NeoForge 1.21.1)
  - [Veil 1.2.1](https://modrinth.com/mod/veil) (NeoForge 1.21.1)
- **Recommended Companion Pack:**
  - [Nostalgic Tweaks](https://modrinth.com/mod/nostalgic-tweaks), [Polytone](https://modrinth.com/mod/polytone), [EMF](https://modrinth.com/mod/entity-model-features) & [ETF](https://modrinth.com/mod/entitytexturefeatures)
  - Resource Packs: [Golden Days Base](https://modrinth.com/resourcepack/golden-days) + [Golden Days Alpha](https://modrinth.com/resourcepack/golden-days-alpha) + Vanilla Programmer Art

---

## Developer & Testing Commands
Requires operator permission level 2:
- `/stillhere status` — Print meters, phase, corruption stage, structures/realms discovered, lethality & Post-Death Mercy timer.
- `/stillhere force <1-127>` or `/stillhere event <1-127>` — Trigger any of the 127 events immediately.
- `/stillhere teleport <whiteout|old_house|zero_light|before_loaded|narrow_hall|endless_basement|attic|static_clearing|treehouse|last_campfire|unpacked_bedroom|quiet_pier|old_swing|exit>` — Enter/exit any of the 13 dimensions.
- `/stillhere corruption stage <0-4>` / `/stillhere corruption spawn <feature>` — Test Corruption stages & all 21 corrupted structures (`sliced_house`, `player_echo`, `floating_hallway`, `sky_staircase`, `sky_door_ring`, `void_pool`, `ash_wasteland`, etc.).
- `/stillhere block <glitch_block_id>` — Place & give any of the 12 glitched blocks.
- `/stillhere structure <name>` — Build any of the 25 structures.
- `/stillhere play <track|track_1..track_26>` / `/stillhere music <track>` — Play any of the 26 stereo soundtrack tracks.
- `/stillhere journal [open|give|status|reset]` — Inspect, obtain, or reset Field Journal progress.
- `/stillhere lethal <force|status|off|normal>` — Test Conditional Lethality & Post-Death Mercy.
- `/stillhere spawn <entity>` / `/stillhere meter <name> <0-100>` / `/stillhere phase <0-5>` / `/stillhere archive [drop|clear]` / `/stillhere closure [open|lights_on|archive_stop]` / `/stillhere reset`.

---

## Building from Source
Requires **Java 21** (pinned automatically via `gradle.properties` / toolchain):
```bash
./gradlew build
```
Output JAR: `build/libs/stillhere-1.3.0.jar`

## License
All Rights Reserved.
