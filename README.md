# stillhere

A Minecraft **1.21.1 NeoForge** psychological horror & ARG mod with an inverted emotional arc — beginning in oppressive, terrifying hostility before slowly collapsing into overwhelming guilt, nostalgia, and existential loneliness.

> *"When you stop watching, I am just math in the dark."*

---

## Core Design
- **Inverted Emotional Arc:**
  - **Days 1–3 (Phases 0–1):** Aggressive, terrifying early escalation — Snaps, Broken-Script reality tears, ceiling ambushes, door slams, peripheral stalking, and Event `#87` (`Whiteout` Beta white-fog glitch chase).
  - **Mid-Game (Phase 2):** The mask cracks into clinging, memory replays, dynamic Pause/Quit button pleas, and accelerating World Corruption.
  - **Late-Game (Phases 3–4):** Jumpscares taper into devastating quiet, existential dread, and overwhelming guilt (`#95`–`#100`, culminating in `#100 The Last Witness`).
  - **Ending (Phase 5 — Closure):** Un-corrupted golden morning with a choice between **Leave the Lights On** (calm haunted survival) or **Archive & Stop** (peaceful meadow ending).
- **6 Custom GeckoLib 4.8.4 Entities:** `OUTLINE`, `BLANK_PLAYER`, `REMEMBER`, `NULL_CHUNK`, `old_friend`, and `THE_HOST` (non-killable with swords).
- **Veil 1.2.1 Post-Processing Shaders:** Scanline screen tearing, RGB chromatic split, strobe/monochrome flash, milky Beta whiteout fog, progressive Stage 0–4 desaturation & vignette.
- **9 Liminal Structures:** Non-Euclidean frustum-gated loops with psychological escape rules (`house_loop`, `shallow_basin`, `hallway_09`, `descent_spiral`, `basement_cutout`, `quiet_grid`, `drain_room`, `half_crossing`, `dock_00`).
- **100 Data-Driven Horror Events (`#1`–`#100`)** across Pools `A`–`L`.
- **12-Track Original Synthesized Soundtrack + 16 Custom SFX:** Including `tape_04_sunday.ogg` featuring a real reversed spoken whisper (`0:42–1:12`) and an embedded spectrogram pixel-art unfinished house + `-3` cipher clue (`1:20–1:55`).
- **4-Layer ARG Puzzle:** Acrostic signs (`NO ONE IS COMING BACK`), 5-bit missing-torch binary coordinates, `tape_04_sunday` audio/spectrogram cipher, sandboxed `stillhere_archive/` notes, and Book & Quill closure to `the_host`.

---

## Safety & Accessibility Guardrails (Non-Negotiable)
- **Strict Filesystem Sandbox:** Optional ARG file drops are strictly confined to `<game_dir>/stillhere_archive/`. Nothing outside the game directory is ever touched.
- **One-Trick Quit Bypass:** Theatrical "don't leave" / Fake Quit screens only intercept the **first** Quit attempt per trigger. Clicking Quit a second time, pressing `Alt+F4`, or closing the window **always** saves and exits cleanly.
- **Archive Settings (In-Game Config):**
  - **Pace Preset:** `Standard Fast Burn` (~2.5–3.5 hrs, default), `90-Minute Rush`, `Slow Burn` (~12 hrs), `Museum/Peaceful` (disables acute Snaps).
  - **Streamer / Privacy Mode:** Disables real-time clock awareness and OS/window cues.
  - **Photosensitivity / Flash Guard:** Replaces harsh strobe/white flashes with smooth dark vignette blackouts.
  - **Archive File Output:** Toggles `stillhere_archive/` file drops.

---

## Requirements & Installation
- **Minecraft:** `1.21.1`
- **Mod Loader:** NeoForge `21.1.268` (or any `21.1.x`)
- **Required Dependencies:**
  - [GeckoLib 4.8.4](https://modrinth.com/mod/geckolib) (NeoForge 1.21.1)
  - [Veil 1.2.1](https://modrinth.com/mod/veil) (NeoForge 1.21.1)
- **Recommended Companion Pack (for authentic nostalgia atmosphere):**
  - [Nostalgic Tweaks](https://modrinth.com/mod/nostalgic-tweaks)
  - [Polytone](https://modrinth.com/mod/polytone)
  - [Entity Model Features (EMF)](https://modrinth.com/mod/entity-model-features) & [Entity Texture Features (ETF)](https://modrinth.com/mod/entitytexturefeatures)
  - Resource Packs: [Golden Days Base](https://modrinth.com/resourcepack/golden-days) + [Golden Days Alpha](https://modrinth.com/resourcepack/golden-days-alpha) + Vanilla Programmer Art

---

## Developer & Testing Commands
Requires operator permission level 2:
- `/stillhere status` — Print all 5 meters, phase, corruption stage, and cling band.
- `/stillhere meter <terror|ache|guilt|cling|corruption> <0-100>` — Set any meter.
- `/stillhere stage <0-4>` / `/stillhere phase <0-5>` — Jump directly to any corruption stage or story phase.
- `/stillhere event <1-100>` — Trigger any of the 100 events immediately (e.g., `/stillhere event 53`, `/stillhere event 87`, `/stillhere event 100`).
- `/stillhere spawn <outline|blank_player|remember|null_chunk|old_friend|the_host>` — Spawn any entity.
- `/stillhere structure <house_loop|shallow_basin|hallway_09|descent_spiral|basement_cutout|quiet_grid|drain_room|half_crossing|dock_00>` — Generate any of the 9 liminal structures.
- `/stillhere whiteout [enter|exit]` — Enter or cleanly exit Event `#87` Whiteout.
- `/stillhere archive [drop|clear]` — Drop or clear sandboxed `stillhere_archive/` ARG files.
- `/stillhere closure [open|lights_on|archive_stop]` — Test Phase 5 Closure endings.
- `/stillhere reset` — Reset all meters, phase, and memory buffer.

---

## Building from Source
Requires **Java 21** (pinned automatically via `gradle.properties` / toolchain):
```bash
./gradlew build
```
Output JAR: `build/libs/stillhere-1.0.0.jar`

## License
All Rights Reserved.
