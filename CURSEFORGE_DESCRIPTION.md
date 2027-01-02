# stillhere v1.7.0 — Psychological Horror & ARG Mod (NeoForge 1.21.1)

**Nothing evil invaded your world. It's just terrified of being left alone in the dark again.**

`stillhere` inverts the typical slow-burn horror curve — starting with relentless, terrifying hostility before collapsing into guilt, nostalgia, and existential stillness.

---

## What's New in v1.7.0
- **New Custom `abandoned_player_base` Structure:** Replaced the player base with the handcrafted `player-base.nbt` build (`23×12×15`).
- **`Zero Light` Repeating, Turning Labyrinth:** Rebuilt `stillhere:zero_light` into a disorienting multi-junction maze built directly from the custom `zero-light.nbt` corridor — repeating and turning with loops, cross-corridors, deceptive dead-end branches, fake doors, popping redstone torches, and a hidden wooden exit door.
- **Shorter, Darker, Much Scarier Dimensions:** Cut down slow waiting times across all **14 dimensions** (`~38–65s` horror realms, `~14s` memory rewards + 2s sneak exit) and lowered scary-dimension lighting (`ambient_light 0.06–0.08`) so you can barely see the hallways — just enough to move and spot the monster ahead.
- **Fixed `NULL_CHUNK` Pathing & Terrifying Moving Animation:** `NULL_CHUNK` no longer moves through solid walls — it now navigates around maze corners via real `PathfinderMob` pathfinding with an overhauled broken-neck snapping, jagged-claw striding animation!
- **Emissive Glowing Horror Entities (`AutoGlowingGeoLayer`):** Added piercing full-bright glowing eyes, teeth, and glitch-crack `_glowmask` textures + dark-visibility light floors across `NULL_CHUNK`, `SEEN`, `UNSEEN`, `BLANK_PLAYER`, `OUTLINE`, and `REMEMBER` so monsters stand out unmistakably in pitch-dark corridors and fog.
- **Chair-Jumping Jumpscares & 8 New Loud Horror SFX (55 Total SFX):** High-contrast **256×256** close-up jumpscare faces, 2-tick dead-black silence cuts, explosive `94% -> 148%` screen lunges, violent multi-axis camera snaps, dual-layered loud audio signatures, and 8 new loud mono horror SFX (`scream_shriek_loud`, `metallic_screech_slam`, `corridor_roar_stinger`, `neck_crack_lunge`, `static_burst_scream`, `whisper_choir_burst`, `door_bang_violent`, `breath_in_ear_loud`).

---

## Previously Added in v1.6.0
- **Complete 26-Structure Audit & Block-Connection Fixes:** Fixed isolated glass-pane rods, disconnected fences, cobblestone walls, iron bars, and unlinked double chests across all **26 `.nbt` structures** and Java builders (`SafePlacementHelper.refreshBlockConnections`).
- **`abandoned_player_base` & `floating_dirt_hut` Fixes:**
  - Front double doors on `abandoned_player_base` now swing **outward**; moved the 2nd-floor stairs clear of the sloping roof for full 3-block headroom; added the missing 2nd-floor corner fence; connected all double chests and stacked the formerly roof-blocked chest cleanly on top with open air above; moved the 2nd-floor crafting table out from under the roof; fixed the east window beside the door.
  - Removed the extra interior layer of dirt blocking the floor & doorway of `floating_dirt_hut`.
- **10-Block Entity Fog Radius & Clearer Distant Vision:** Entities spawn far away (32–68 blocks) and stay clearly visible — dynamic entity fog now only rolls in once you get within **~10 blocks** with lighter atmospheric density.
- **4× Rarer `SEEN` & `UNSEEN` Spawns:** Lowered biome weights, spawn predicates, and cover-peek weights so `SEEN` and `UNSEEN` appear ~4× less often.
- **Mid-Sleep Jumpscares:** You can now get **jumpscared while actively lying in bed** (full-screen entity slam + remastered audio right before jolting awake, while keeping spawn-point safety).
- **New 14th Dimension (`stillhere:the_below` — Event `#145`) + Scarier Existing Realms:** Exploring to the far flooded end of **`flooded_cellar_well`** (worldgen or command-spawned) pulls you into **`The Below`** — a dark iron-barred cistern catacomb. Upgraded `zero_light`, `narrow_hall`, `endless_basement`, `attic`, and `static_clearing` with remastered jumpscare audio, peripheral darts, binaural whispers, and surprise corridor sightings.
- **Slower Corruption Curve:** Reduced passive Corruption accumulation and guilt spillover by ~42% for smoother long-term pacing.

---

## Previously Added in v1.5.0
- **Corrupted Steve (`BLANK_PLAYER`) Distant Overworld Stalking:** Spawns naturally **40–68 blocks away** on solid dry ground, standing motionless with its tilted head (`head_tilt_40_snap`). Once you look directly at it, a **5-second (100-tick)** countdown runs before it silently dissolves into ash — zero chase, zero damage.
- **Further Spawns, Strict 1.5s Gaze Lock & Smooth Entity-Proximity Fog:**
  - Natural stalkers spawn further away (**32–64b** open Overworld, **18–32b** caves, strictly out-of-FOV on solid ground).
  - Look-triggered entities (`SEEN`, `UNSEEN`, `OUTLINE`) require a tight crosshair cone (`dot >= 0.965`) + unobstructed `ClipContext.Block.VISUAL` raycast held for **1.5 continuous seconds (30 ticks)** with subtle escalating dread feedback right before snapping — eliminating accidental triggers!
  - Thick cold-dusk **Dynamic Entity Fog** rolls in smoothly whenever a horror stalker is active within **75 blocks** in the Overworld and fades back out cleanly when gone (never overriding `Whiteout`).
- **Louder Remastered Jumpscares & Proximity-Only Heartbeat Thuds:**
  - Remastered all core jumpscares and added 5 distinct entity audio signatures (`SEEN`, `UNSEEN`, `BLANK_PLAYER`, `NULL_CHUNK`, `SNAP`) with silence pre-cuts, 40–70 Hz sub-bass punches, metallic dissonant shrieks, sharp cracks, 2s tinnitus tails, and zero digital clipping.
  - Eliminated constant idle screen thuds completely — heartbeat thumps now trigger **strictly** when an active horror entity or Corrupted Animal is within `<= 36 blocks`!
- **Smarter Predator AI & 8 New Spatial 3D Horror SFX:** Cover peeking & smooth ducking behind trees/corners/windows, nighttime corner-torch snuffing & door rattling, investigation bait traps, ~22% clean aborted scares into dead silence, muffled cave ghost pickaxe (`1x2` sealed dying-torch cavity), post-stop wrong-surface footsteps, upstairs chest creaks, binaural rear-camera exhales, and subtitle-only invisible stalkers.
- **Uncanny Passive Animals & Hit-Triggered Corrupted Animals:** Passive land animals occasionally freeze, lock eyes, and slowly walk toward you (0 damage). Hitting a passive animal rolls a Corruption-scaled chance (**0%–18%**) to transform it into a Zombie-fast hostile **Corrupted Animal** with dark void/crimson distortion, screech audio, and chilling non-overlapping viewport text.
- **7 New Sleep-Triggered Horror Events (`#138`–`#144` -> 144 Total Events!):** `The Wrong Morning`, `Standing Over The Bed`, `Circling The House`, `Sleepwalk Relocation`, `Dream-Flash Corridor`, `Someone Else In The Room`, and `The False Dawn` (with cooldowns and safe spawn-point preservation).

---

## Core Features Preserved (v1.0.0 – v1.4.0)
- **2 Brand-New Overworld Entities (GeckoLib 4.8.4):**
  - **`SEEN`:** Gaunt, staring stalker that stays motionless until you look straight at it, then sprints faster than player sprint, lunges straight across your screen, and deals **Corruption-scaled damage (`2–16 HP`) that NEVER kills the player** (strictly clamped at `0.5` hearts). Dissolves if unseen for `7–10s`.
  - **`UNSEEN`:** Rigid, sunken-eyed no-chase stalker. Looking directly at it instantly slams a full-screen `UNSEEN` jumpscare onto your screen with **exact per-UUID escalating damage**: **1st = `0 HP`**, **2nd = `4 HP`**, **3rd = `7 HP`**, **4th = `10 HP`**, **5th+ = `13 HP`** (honors `Allow Lethal Events`; vanishes if unseen for `7–10s`).
- **Maximum Horror Overhaul (137 Total Events: `#1`–`#137`):**
  - Dedicated **Entity-On-Screen Full-Screen Jumpscare Renderer** (bespoke close-up face frames, 2-frame twitch, RGB split, VHS roll bars, FOV slam, camera shake/roll, Flash Guard compliant) wired across all major snap scares, scary realms, `SEEN`, and `UNSEEN`.
  - **10 New Horror Events (`#128`–`#137`):** `Look Behind You` (binaural whisper + 175° camera turn), `Peripheral Dart`, `Blackout Torch Wave`, `Behind The Inventory Grid`, `The Lightning Freeze`, `Fake Player Knock & Window Stare`, `The Hands at the Edge`, `Bed Denial / Under The Floor`, `Heartbeat Panic Sync`, and `Upward Rain / Ash Gravity Flip`, plus rare **Double-Wave / Fake-Relief Scares** and tighter Mercy Windows.
- **New Structure #26 — `abandoned_player_base`:**
  - Two-story dry-land survival base featuring **3 staged Armor Stands** (Iron enchanted, Iron enchanted, Iron + **Diamond Leggings**), **3 beds**, **8 loot chests** with lore note, **6 furnaces** (one ready to smelt iron), **3 crafting tables**, and a fenced outside survival farm.
- **Teleport Realm Pacing, Readable Visibility & Whiteout Fog Fixes:**
  - Extended stay durations across all **13 dimensions** (scary realms build real tension; memory realms let you linger calmly up to ~95–105s).
  - Readable low-light horror lighting (`ambient_light`, diegetic lanterns/recessed glowstone, clamped Veil dark-crush) — no more pitch-black `#000000` blindness.
  - **`Whiteout` (#87) Fog cut by >50%** (`near=38, far=68`, Veil shader `0.32x`) so Beta grass, cobalt water, trees, and `BLANK_PLAYER` silhouettes are unmistakably readable in the distance.
- **Worldgen Dry-Land Enforcement, Classroom Fix & Zero Floating Blocks:**
  - Custom `stillhere:dry_jigsaw` checks stop all **26 structures** and Corruption features from spawning on or underwater.
  - Fixed **`empty_classroom`** seats facing the chalkboard (`180°` rotated) and grounded the `"attendance: 1"` sign on a solid podium.
  - Audited and fixed **100% of floating torches, wall torches, signs, hanging lanterns, and banners** across all 26 structures and 13 dimensions.
- **Zero-Overlap Viewport Text (`ViewportTextLayoutManager`):** Dedicated non-overlapping slots with wrapped line measurement and HUD/Subtitle exclusion across GUI Scales 1–4.

---

## Core Features Preserved
- **Dedicated Server & LAN Safe** (per-UUID profiles & client-only Mixins)
- **Reactive Title Screen & Playable Phase 5 Closure** (`Leave the Lights On` / `Archive & Stop`)
- **26-Track Full Stereo OST + 47 Custom SFX** + data-driven `tape_04_sunday` Jukebox disc
- **12 Glitched Blocks & 21 Corrupted Structures** (zero cylinder spam) + **Field Journal** + **4 Keepsakes** + **10-Node Silent Advancement Tree**
- **Veil Shader Auto-Fallback** for Iris/Oculus compatibility

---

## Safety & Accessibility Guarantee
- **Sandboxed ARG Files Only:** Optional text/snapshot files are written exclusively inside `<game_dir>/stillhere_archive/`.
- **One-Trick Quit Bypass:** Theatrical "don't leave" screens only ever trigger on your **first** click of Quit. Clicking Quit a second time (or pressing `Alt+F4`) always saves and exits immediately.
- **Archive Settings (In-Game Config):** **Pace Presets**, **Allow Lethal Events**, **Keep Inventory on Mod Death**, **`SEEN`/`UNSEEN` Tuning**, **Streamer / Privacy Mode**, **Photosensitivity / Flash Guard**, and **Archive File Output**.

---

## Required Dependencies
- **Minecraft 1.21.1** + **NeoForge 21.1.x**
- **GeckoLib 4.8.4**
- **Veil 1.2.1**
