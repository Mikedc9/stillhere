# Changelog — stillhere

## [1.7.0] - 2027-01-02
### Custom Player Base & Zero Light Repeating Labyrinth
- Replaced `abandoned_player_base.nbt` with the custom handcrafted `player-base.nbt` (`23×12×15`) and updated `LiminalStructureManager.buildAbandonedPlayerBase` bounds.
- Added `zero_light_corridor.nbt` (`4×5×27`) and rebuilt `DimensionEventController.enterZeroLight` into a disorienting 3×3-hub repeating, turning labyrinth with cross-corridors, loops, two deceptive dead-end branches (`WRONG_DOOR` trap + `"WRONG WAY"` sign), popping redstone wall torches, and a hidden dimly lit oak exit door at Hub `(2, 2)`.

### Shorter, Darker Scary Dimensions
- Reduced `ambient_light` (`0.06–0.08`), tightened dark fog planes (`3..18 blocks`), and stripped bright floodlights across `zero_light`, `narrow_hall`, `endless_basement`, `attic`, `static_clearing`, and `the_below` so players can barely see while still navigating and spotting glowing monsters.
- Shortened dimension stay times across all 14 realms (`whiteout` ~38s, `zero_light` ~65s, `before_loaded` ~55s, `narrow_hall`/`endless_basement`/`attic`/`static_clearing`/`the_below` ~40–43s, memory realms ~14s reward + 2s sneak exit / ~45s cap).

### Fixed `NULL_CHUNK` Wall-Clipping, Terrifying Animation & Emissive Horror Entities
- Removed wall-clipping `setPos` movement from `NullChunkEntity` and `DimensionEventController`; gave `NULL_CHUNK` proper `PathfinderMob` attributes (`MOVEMENT_SPEED=0.34`, `STEP_HEIGHT=1.15`) and corner-turning navigation + door-opening.
- Overhauled `null_chunk.animation.json` with a violent broken-neck snapping stride (`blink_rush`) and shuddering corridor unfold (`unfold_corridor`).
- Generated 6 full-bright `_glowmask.png` emissive textures (`null_chunk`, `seen`, `unseen`, `blank_player`, `outline`, `remember`) and wired `AutoGlowingGeoLayer` + minimum block-light visibility floors in `StillHereEntityRenderers`.

### Chair-Jumping Jumpscares & 8 New Loud Horror SFX (55 Total SFX)
- Regenerated 12 high-contrast **256×256** close-up horror jumpscare face textures and upgraded `EntityJumpscareOverlay` with a 2-tick dead-black silence cut, explosive `94% -> 148%` screen lunge, `±34°` multi-axis camera snap, FOV slam `28° -> 118°`, and Flash Guard safe mode.
- Added 8 new loud mono horror SFX (`scream_shriek_loud`, `metallic_screech_slam`, `corridor_roar_stinger`, `neck_crack_lunge`, `static_burst_scream`, `whisper_choir_burst`, `door_bang_violent`, `breath_in_ear_loud`) and dual-layered jumpscare playback in `SoundDirector`.

## [1.6.0] - 2027-01-01
### Complete 26-Structure Audit, Block-Connection & Interior Fixes
- Recomputed exact `north`/`south`/`east`/`west` (and wall `low`/`up`) connections across all **26 `.nbt` structures** and added `SafePlacementHelper.refreshBlockConnections` to all Java structure & dimension builders (`LiminalStructureManager`, `CorruptionEngine`, `DimensionEventController`, `ExtendedRealmsController`) — eliminating isolated glass-pane rods, disconnected fences, walls, iron bars, and half-beds.
- **`abandoned_player_base` fixes:**
  - Switched front double doors `(6..7, 1..2, 2)` to open **outward** (`facing=north`, matched hinges).
  - Relocated 2nd-floor stairs from `x=2` to `x=4` so the 2nd floor has 3 full blocks of headroom (and uncovered the west-wall glass panes).
  - Added the missing 2nd-floor corner fence block at `(8, 5, 7)` and moved the east wall window off the oak door frame (`(12, 2, 3..4)`).
  - Connected all 1st- and 2nd-floor double chests (`left`/`right`), stacked the formerly roof-blocked 2nd-floor double chest cleanly on top of `(4..5, 5, 12)` at `(4..5, 6, 12)` with open air above (preserving all loot NBT), and moved the 2nd-floor crafting table to `(6, 5, 12)`.
- **`floating_dirt_hut` fix:** Removed the extra interior layer of dirt blocking the floor & doorway in both `floating_dirt_hut.nbt` and `LiminalStructureManager.buildFloatingDirtHut`.

### 10-Block Entity Fog, 4× Rarer `SEEN`/`UNSEEN`, Mid-Sleep Jumpscares & Slower Corruption
- **Close-Range Entity Fog (`EntityFogController`):** Changed `DETECTION_RADIUS` from `75.0` to **`10.0`** blocks with lighter fog planes (`10..58 blocks`) and relaxed Stage 3–4 Overworld fog (`56..86 blocks`) so distant horror entities stay clearly visible from afar.
- **4× Less Frequent `SEEN` & `UNSEEN`:** Reduced `overworld_stalkers.json` weights (`seen: 14 -> 4`, `unseen: 12 -> 3`), added spawn-predicate rarity gating & 128-block regional cap, and cut cover-peeking & base-watcher weights by 4×.
- **Mid-Sleep Jumpscares (`SleepHorrorController`):** Added direct mid-sleep full-screen `ENTITY_JUMPSCARE` + remastered audio hits while lying in bed (`#139 Standing Over The Bed`, `#142 Dream-Flash Corridor`, `#143 Someone Else In The Room`) before jolting awake cleanly.
- **Slower Corruption:** Reduced passive Corruption rates across Phases 0–4 (~42% slower) in `TensionEngine` and reduced guilt-to-corruption spillover (`0.22 -> 0.12`) in `StillHereSavedData`.

### New 14th Dimension (`stillhere:the_below`, Event `#145`) & Scarier Horror Realms
- Added **`stillhere:the_below`** (`data/stillhere/dimension/the_below.json`, `dimension_type/the_below.json`, `ExtendedRealmsController.enterTheBelow`, Veil/fog profiles, Field Journal, `/stillhere teleport the_below`, `/stillhere force 145`).
- Wired structure-triggered portal in `LiminalStructureManager`: walking to the far terracotta end of the submerged stone tunnel inside **`flooded_cellar_well`** (works for both natural worldgen AND command-spawned structures, with a 4-minute anti-loop cooldown) pulls the player into `stillhere:the_below`.
- Upgraded **`zero_light`**, **`narrow_hall`**, **`endless_basement`**, **`attic`**, and **`static_clearing`** with remastered jumpscare audio signatures, mid-realm peripheral darts, binaural behind-shoulder exhales/steps, `CAMERA_PUNCH` recoils, and surprise sightings.

## [1.5.0] - 2027-01-01
### Corrupted Steve (`BLANK_PLAYER`) Distant Overworld Stalking
- Added natural Overworld stalking behavior for `BLANK_PLAYER` via `StalkerBehaviorDirector` and `BlankPlayerEntity.setDistantOverworldStalker(true)`:
  - Spawns far away (**40–68 blocks**) on solid dry ground (tree edges, hilltops, plains — strictly out-of-FOV, never in water or walls), standing completely motionless facing the player with its signature tilted head (`head_tilt_40_snap`).
  - **Exact 5-Second Vanish Rule:** Starts a **100-tick (5-second)** countdown the instant the player actively looks directly at it (server `ClipContext.Block.VISUAL` check), continuing its motionless tilted stare with a brief subtle glitch twitch and faint hum (zero chase, zero damage), then vanishing cleanly in ash/smoke.
  - Despawns silently if never looked at after ~18 seconds (`360` ticks) or if the player approaches within `14` blocks.

### Entity Spawn Distance, Strict 1.5s (30-Tick) Gaze Lock & Dynamic Entity Fog
- **Further Natural Spawn Radii & Tracking Range:** Pushed natural Overworld stalker spawns back to **32–64 blocks** in open sky (`40–68` for `BLANK_PLAYER`) and **18–32 blocks** inside tight caves/corridors with solid-ground, 2+ headroom, and out-of-FOV (`dot < 0.52`) validation. Raised `clientTrackingRange` to `96` across all stalker entities so distant silhouettes render cleanly.
- **Strict 1.5-Second Gaze Lock (`GazeLockHelper`):** Refactored look detection for `SEEN`, `UNSEEN`, and `OUTLINE` to require a tight direct view cone (`dot >= 0.965` aimed at the entity's bounding box) AND unobstructed server raycast (`ClipContext.Block.VISUAL`) held continuously for **30 ticks (1.5s)** (configurable via `gazeLockTicks`, 3-tick mouse jitter grace, fast look-away decay), emitting subtle escalating dread feedback (FOV tighten + rising low drone/exhale) right before snapping.
- **Dynamic Entity-Proximity Fog (`EntityFogController`):** Smoothly rolls in cold-dusk/pale-gray fog (`~2.5s` lerp) in the Overworld via `ViewportEvent.RenderFog` and `ComputeFogColor` whenever `SEEN`, `UNSEEN`, `BLANK_PLAYER`, `OUTLINE`, or `NULL_CHUNK` is active within **75 blocks** (keeping silhouettes visible at ~28–45 blocks while swallowing the horizon), fading smoothly back out (`~3.5s`) when gone. Never overrides `Whiteout` or custom dimensions and resets cleanly on disconnect/respawn/dimension change.

### Remastered Jumpscare Audio & Proximity-Only Screen Thuds Fix
- **Louder, Horrifying Jumpscare Audio:** Synthesized 5 distinct entity jumpscare audio signatures (`jumpscare_seen`, `jumpscare_unseen`, `jumpscare_blank_player`, `jumpscare_null_chunk`, `jumpscare_snap`) and remastered all core jumpscare SFX (`snap_boom`, `static_snap`, `sub_drop`, `glass_shatter_scare`, `neck_snap`, `glitch_static`) to clean **mono** with 0.08–0.12s silence pre-cuts, 40–70 Hz sub-bass punches, metallic/analog dissonant shrieks, sharp cracks, 2s tinnitus tails, aggressive music/ambient ducking (`JUMPSCARE_DUCK`), and verified post-Vorbis peaks (`-0.8` to `-1.4 dB`, zero clipping).
- **Eliminated Repeated Idle Screen Thuds:** Removed the ambient `ClientHorrorState.terror >= 70.0f` heartbeat loop from `EntityJumpscareOverlay`. Heartbeat pulses (`sfx.heartbeat_thump`) are now strictly gated to **real horror entity or Corrupted Animal proximity (`<= 36 blocks`)** (or active chase/Event `#136` surges), scaling smoothly by distance with clean minimum cooldowns and instant cutoff.

### Smarter Entity AI & Spatial 3D Horror SFX Pack
- Added **partial-body peeking & smooth cover ducking** (`SafePlacementHelper.findCoverPeekSpot`, `AbstractStillHereEntity.tickPeekCoverDuck`) for `OUTLINE`, `SEEN`, and `UNSEEN` behind tree trunks, cabin corners, hill crests, and windows.
- Added nighttime **partial safe-zone erosion** (snuff single corner torch, brief glass press, closed door rattle), **investigation bait traps** around dark bends/ridges, and **~22% aborted scares** that duck audio and creep fog before aborting cleanly into dead silence.
- Added **8 new mono 3D spatial horror SFX** (`heartbeat_thump`, `ghost_pickaxe` + sealed `1x2` dying-torch stone cavity, `wrong_footstep` 0.5s after stopping on stone/grass, `upstairs_chest` creak overhead while sorting storage, binaural `behind_exhale`, `wrong_mob_vocal`, `corrupted_animal_screech`, `breaker_pop`) plus a **subtitle-only invisible stalker** in total audio silence.

### Creepy Passive Animals & Hit-Triggered Corrupted Animals
- Added `ModAttachments` (`CORRUPTED_ANIMAL` serialized + synced `Boolean`, `STARE_FOLLOW_TICKS` synced `Integer`), `PassiveAnimalHorrorManager`, and `CorruptedAnimalOverlayLayer`.
- **Uncanny Animal Staring & Slow Following (`StareFollowPlayerGoal`):** Injected via `EntityJoinLevelEvent` into passive land animals (capped 1–3 within 32b); freezes wandering, locks eyes on the player, and slowly walks toward them (`0.52x`), stopping 2.5–3b away with **0 damage & 0 jumpscares** and rare `wrong_mob_vocal`.
- **Hit-Triggered Corrupted Animals:** Hooked `LivingDamageEvent.Post`; 0% at 0% Corruption scaling smoothly to 18% cap at 100% Corruption (regional cap 3 per 48b). Strips flee/panic goals, adds Zombie-like chase & custom safe melee attack (`3–5 HP`, obeying `allowLethalEvents`), boosts HP (18–24) and speed, renders dark void/crimson overlay & particles, plays `corrupted_animal_screech`, and rolls ~52% chance of non-overlapping viewport text via `ViewportTextLayoutManager`.

### 7 New Sleep-Triggered Horror Events (`#138`–`#144` -> 144 Total Events)
- Added `SleepHorrorController` hooking `CanPlayerSleepEvent`, `SleepFinishedTimeEvent`, `PlayerWakeUpEvent`, and `PlayerTickEvent.Post` with per-player cooldowns and safe spawn-point preservation:
  - `#138 The Wrong Morning`, `#139 Standing Over The Bed`, `#140 Circling The House`, `#141 Sleepwalk Relocation`, `#142 Dream-Flash Corridor`, `#143 Someone Else In The Room`, and `#144 The False Dawn`.
- Updated `/stillhere` commands (`force/event <1..144>`, `spawn blank_player_stalker`, `animal <stare|corrupt>`, `fog <status|test|clear>`, remastered `jumpscare <entity>`), Field Journal sleep notes, Archive Settings config toggles, and `en_us.json`.

## [1.4.0] - 2026-12-31
### Two Brand-New Overworld Entities (`SEEN` & `UNSEEN`)
- Built, textured, rigged, animated, and visually verified both entities in Blockbench MCP (`geckolib_model`, `-Z` facing, `0` geometry issues) and added natural Overworld Biome Modifier spawns (`overworld_stalkers.json`) with dry-ground and regional-cap spawn predicates:
  - **`SEEN`** (`stillhere:seen`): Tall gaunt monochrome stalker with staring eyes and unhinged lunge jaw (`idle_stare`, `aggro_snap`, `sprint_chase_fast`, `jumpscare_lunge`). Stays still until looked at within 48 blocks (server dot-product + LOS check), then chases faster than player sprint, leaping 1-block ledges and flinging wooden doors open. Catch slams a full-screen `SEEN` jumpscare and applies **Corruption-scaled damage (`2–16 HP`, config-tweakable)** that is **strictly non-lethal** (always clamped `>= 1.0F` HP regardless of `allowLethalEvents`). Silently vanishes after `7–10s` unseen.
  - **`UNSEEN`** (`stillhere:unseen`): Pale hollowed no-chase stalker (`idle_lurk`, `head_snap_lock`, `direct_jumpscare_face`). Looking directly at it (30b LOS) or approaching within ~4.2 blocks instantly triggers a full-screen `UNSEEN` jumpscare and vanishes. Applies **exact per-UUID direct HP damage** persisted in `PlayerHorrorProfile.unseenEncounterCount`: **1st = `0 HP`**, **2nd = `4 HP`**, **3rd = `7 HP`**, **4th = `10 HP`**, **5th+ = `13 HP`** (honors `allowLethalEvents`). Silently vanishes after `7–10s` unseen.
- Added `/stillhere spawn <seen|unseen>`, `/stillhere entity unseen <status|reset>`, `/stillhere jumpscare <entity>`, and 4 Archive Settings config fields (`seenUnseenDespawnTicks`, `seenBaseDamage`, `seenMaxCorruptionBonusDamage`, `unseenUnseenDespawnTicks`).

### Maximum Horror Overhaul & Events `#128`–`#137` (137 Total Events)
- Added dedicated **`EntityJumpscareOverlay`** with 18 bespoke 128×128 pixel-art close-up horror frames, 2-frame twitch, RGB chromatic splits, VHS vertical roll bars, scanlines, FOV slam (`70->38->108->70`), micro screen-roll tilt, and full **Photosensitivity / Flash Guard** compliance.
- Wired entity-on-screen jumpscares into `#46`, `#48`, `#49`, `#50`, `#51`, `#54`, `#78`, `#82`, `#87`, `#102`, `#104`, `#106`, `#107`, `#109`, `#110`, `#111`, `#116`, `#117`, `#119`–`#122`, `SEEN`, `UNSEEN`, and `#128`–`#136`.
- Added **10 new terrifying events (`#128`–`#137`)**:
  - `#128 Look Behind You` (dead silence + binaural rear-ear whisper + 0.6s ~175° camera turn onto entity + jumpscare)
  - `#129 Peripheral Dart` (outer 15% viewport silhouette sprint + sharp binaural whoosh)
  - `#130 Blackout Torch Wave` (linear advancing wall of darkness extinguishing torches toward the player with wet sprinting splashes)
  - `#131 Behind The Inventory Grid` (hollow staring eyes & claws peering behind container GUIs -> immediate lunge on ESC/close)
  - `#132 The Lightning Freeze` (3 silent strobe flashes advancing a frozen figure `24 -> 11 -> 3` blocks before blackout slam)
  - `#133 Fake Player Knock & Window Stare` (forged join message + figure pressed outside nearest glass pane slamming when approached)
  - `#134 The Hands at the Edge` (creeping pale hands along bottom screen edges in darkness; vanish in torchlight)
  - `#135 Bed Denial / Under The Floor` (`CanPlayerSleepEvent` refusal + violent mattress banging + temporary 1-block floor crack stare)
  - `#136 Heartbeat Panic Sync` (accelerating thumping heartbeat + crimson edge pulse -> dead air -> sudden binaural snap)
  - `#137 Upward Rain / Ash Gravity Flip` (rising rain/ash streams + mobs frozen staring straight up under storm choir)
- Added binaural 3D spatial rear-ear audio (`SoundDirector.playBinauralBehind`), passive phantom echoing footsteps, compressed high-Terror Mercy Windows (`1.5–4 min`), elevated Snap weights, and rare **Double-Wave / Fake-Relief Scares**.

### New Structure #26: `abandoned_player_base`
- Built and registered a dry-land 2-story survival player base (`abandoned_player_base.nbt` + `stillhere:dry_jigsaw` worldgen + `/stillhere structure abandoned_player_base`) with **3 staged Armor Stands** (Iron enchanted, Iron enchanted, Iron + **Diamond Leggings**), **3 beds**, **8 loot chests** + lore note, **6 furnaces** (one stocked with raw iron + coal), **3 crafting tables**, and a fenced outside survival farm with a contained internal irrigation trough.

### Teleport Realm Pacing, Visibility & Whiteout Fog Fixes
- Extended stay durations across all **13 dimensions** (`whiteout` ~18s buildup + ~35s chase / 75s cap; `zero_light` 150s; `before_loaded` 84-block ~120s crossing; `narrow_hall`, `endless_basement`, `attic`, `static_clearing` 90–95s; all 6 memory realms award keepsakes at ~22s then let players linger up to ~95–105s with 3s-sneak exit).
- Raised `ambient_light` across all 13 `dimension_type` JSONs (`0.22–0.28` dark scary realms, `0.48–0.68` twilight/memory realms, `0.82` whiteout), added diegetic light sources, and lifted Veil shader shadow floor so horror stays readable low-light rather than pitch-black `#000000`.
- Cut **`Whiteout` (#87)** fog by **>50%**: linear fog pushed from `near=3, far=16` to **`near=38, far=68`**, and Veil whiteout fog intensity cut from `0.78` to **`0.32`** (`0.41x`).

### Worldgen Water-Spawn Fix, `empty_classroom` Fix & Floating Block Audit
- Added custom **`stillhere:dry_jigsaw`** (`DryLandJigsawStructure`) sampling all 9 footprint points (center, corners, edge midpoints) across `WORLD_SURFACE_WG`, `OCEAN_FLOOR_WG`, and `NoiseColumn`, plus stripped all aquatic biomes from structure tags and added `SafePlacementHelper.isDrySolidFootprint` for dynamic spawns — preventing all **26 structures** and Corruption features from ever generating on or under water.
- Fixed **`empty_classroom`**: rotated all 24 oak stair seats **180°** (`south` -> `north`) to face the pale green chalkboard and placed a solid `stripped_oak_log` podium under the `"attendance: 1"` sign.
- Audited and fixed **100% of floating torches, wall torches, signs, hanging lanterns, and banners** across all 26 `.nbt` structures, Java builders, and 13 dimensions (`0` violations verified by `StructureAuditVerification`).

### Non-Overlapping Viewport Text (`ViewportTextLayoutManager`)
- Replaced ad-hoc viewport text draws with a centralized slot manager (`TOP_BAND`, `UPPER_CENTER`, `CENTER_HERO`, `LOWER_CENTER`, `CORNER_GLITCH_LEFT/RIGHT`) featuring `Font.split` wrapping (`<=72%` width), clamped jitter, deduplication, priority preemption, and HUD/Subtitle exclusion verified across GUI Scales 1–4.

## [1.3.0] - 2026-12-23
### Dedicated Server & Multiplayer / LAN Safety
- Audited all classes and Mixins (`stillhere.mixins.json` strictly client-side; zero client-only imports in common/server code).
- Added per-UUID `PlayerHorrorProfile` storage inside `StillHereSavedData` for per-player `Anchor Base`, `MemoryBuffer`, `Day 1` snapshots, personal `Cling`/`Guilt`/`Ache`, `Post-Death Mercy` cooldown, Field Journal delivery, and saved teleport return coordinates across all 13 dimensions.
- Smoke-tested clean dedicated server boot via `./gradlew runServer`.

### Reactive Title Screen & Playable Phase 5 Closure Ending
- Added config-toggleable **Custom Reactive Title Screen** (`StillHereClientConfig.enableCustomTitleScreen`, default ON) with an original procedural faded golden dusk / doorway backdrop that quietly reacts to world state (`INITIAL` golden dusk + `left_on_read`, `MID_HORROR` dim mist + *"you left the door open."*, `ARCHIVED` sunlit morning + warm chime).
- Built the complete playable **Phase 5 Closure** sequence (`ClosureCreditsScreen` -> `ClosureChoiceScreen`): plays clean un-detuned `turn_off_the_lights` piano, fades gently through 6 minimalist closing reflection stanzas, and offers **`Leave the Lights On`** (calm golden-hour survival) or **`Archive & Stop`** (peaceful read-only Museum Mode preventing grief/corruption/hostiles and updating the Title Screen).

### Data-Driven Music Disc, Keepsakes & Silent Advancement Tree
- Verified 1.21.1 `data/stillhere/jukebox_song/tape_04_sunday.json` and added a failsafe crafting recipe (`data/stillhere/recipe/tape_04_sunday.json`) so `tape_04_sunday` plays in any vanilla Jukebox and can be recovered if lost.
- Registered 4 dedicated keepsake items (`Still Waiting`, `Unfinished Plank`, `Left Behind`, `For You`) dropped by their respective memory realms and grouped cleanly in the `stillhere` Creative Tab alongside the Field Journal, `tape_04_sunday`, and all 12 glitched blocks.
- Added a **10-node silent Advancement Tree** (`data/stillhere/advancement/`) tracking Night 1, Second Knock, Whiteout, All 4 Scary Realms, All 6 Memory Realms, Hidden Disc, Decoded Final Letter, Unloaded Dock, and Phase 5 Closure.

### Shader Fallback, Performance Hardening, Localization & Release Branding
- Wrapped `VeilShaderController` with automatic **Iris/Oculus & shader-compile fallback** to vanilla screen-space vignette/tint/glitch overlays (single clean warning, zero crashes or stuck black screens) plus full state resets on death, respawn, dimension change, logout, and `F3+T` resource reload.
- Added a budgeted per-tick block-mutation queue (`MAX_BLOCKS_PER_TICK = 24`, strict `level.isLoaded` check) in `CorruptionEngine` and safe bed/chest/structure exclusion for `corrupted_player_echo`.
- Completed full `en_us.json` localization (150+ keys) and `"subtitle"` entries for all 60 sound events in `sounds.json`.
- Created original 512×512 PNG logo (`stillhere_logo.png` & `docs/curseforge_logo_512.png`), bundled `LICENSE`, completed `META-INF/neoforge.mods.toml`, added `docs/CURSEFORGE_RELEASE_CHECKLIST.md`, and passed full privacy/leak audit.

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
