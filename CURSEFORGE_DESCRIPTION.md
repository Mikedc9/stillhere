# stillhere v1.3.0 — Psychological Horror & ARG Mod (NeoForge 1.21.1)

**Nothing evil invaded your world. It's just terrified of being left alone in the dark again.**

`stillhere` inverts the typical slow-burn horror curve:
- **Night 1 – Day 3:** Brutal, oppressive hostility — acute jumpscares (Snaps), Broken-Script reality tears, violent door slams, ceiling ambushes, **`Whiteout`** (#87), **`Zero Light`** (#102), **`The Narrow Hall`** (#119), **`The Endless Basement`** (#120), **`The Attic Between Walls`** (#121), and **`The Static Clearing`** (#122).
- **Mid-Game:** The mask cracks. It replays your own footsteps, builds haunted missing-wall echoes of your own base in the fog, pleads on your Pause menu, and pulls you onto **`Before It Loaded`** (#103) and **`The Old House`** (#101).
- **Late-Game:** Aggressive scares taper into devastating stillness, bittersweet memories (**`The Half-Built Treehouse`**, **`The Last Campfire`**, **`The Unpacked Bedroom`**, **`The Quiet Pier`**, **`The Old Swing`**), and overwhelming guilt — leading to a quiet, un-corrupted morning where you choose how the archive ends.

---

## Highlights (Updated for v1.3.0)
- **Dedicated Server & LAN Ready:** Per-UUID player profiles (`Anchor Base`, `MemoryBuffer`, `Post-Death Mercy`, teleport return anchors) and strict client/server separation.
- **Reactive Title Screen & Playable Phase 5 Closure Ending:** Original nostalgic dusk/morning Title Screen that quietly reflects your world state, plus a heartfelt minimalist credits reflection and interactive choice between **`Leave the Lights On`** and **`Archive & Stop`** (peaceful read-only Museum Mode).
- **Data-Driven Music Disc, 4 Keepsakes & 10-Node Silent Advancement Tree:** Play `tape_04_sunday` in any vanilla Jukebox, collect `Still Waiting`, `Unfinished Plank`, `Left Behind`, and `For You`, and uncover every silent milestone.
- **Iris/Oculus & Shader Fallback + Performance Hardening:** Automatic vanilla screen-space fallback if Veil shaders conflict with external shaderpacks, `F3+T` clean reset, and budgeted Corruption ticks.
- **127 Upgraded Horror & Memory Events (`#1`–`#127`):** Every single event audited & upgraded with safe solid-ground/headroom spawning, smart contextual awareness, multi-sensory audio/visuals, and zero chat-only stubs.
- **Diegetic Field Journal & Player Agency:** Track ruins, memory realms, and clues inside your weathered Field Journal; empathetic actions (flowers/lanterns at ruins, crouching/nodding back at `OUTLINE`, sharing food with wolves) lower Guilt and hush Corruption, while hostility escalates the hunt.
- **Complete Corruption System Overhaul (No Cylinder Spam!):** 12 custom glitched blocks (`glitch_missing_block`, `static_stone`, `bleeding_cobble`, `unloaded_grass`, `phantom_plank`, `null_glass`, `inverted_log`, `flicker_lamp`, `corrupt_barrier_seam`, `memory_ash`, `wrong_door`, `void_liquid`) + 21 real Stage 0–4 corrupted structures (dollhouse sliced houses, floating hallways, sky staircases, `void_liquid` pools, and `corrupted_player_echo` copies of your own base!).
- **25 Naturally Spawning Lore Structures:** All 17 existing structures + 8 new worldgen landmarks (`broken_bridge_archive`, `the_forgotten_dockhouse`, `memory_mailbox_row`, `old_server_spawn_platform`, `the_unfinished_fence_farm`, `hollow_lighthouse`, `childhood_bunker`, `corrupted_player_echo`).
- **13 Isolated Teleport Dimensions:** 4 existing realms + **4 new terrifying jumpscare realms** (`narrow_hall`, `endless_basement`, `attic`, `static_clearing`) + **5 new nostalgic memory realms** (`treehouse`, `last_campfire`, `unpacked_bedroom`, `quiet_pier`, `old_swing`), all with crash/relog persistence so you can never be stranded.
- **Full 26-Track Stereo Soundtrack + 34 Custom SFX:** Including 6 new original full-length stereo tracks (`narrow_buzz`, `black_water`, `rafters_creak`, `static_ring`, `summer_ladder`, `last_embers`) and `tape_04_sunday`'s real reversed whisper & spectrogram ARG clue.
- **Conditional Lethality + 20-Minute Post-Death Mercy:** Fair 15–30%+ lethal rolls on eligible catches, 7 custom unsettling death messages, 20-minute Mercy cooldown, and default Keep-Inventory / Grave Chest protection.

---

## Safety & Accessibility Guarantee
- **Sandboxed ARG Files Only:** Optional text/snapshot files are written exclusively inside `<game_dir>/stillhere_archive/`.
- **One-Trick Quit Bypass:** Theatrical "don't leave" screens only ever trigger on your **first** click of Quit. Clicking Quit a second time (or pressing `Alt+F4`) always saves and exits immediately.
- **Archive Settings (In-Game Config):** **Pace Presets**, **Allow Lethal Events**, **Keep Inventory on Mod Death**, **Streamer / Privacy Mode**, **Photosensitivity / Flash Guard**, and **Archive File Output**.

---

## Required Dependencies
- **Minecraft 1.21.1** + **NeoForge 21.1.x**
- **GeckoLib 4.8.4**
- **Veil 1.2.1**
