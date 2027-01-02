# stillhere (v1.7.0)

A Minecraft **1.21.1 NeoForge** psychological horror & ARG mod with an inverted emotional arc — beginning in oppressive, terrifying hostility before slowly collapsing into overwhelming guilt, nostalgia, and existential loneliness.

> *"When you stop watching, I am just math in the dark."*

---

## What's New in v1.7.0 (Custom Player Base, Zero Light Repeating Labyrinth, Darker/Faster Dimensions, Emissive Horror Entities, Chair-Jumping Jumpscares & 8 Loud Horror SFX)
- **Custom Player Base Structure:** Replaced `abandoned_player_base.nbt` with the custom handcrafted `player-base.nbt` (`23×12×15`, full farm, armor stands, connected blocks).
- **`Zero Light` Repeating, Turning Labyrinth (`zero_light_corridor.nbt`):** Rebuilt `stillhere:zero_light` into a disorienting multi-junction turning labyrinth stamped from the custom `zero-light.nbt` corridor with loops, cross-corridors, deceptive dead-end branches, fake `WRONG_DOOR` traps, popping redstone torches, and a single hidden dimly lit wooden exit door.
- **Shorter, Punchier, Darker Scary Dimensions:**
  - Tightened stay durations across **all 14 dimensions** (`whiteout` ~38s, `zero_light` ~65s, `before_loaded` ~55s, `narrow_hall`/`endless_basement`/`attic`/`static_clearing`/`the_below` ~40–43s, nostalgic memory realms ~14s reward + 2s sneak exit / ~45s cap) so realms feel relentless and gripping instead of slow.
  - Lowered `ambient_light` (`0.06–0.08`) and trimmed bright floodlights across all scary dimensions so you can barely see the walls & turns — just enough to navigate and spot the monsters lurking ahead.
- **Fixed `NULL_CHUNK` Wall-Clipping + Terrifying New Moving Animation:**
  - Removed wall-clipping `setPos` teleports in `NullChunkEntity` and `DimensionEventController` — `NULL_CHUNK` now uses genuine `PathfinderMob` navigation (`MOVEMENT_SPEED=0.34`, `STEP_HEIGHT=1.15`), physically turning corners down corridors and flinging doors open without passing through solid blocks!
  - Completely overhauled `null_chunk.animation.json` with a violent broken-neck snapping head (`±64°`), hunched shuddering torso, elongated clawing arms, and frantic asymmetrical striding legs.
- **Easier-to-See, Scarier Horror Entities (`AutoGlowingGeoLayer`):**
  - Added full-bright emissive `_glowmask.png` eyes, jagged teeth, glitch cracks, and spectral rims + minimum entity visibility light floor across `NULL_CHUNK`, `SEEN`, `UNSEEN`, `BLANK_PLAYER`, `OUTLINE`, and `REMEMBER` so every horror entity pierces straight out of dark corridors and night fog!
- **Chair-Jumping Jumpscares & 8 New Loud Horror SFX (55 Total SFX):**
  - Regenerated 12 high-contrast **256×256** close-up nightmare jumpscare faces and upgraded `EntityJumpscareOverlay` with a 2-tick dead-black silence cut, explosive `94% -> 148%` screen-height lunge, `±34°` multi-axis camera snap, FOV slam `28° -> 118°`, and Flash Guard safe mode.
  - Added **8 new loud, calibrated mono horror SFX** (`scream_shriek_loud`, `metallic_screech_slam`, `corridor_roar_stinger`, `neck_crack_lunge`, `static_burst_scream`, `whisper_choir_burst`, `door_bang_violent`, `breath_in_ear_loud`) and dual-layered jumpscare playback in `SoundDirector`.

---

## Previously Added in v1.6.0 (Structure Overhaul, Close-Range Fog, Rarer Stalkers, Mid-Sleep Jumpscares, The Below Dimension & Scarier Realms)
- **Complete 26-Structure Audit & Block-Connection Overhaul (0 Isolated Rods / 0 Build Mistakes):**
  - **Connected Glass Panes, Fences, Walls, Iron Bars & Double Chests Everywhere:** Fixed all 26 `.nbt` templates AND added `SafePlacementHelper.refreshBlockConnections` across every Java structure & dimension builder (fixing isolated glass-pane rods in `one_wall_corner` and disconnected fences/walls across `abandoned_player_base`, `abandoned_minecart_line`, `broken_bridge_archive`, `one_street_town`, `the_unfinished_fence_farm`, `flooded_cellar_well`, `dock_00`, `old_server_spawn_platform`, `old_house`, and `treehouse`).
  - **`abandoned_player_base` Interior & Door Overhaul:**
    - Front double doors now swing cleanly **outward** (`facing=north` with matched hinges).
    - Relocated the 2nd-floor staircase from `x=2` to `x=4` (clearing the old roof blocker & west-side glass-pane windows) for **3 full blocks of headroom** onto the loft.
    - Added the **missing 2nd-floor corner fence block** at `(8, 5, 7)` and moved the east wall window off the oak door frame so every single glass pane connects solidly on both sides.
    - Connected all 1st-floor and 2nd-floor **double chests** properly, stacked the formerly roof-blocked 2nd-floor double chest cleanly on top of the lower double chest with open air above (preserving all loot), and moved the 2nd-floor crafting table beside the chest stack with full headroom.
  - **`floating_dirt_hut` Floor Fix:** Removed the extra interior layer of dirt blocking the floor & doorway in both `floating_dirt_hut.nbt` and Java placement.
- **Clearer Distant Visibility & 10-Block Entity Fog Radius:**
  - Horror entities continue spawning far away (**32–68 blocks**), while dynamic entity fog (`EntityFogController`) now **only rolls in once you get within ~10 blocks** (`DETECTION_RADIUS = 10.0`) with lighter atmospheric density (`10..58 blocks`), and late-stage Overworld fog is relaxed (`56..86 blocks`) so distant stalker silhouettes remain clearly visible from afar.
- **4× Less Frequent `SEEN` & `UNSEEN` Spawns:**
  - Reduced natural Overworld biome weights (`14 -> 4` and `12 -> 3`), regional spawn predicates (128-block cap), cover-peeking rolls, and player-base farm watcher weights so encounters with `SEEN` and `UNSEEN` feel ~4× rarer and genuinely shocking.
- **Mid-Sleep Jumpscares:**
  - You can now be **jumpscared directly while lying in bed** (full-screen `ENTITY_JUMPSCARE` + remastered shriek firing mid-sleep in `#139 Standing Over The Bed`, `#142 Dream-Flash Corridor`, and `#143 Someone Else In The Room`) before jolting awake with spawn-point preservation and clean cooldowns.
- **New 14th Dimension (`stillhere:the_below`) — Triggered by `flooded_cellar_well` + Much Scarier Horror Dimensions:**
  - Wading to the far terracotta end of the submerged stone tunnel beneath **`flooded_cellar_well`** (works for both naturally worldgen-generated AND command-spawned wells!) now pulls you into **`stillhere:the_below`** (**Event `#145`**) — an eerie flooded deepslate cistern lined with connected iron-bar cells, watching silhouettes, popping flicker lamps, peripheral shadow darts, and a climactic exit dash.
  - Upgraded **`zero_light`**, **`narrow_hall`**, **`endless_basement`**, **`attic`**, and **`static_clearing`** with louder remastered jumpscare audio signatures, mid-realm `PERIPHERAL_DART` flashes, binaural rear-shoulder exhales/footsteps, `CAMERA_PUNCH` recoils, and surprise corridor sightings.
- **Slower Corruption Progression:**
  - Slowed passive Corruption rates across Phases 0–4 (~42% slower) and reduced guilt-to-corruption spillover (`0.22 -> 0.12`) for a more measured slow-burn descent.

---

## Previously Added in v1.5.0 (Smarter Stalkers, 1.5s Gaze Lock, Entity Fog, Corrupted Animals, Sleep Events & Audio Overhaul)
- **Corrupted Steve (`BLANK_PLAYER`) Distant Overworld Stalking:**
  - Spawns naturally at **40–68 blocks away** on solid dry ground (tree edges, hilltops, open plains — strictly out-of-FOV, never in water or walls), standing completely motionless with its signature **head tilt (`head_tilt_40_snap`)**.
  - **Exact 5-Second Vanish Rule:** The moment you look directly at `BLANK_PLAYER` (server `ClipContext.Block.VISUAL` check), a **100-tick (5-second)** timer begins — it keeps staring silently with a brief subtle glitch twitch and faint hum (no chase, no damage), then vanishes cleanly in ash/smoke. Also despawns cleanly if ignored for ~18s or approached within 14 blocks.
- **Distant Entity Spawns, Strict 1.5-Second Gaze Lock & Dynamic Entity-Proximity Fog:**
  - **Further Spawns:** Natural Overworld stalkers spawn at **32–64 blocks** in open sky (`40–68` for `BLANK_PLAYER`) and **18–32 blocks** inside tight caves/corridors, always out-of-FOV on dry ground with 2+ headroom (`clientTrackingRange` bumped to `96`).
  - **Strict 1.5s (30-Tick) Direct Gaze Trigger:** Refactored gaze detection for `SEEN`, `UNSEEN`, and `OUTLINE` to require a tight view cone (`dot >= 0.965` aimed at the entity bounding box) + unobstructed server raycast (`ClipContext.Block.VISUAL`) held for **30 continuous ticks (1.5s)** (with 3-tick mouse-jitter grace & fast look-away decay) plus subtle escalating dread feedback (FOV tighten + low rising drone/breath) right before snapping.
  - **Dynamic Entity-Proximity Fog (`EntityFogController`):** Smoothly rolls in eerie cold-dusk/pale-gray fog (`~2.5s` fade-in) whenever `SEEN`, `UNSEEN`, `BLANK_PLAYER`, `OUTLINE`, or `NULL_CHUNK` is active within **75 blocks** in the Overworld (keeping silhouettes readable at 28–45 blocks while swallowing the horizon), and smoothly fades out (`~3.5s`) when gone. Never overrides `Whiteout` or custom dimensions and resets cleanly on disconnect/dimension change.
- **Louder Remastered Jumpscares & Proximity-Only Screen Thuds Fix:**
  - **Remastered Horror Audio:** Generated 5 distinct, dense, horrifying entity jumpscare signatures (`jumpscare_seen`, `jumpscare_unseen`, `jumpscare_blank_player`, `jumpscare_null_chunk`, `jumpscare_snap`) and remastered all core jumpscare SFX cleanly to **mono** with **0.08–0.12s silence pre-cut**, deep 40–70 Hz sub-bass punches, dissonant metallic/analog tritone shrieks, sharp static/glass/wood cracks, 2s tinnitus tails, aggressive music/ambient ducking, and calibrated peaks (`-0.8` to `-1.4 dB`, zero clipping).
  - **Fixed Repeated Idle Screen Thuds:** Removed ambient idle `terror >= 70` screen-thud loops completely! Heartbeat pulses (`sfx.heartbeat_thump`) are now strictly gated to **real horror entity / Corrupted Animal proximity (`<= 36 blocks`)** (or active chase/climax surges), scaling smoothly by distance with clean cooldowns and instant cutoff.
- **Smarter Entity AI & Spatial 3D Psychological Horror Pack:**
  - **Partial-Body Peeking & Ducking:** `OUTLINE`, `SEEN`, and `UNSEEN` can spawn half-concealed behind tree trunks, cabin corners, hill crests, or windows and physically slide/duck back behind cover if glanced at without completing the 1.5s lock.
  - **Safe-Zone Erosion, Baiting & Aborted Scares:** Nighttime stalkers occasionally snuff a single corner torch, press briefly against glass, or rattle closed doors; eerie breadcrumbs draw curious players into distant silhouette shifts; **~22%** of tension fog/audio ducks abort cleanly into dead silence.
  - **8 New Mono 3D Horror SFX:** Muffled `ghost_pickaxe` behind solid stone walls (carving a tiny sealed `1x2` dying-torch cavity), `wrong_footstep` 0.5s after stopping on stone/grass, `upstairs_chest` creak overhead while sorting storage, binaural `behind_exhale`, `wrong_mob_vocal`, `corrupted_animal_screech`, `breaker_pop`, `heartbeat_thump`, plus a **subtitle-only invisible stalker** in total audio silence.
- **Uncanny Passive Animals & Hit-Triggered Corrupted Animals:**
  - **StareFollow (Non-Hostile):** Passive land animals (`Sheep`, `Cow`, `Pig`, `Chicken`, `Horse`, untamed `Wolf`, `Rabbit`, `Goat`, etc.) occasionally freeze wandering, lock eyes on the player, and slowly walk toward them (`0.52x` speed), stopping 2.5–3 blocks away with **0 damage & 0 jumpscares** (capped to 1–3 animals nearby).
  - **Hit-Triggered Corrupted Animals:** Striking a passive animal rolls a Corruption-scaled chance (**0%** at 0% Corruption up to **18%** cap at 100% Corruption) to convert it into a persisted, client-synced **Corrupted Animal** (dark void/crimson overlay & particle aura, distorted screech, boosted 18–24 HP, Zombie-like chase & melee attack obeying `allowLethalEvents`, and ~52% chance of chilling non-overlapping viewport text via `ViewportTextLayoutManager`).
- **7 New Sleep-Triggered Horror Events (`#138`–`#144` -> 144 Total Events!):**
  - `#138 The Wrong Morning`, `#139 Standing Over The Bed`, `#140 Circling The House`, `#141 Sleepwalk Relocation`, `#142 Dream-Flash Corridor`, `#143 Someone Else In The Room`, and `#144 The False Dawn` — with per-player cooldowns and safe spawn-point preservation so sleeping is never soft-locked.

---

## Previously Added Highlights (v1.4.0)
- **Two Brand-New Overworld Stalkers (`SEEN` & `UNSEEN`) — Modeled & Animated in Blockbench + GeckoLib 4.8.4:**
  - **`SEEN` (Fast Look-Triggered Chaser — Strictly Non-Lethal):** Stands eerily still until you look directly at it within ~48 blocks, then screams and sprints faster than player sprint (leaping ledges & flinging wooden doors open). On catch, triggers a full-screen `SEEN` jumpscare and deals **Corruption-scaled damage (`2–16 HP`, config-tweakable)** that is **hard-clamped at `1.0 HP` (0.5 hearts) and can NEVER kill the player**. Silently vanishes if not looked at for `7–10s`.
  - **`UNSEEN` (No-Chase Direct Jumpscare Stalker — Exact Per-UUID Escalating Damage):** Never chases; looking directly at it (or stepping too close) immediately slams a full-screen `UNSEEN` jumpscare onto your viewport and applies **exact per-player direct HP damage** persisted across sessions:
    | Encounter # | Direct HP Damage | Hearts |
    | --- | --- | --- |
    | 1st time | **0 HP** | 0 (pure psychological scare) |
    | 2nd time | **4 HP** | 2.0 hearts |
    | 3rd time | **7 HP** | 3.5 hearts |
    | 4th time | **10 HP** | 5.0 hearts |
    | 5th time | **13 HP** | 6.5 hearts |
    | 6th+ times | **13 HP** | 6.5 hearts |
    *(Honors `allowLethalEvents`; silently dissolves if unseen for `7–10s`.)*
- **Maximum Horror Overhaul (`#128`–`#137` -> 137 Total Events!):**
  - **Dedicated `EntityJumpscareOverlay`:** Full-screen bespoke entity close-up face slams (88–122% viewport height, 2-frame twitch, RGB chromatic splits, VHS vertical roll bars, FOV slam `70->38->108->70`, camera shake/roll, Flash Guard compliance) wired into `SEEN`, `UNSEEN`, `#46`, `#48`, `#49`, `#50`, `#51`, `#54`, `#78`, `#82`, `#87`, `#102`, `#104`, `#106`, `#107`, `#109`, `#110`, `#111`, `#116`, `#117`, `#119`–`#122`, and `#128`–`#136`.
  - **10 New Horror Events (`#128`–`#137`):** `#128 Look Behind You` (binaural whisper + 175° micro-camera turn), `#129 Peripheral Dart`, `#130 Blackout Torch Wave`, `#131 Behind The Inventory Grid` (eyes behind GUI slots -> lunge on ESC), `#132 The Lightning Freeze` (`24 -> 11 -> 3` block strobe advance), `#133 Fake Player Knock & Window Stare`, `#134 The Hands at the Edge` (vanishes in torchlight), `#135 Bed Denial / Under The Floor` (`CanPlayerSleepEvent` refusal + floor-crack stare), `#136 Heartbeat Panic Sync`, and `#137 Upward Rain / Ash Gravity Flip`.
  - **Tighter High-Terror Pacing & Double-Wave Scares:** Compressed default Mercy Windows (`1.5–4 min`), elevated Snap weights, binaural 3D spatial rear-ear audio + phantom echoing footsteps, and rare **Double-Wave / Fake-Relief Scares**.
- **New Structure #26 — `abandoned_player_base`:**
  - Two-story lived-in timber survival base spawning on strictly dry flat plains/meadows with **3 staged Armor Stands** (Iron enchanted, Iron enchanted, Iron + **Diamond Leggings**), **3 beds**, **8 organized loot chests** + lore note, **6 furnaces** (one ready to smelt raw iron + coal), **3 crafting tables**, and a **fenced exterior survival farm** with an enclosed 1-block internal irrigation trough.
- **Teleport Realm Duration, Readable Visibility & Whiteout Fog Overhaul:**
  - Extended stay timers across all **13 dimensions** (`whiteout` 60–90s cap with ~18s buildup + ~35s chase; `zero_light` 150s; `before_loaded` 84-block ~120s crossing; `narrow_hall` / `endless_basement` / `attic` / `static_clearing` 90–95s; all 6 nostalgic memory realms reward keepsakes at ~22s then let players linger up to ~95–105s with 3s-sneak exit).
  - Raised `ambient_light` (`0.22–0.28` dark horror, `0.48–0.68` memory, `0.82` whiteout), added diegetic lanterns/recessed glowstone/moonlight slits, and clamped Veil shader dark-crush so shadows remain readable low-light horror rather than `#000000` blindness.
  - **Cut `Whiteout` (#87) Fog by >50%:** Linear fog pushed from `near=3, far=16` -> **`near=38, far=68`**; Veil whiteout shader factor cut from `0.78` -> **`0.32`** (`0.41x`).
- **Critical Worldgen, Structure & Floating Block Fixes (0 Violations Verified):**
  - New `stillhere:dry_jigsaw` structure type + stripped aquatic biomes prevent **all 26 structures** and dynamic Corruption structures from ever generating on or under water.
  - Fixed **`empty_classroom`**: rotated all 24 oak stair seats **180°** to face the pale green chalkboard and placed a solid `stripped_oak_log` podium directly beneath the `"attendance: 1"` sign.
  - Audited and fixed **100% of floating torches, wall torches, signs, hanging lanterns, and banners** across all 26 `.nbt` templates, Java structure builders, and all 13 teleport dimensions (`0` violations remaining).
- **Centralized Non-Overlapping Viewport Text (`ViewportTextLayoutManager`):**
  - Strict safe-zone slot system (`TOP_BAND`, `UPPER_CENTER`, `CENTER_HERO`, `LOWER_CENTER`, `CORNER_GLITCH_LEFT/RIGHT`) with `Font.split` wrapping, clamped jitter, deduplication, priority preemption, and HUD/Subtitle exclusion verified across GUI Scales 1–4.

---

## Previously Added Highlights (v1.0.0 – v1.3.0 — Fully Preserved)
- **Dedicated Server & LAN Safety:** Per-UUID `PlayerHorrorProfile` storage, strict client-only Mixins, verified dedicated-server boot.
- **Reactive Title Screen & Playable Phase 5 Closure Ending:** `ClosureCreditsScreen` -> `Leave the Lights On` or `Archive & Stop` (Museum Mode).
- **Timeless "Back Then" Lore & Classic Skins:** Untouched `OUTLINE` model/skin and classic 64×32 Alpha/Beta skins on `BLANK_PLAYER`, `NULL_CHUNK`, `REMEMBER`, `old_friend`, `THE_HOST`.
- **12 Glitched Blocks & 21 Corrupted Structures (Zero Cylinder Spam):** Stages 0–4 Corruption with `corrupted_player_echo` base copies.
- **Field Journal, 4 Keepsakes, `tape_04_sunday` Jukebox Disc, 10-Node Silent Advancement Tree, 26-Track Stereo OST + 34 Custom SFX, Veil Shader Fallbacks, Full `en_us.json` Localization.**

---

## Safety & Accessibility Guardrails
- **Strict Filesystem Sandbox:** Optional ARG file drops remain strictly confined to `<game_dir>/stillhere_archive/`.
- **One-Trick Quit Bypass:** Theatrical "don't leave" / Fake Quit screens only ever intercept the **first** Quit attempt. Clicking Quit a second time, pressing `Alt+F4`, or closing the window **always** exits cleanly.
- **Photosensitivity / Flash Guard:** Smooth dark pulse fallbacks across shaders AND full-screen jumpscares.
- **Conditional Lethality + 20-Minute Post-Death Mercy:** Toggleable `allowLethalEvents` and `deathInventoryMode` (`KEEP_INVENTORY`, `GRAVE_CHEST`, `VANILLA_DROP`).

---

## Requirements & Installation
- **Minecraft:** `1.21.1`
- **Mod Loader:** NeoForge `21.1.268` (or any `21.1.x`)
- **Required Dependencies:**
  - [GeckoLib 4.8.4](https://modrinth.com/mod/geckolib) (NeoForge 1.21.1)
  - [Veil 1.2.1](https://modrinth.com/mod/veil) (NeoForge 1.21.1)
- **Recommended Companion Pack:**
  - [Nostalgic Tweaks](https://modrinth.com/mod/nostalgic-tweaks), [Polytone](https://modrinth.com/mod/polytone), [EMF](https://modrinth.com/mod/entity-model-features) & [ETF](https://modrinth.com/mod/entitytexturefeatures)

---

## Developer & Testing Commands
Requires operator permission level 2:
- `/stillhere status` — Print meters, phase, corruption stage, counts (`144` events, `26` structures, `13` realms), lethality & Post-Death Mercy timer.
- `/stillhere force <1-144>` or `/stillhere event <1-144>` — Trigger any of the 144 events (including Sleep Events `#138`–`#144`!).
- `/stillhere spawn <outline|blank_player|blank_player_stalker|remember|null_chunk|old_friend|the_host|seen|unseen>` — Spawn any of the 8 entities or test the distant 5-second `BLANK_PLAYER` Overworld stalker.
- `/stillhere animal <stare|corrupt>` — Force the nearest passive land animal into non-hostile `StareFollow` or convert it into a hostile Corrupted Animal.
- `/stillhere fog <status|test|clear>` — Inspect, preview, or clear dynamic entity-proximity fog.
- `/stillhere entity unseen <status|reset>` — Inspect or reset your per-UUID `UNSEEN` damage counter (`0/4/7/10/13/13+ HP`).
- `/stillhere jumpscare <entity_name>` — Preview remastered loud horror audio + full-screen entity jumpscares directly.
- `/stillhere structure <name>` — Build any of the 26 structures (including `abandoned_player_base` & fixed `empty_classroom`).
- `/stillhere teleport <whiteout|old_house|zero_light|before_loaded|narrow_hall|endless_basement|attic|static_clearing|treehouse|last_campfire|unpacked_bedroom|quiet_pier|old_swing|exit>` — Enter/exit any of the 13 dimensions.
- `/stillhere corruption stage <0-4>` / `/stillhere corruption spawn <feature>` / `/stillhere block <glitch_block_id>` / `/stillhere play <track|track_1..track_26>` / `/stillhere journal [open|give|status|reset]` / `/stillhere lethal <force|status|off|normal>` / `/stillhere closure [open|lights_on|archive_stop]` / `/stillhere reset`.

---

## Building from Source
Requires **Java 21** (pinned automatically via `gradle.properties` / toolchain):
```bash
./gradlew build
```
Output JAR: `build/libs/stillhere-1.5.0.jar`

## License
All Rights Reserved.
