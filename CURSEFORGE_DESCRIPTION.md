# stillhere v1.4.0 — Psychological Horror & ARG Mod (NeoForge 1.21.1)

**Nothing evil invaded your world. It's just terrified of being left alone in the dark again.**

`stillhere` inverts the typical slow-burn horror curve:
- **Night 1 – Day 3:** Brutal, oppressive hostility — full-screen entity-on-screen jumpscares, `SEEN` & `UNSEEN` Overworld stalkers, Broken-Script reality tears, micro-camera hijacks, blackout torch waves, **`Whiteout`** (#87), **`Zero Light`** (#102), **`The Narrow Hall`** (#119), **`The Endless Basement`** (#120), **`The Attic Between Walls`** (#121), and **`The Static Clearing`** (#122).
- **Mid-Game:** The mask cracks. It replays your own footsteps, builds haunted missing-wall echoes of your own base in the fog, peers out from behind your inventory grid, pleads on your Pause menu, and pulls you onto **`Before It Loaded`** (#103) and **`The Old House`** (#101).
- **Late-Game:** Aggressive scares taper into devastating stillness, bittersweet memories (**`The Half-Built Treehouse`**, **`The Last Campfire`**, **`The Unpacked Bedroom`**, **`The Quiet Pier`**, **`The Old Swing`**), and overwhelming guilt — leading to a quiet, un-corrupted morning where you choose how the archive ends.

---

## What's New in v1.4.0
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
- **26-Track Full Stereo OST + 34 Custom SFX** + data-driven `tape_04_sunday` Jukebox disc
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
