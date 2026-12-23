# Changelog — stillhere

## [1.2.0] - 2026-12-23
### Full Audit & Upgrade of All 118 Existing Events + Gameplay Agency
- Audited and upgraded EVERY event `#1`–`#118` to eliminate weak/chat-only stubs, enforce solid-ground & 2-block headroom safety (`SafePlacementHelper`), enforce ambient horror entity caps (preventing pileups & TPS lag), and add contextual triggers (indoors vs. outdoors, cave vs. sky, water proximity, Survival vs. Creative).
- Added the diegetic **Field Journal** item (`stillhere:field_journal`) & parchment UI (`FieldJournalScreen`) tracking discovered structures, visited realms, clues, and poetic world feel.
- Added **Empathetic vs. Aggressive Player Agency Feedback**: placing flowers/lanterns at ruins, crouching/nodding twice at `OUTLINE`, crouching near `old_friend`, or dropping food for wolves rewards warm dust motes, `warm_chime`, lowered Guilt, and temporary Corruption pauses; attacking entities, breaking ruins, or spamming ESC escalates Terror/Guilt/Corruption.
- Added **Clean Mid-Teleport Persistence** (safe origin restoration on relog/crash inside any `stillhere:*` dimension), smooth audio ducking, and smooth 2-tick Veil shader interpolation with guaranteed cleanup on death, respawn, disconnect, and dimension change.

### Complete Corruption System Overhaul (Zero Cylinder Spam)
- Eliminated repetitive Stage 3–4 black/white vertical cylinder/pillar spam from `CorruptionEngine`; restricted Event `#88` Void Monoliths strictly to rare region-capped landmarks (`128`-block spacing).
- Registered **12 custom glitched/corrupted blocks** with animated/procedural textures, blockstates, models, custom sounds, and gameplay mechanics: `glitch_missing_block`, `static_stone`, `bleeding_cobble`, `unloaded_grass`, `phantom_plank`, `null_glass`, `inverted_log`, `flicker_lamp`, `corrupt_barrier_seam`, `memory_ash`, `wrong_door`, `void_liquid`.
- Built **21 real multi-block Corrupted Structures** across Stages 0–4: orphan fences, crooked doorframes, inverted trees, bleeding holes, one-wall corners, 16-block Alpha chunk seams, half-buried cabins, floating platforms, upside-down groves, cliff paths, dollhouse sliced houses, floating hallways, endless sky staircases, free-standing window walls, subterranean hollow room boxes, `void_liquid` pools, `corrupted_player_echo` (haunted copy of the player's own Anchor shelter), border walls, tilted stacked ruins, floating sky doorway rings, and `memory_ash` wastelands.
- Added gameplay & environment corruption anomalies: passive mob freezes/glitches, crop-to-dead-bush swaps behind your back, phantom furnace smelting, subtle chest re-sorting, Stage 3–4 brief gravity dips & step-echo stutters, and underground CRT whine/knocking.

### 8 New Lore-Rich Worldgen Structures (17 -> 25 Total)
- Registered `broken_bridge_archive`, `the_forgotten_dockhouse`, `memory_mailbox_row` (4th mailbox personalized with player username), `old_server_spawn_platform`, `the_unfinished_fence_farm`, `hollow_lighthouse`, `childhood_bunker`, and `corrupted_player_echo` with gzipped 1.21.1 `.nbt` templates, `worldgen/structure`, `structure_set`, `template_pool`, and `LiminalStructureManager` hooks.

### 9 New Teleport Dimensions & Events #119–#127 (13 Dimensions Total)
- **4 Terrifying Jumpscare Realms (`#119`–`#122`):** `narrow_hall`, `endless_basement`, `attic`, `static_clearing` (all connected to Conditional Lethality + Post-Death Mercy).
- **5 Nostalgic Memory Realms (`#123`–`#127`):** `treehouse`, `last_campfire`, `unpacked_bedroom`, `quiet_pier`, `old_swing` (rewarding calm respect with keepsakes, lowered Guilt, and 5–10 min Corruption pauses; devastating provocation backlash if broken).

### Soundtrack Expansion (20 -> 26 Stereo Tracks) + 34 Custom SFX & Commands
- Added 6 original full-length stereo tracks: `narrow_buzz`, `black_water`, `rafters_creak`, `static_ring`, `summer_ladder`, `last_embers`.
- Added 9 dedicated block, jumpscare, and empathy SFX: `static_crackle`, `phantom_snap`, `void_slosh`, `ballast_click`, `ceiling_splinter`, `water_erupt`, `lamp_pop`, `static_snap`, `warm_chime`.
- Extended `/stillhere` with `force/event <1..127>`, `teleport <all 13 realms|exit>`, `corruption stage <0..4>`, `corruption spawn <feature>`, `block <glitch_block_id>`, `structure <all 25>`, `play/music <all 26|track_1..26>`, `journal [open|give|status|reset]`, and `lethal <status|force|off|normal>`.

## [1.1.0] - 2026-12-23
### Entity Skins Overhaul (Alpha / Beta 1.7.3 Style)
- Preserved `OUTLINE` completely unchanged (model, texture, translucency, animations).
- Rebuilt & repainted `BLANK_PLAYER`, `NULL_CHUNK`, `REMEMBER`, `old_friend`, and `THE_HOST` in Blockbench using crisp 64×32 flat pixel layouts with zero smooth gradients, minimal emissives, and verified `-Z` facing:
  - `BLANK_PLAYER`: Classic faded Steve skin with sunken hollow black eye sockets and chase/twitch-only glitch tear planes.
  - `NULL_CHUNK`: Pure matte full-black (`#000000`/`#050505`) rigid player/limb void silhouette with harsh 1px static specks.
  - `REMEMBER`: Dusty desaturated Beta Steve rig with hollow 2×2 pitch-black square eyes and zero modern overlay layers.
  - `old_friend`: Classic muted dark-red flannel Alpha/Beta player skin with dim quiet eyes and blocky poppy.
  - `THE_HOST`: Tall austere full-black (`#030303`) silhouette with crisp square white/sky cutouts on face and chest.

### Natural Worldgen Structures (17 Total)
- Registered all 9 existing liminal structures + **8 brand-new structures** in NeoForge 1.21.1 worldgen (`structure/*.nbt`, `worldgen/template_pool/`, `worldgen/structure/`, `worldgen/structure_set/`, and biome tags):
  - `old_cobble_tower`, `abandoned_minecart_line`, `empty_classroom`, `floating_dirt_hut`, `empty_sandstone_hall`, `one_street_town`, `overgrown_greenhouse`, `flooded_cellar_well`.
- Added active proximity & atmospheric hooks in `LiminalStructureManager` plus `/stillhere structure <name>` support for all 17.

### Full 20-Track Stereo Soundtrack & 25 Scary SFX
- Upgraded all 11 short v1.0.0 music tracks (formerly 20–28s) to full 104–146s stereo OGG tracks (preserving `tape_04_sunday.ogg` at 122s untouched).
- Added 8 original full-length stereo tracks: `porch_dog`, `under_the_floor`, `flat_sky`, `cobble_rain`, `someone_watched`, `empty_street`, `last_heart`, `did_you_mean_to`.
- Added 9 sharper horror SFX: `heavy_door_slam`, `neck_snap`, `dog_whimper`, `muffled_crying`, `sprint_steps`, `fuse_pop`, `sub_drop`, `hurt_echo`, `glass_shatter_scare`.

### 3 New Isolated Teleport Dimensions & Events #101–#118 (118 Total)
- **Event `#101` (`The Old House` — `stillhere:old_house`):** Nostalgic twilight island cabin with a classic sitting dog staring at the door; peaceful gift path vs. terrifying blackout provocation path.
- **Event `#102` (`Zero Light` — `stillhere:zero_light`):** Flooded pitch-black subterranean maze hunted by `NULL_CHUNK` as ceiling lamps pop out sequentially toward the glowing exit door.
- **Event `#103` (`Before It Loaded` — `stillhere:before_loaded`):** Floating `3×48` Alpha neon-grass path dissolving behind your heels past motionless Steve silhouettes toward a lone freestanding oak door.
- Added 15 new terrifying events (`#104`–`#118`) and tightened Phase 0–3 pacing in `EventDirector`.

### Conditional Lethality System ("Can Kill, Not Every Time")
- Added `LethalityEngine` with fair 15–30%+ conditional lethal rolls (scaling with `<40%` HP, provocation, ignored warnings, and entity attacks).
- Added 20-minute Post-Death Mercy cooldown after any mod-caused death (0% lethal chance while active).
- Added 7 custom `DamageType` definitions and unsettling death messages (`stayed_too_long`, `looked_straight`, `forgot_way_back`, `opened_the_door`, `left_in_dark`, `wore_face`, `broke_promise`).
- Added Archive Settings config toggles: `allowLethalEvents` (default `ON`) and `deathInventoryMode` (`KEEP_INVENTORY` default, `GRAVE_CHEST`, `VANILLA_DROP`).
- Extended `/stillhere` with `force`, `teleport`, `music`, `lethal <force|status|off|normal>`, and all 17 structures / 20 tracks / 118 events.

## [1.0.0] - 2026-12-22
- Initial release with Events `#1`–`#100`, 6 GeckoLib entities, 9 liminal structures, Event `#87` Whiteout dimension, 4-layer ARG puzzle, Tension Engine, Veil shaders, One-Trick Quit bypass, and sandboxed `stillhere_archive/`.
