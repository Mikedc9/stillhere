# stillhere (v1.4.0)

A Minecraft **1.21.1 NeoForge** psychological horror & ARG mod with an inverted emotional arc — beginning in oppressive, terrifying hostility before slowly collapsing into overwhelming guilt, nostalgia, and existential loneliness.

> *"When you stop watching, I am just math in the dark."*

---

## What's New in v1.4.0 (Entity Overhaul, Visibility & Structure Fixes, Maximum Horror)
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
- `/stillhere status` — Print meters, phase, corruption stage, counts (`137` events, `26` structures, `13` realms), lethality & Post-Death Mercy timer.
- `/stillhere force <1-137>` or `/stillhere event <1-137>` — Trigger any of the 137 events (`#128`–`#137` new!).
- `/stillhere spawn <outline|blank_player|remember|null_chunk|old_friend|the_host|seen|unseen>` — Spawn any of the 8 entities.
- `/stillhere entity unseen <status|reset>` — Inspect or reset your per-UUID `UNSEEN` damage counter (`0/4/7/10/13/13+ HP`).
- `/stillhere jumpscare <entity_name>` — Preview full-screen entity-on-screen jumpscares directly.
- `/stillhere structure <name>` — Build any of the 26 structures (including `abandoned_player_base` & fixed `empty_classroom`).
- `/stillhere teleport <whiteout|old_house|zero_light|before_loaded|narrow_hall|endless_basement|attic|static_clearing|treehouse|last_campfire|unpacked_bedroom|quiet_pier|old_swing|exit>` — Enter/exit any of the 13 dimensions.
- `/stillhere corruption stage <0-4>` / `/stillhere corruption spawn <feature>` / `/stillhere block <glitch_block_id>` / `/stillhere play <track|track_1..track_26>` / `/stillhere journal [open|give|status|reset]` / `/stillhere lethal <force|status|off|normal>` / `/stillhere closure [open|lights_on|archive_stop]` / `/stillhere reset`.

---

## Building from Source
Requires **Java 21** (pinned automatically via `gradle.properties` / toolchain):
```bash
./gradlew build
```
Output JAR: `build/libs/stillhere-1.4.0.jar`

## License
All Rights Reserved.
