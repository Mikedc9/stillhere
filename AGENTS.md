# Still Here — Agent Guidelines

## Locked Versions & Toolchain
- **Mod ID:** `stillhere` (base package `com.stillhere`)
- **Minecraft:** `1.21.1`
- **NeoForge:** `21.1.268` (ModDevGradle `2.0.151`, Parchment `1.21.1` / `2024.11.17`)
- **Java:** Eclipse Temurin **JDK 21** — pinned per-project via `org.gradle.java.home` in `gradle.properties` and `java.toolchain.languageVersion = 21` in `build.gradle`. Do **not** modify the system `JAVA_HOME` or `PATH` (kept on JDK 25 for other projects).
- **GeckoLib:** `4.8.4` (`software.bernie.geckolib:geckolib-neoforge-1.21.1:4.8.4`)
- **Veil:** `1.2.1` (`foundry.veil:veil-neoforge-1.21.1:1.2.1`)

Do not upgrade or change these versions unless explicitly requested.

## Documentation & API Lookup Rule
- Always query `mcmodding-mcp` (NeoForge 1.21.1 docs and Parchment mappings) **before** writing or modifying NeoForge APIs, event handlers, registries, rendering hooks, or Mixins. Do not guess 1.21.1 method signatures or class names from memory.

## Safe Sandbox Rules
- **Filesystem sandbox (`stillhere_archive/` only):** Any mod-driven file creation, archival, or persistence outside standard Minecraft world/config APIs must be strictly confined to `stillhere_archive/` (canonicalize and verify paths stay inside `stillhere_archive/`; never read, write, move, or delete arbitrary user files).
- **Double-click Quit bypass:** Any custom pause menu, disconnect screen, or quit-interception mechanic **must** include an unconditional double-click Quit bypass so clicking Quit a second time immediately exits/disconnects cleanly without trapping the player.

## Blockbench Modeling Conventions
- **Facing direction:** Models face **`-Z` (North)** by default in Blockbench / Minecraft.
- **Mirrored front screenshots:** Front-view screenshots in Blockbench are horizontally mirrored relative to the model's own left/right (viewer's left corresponds to the model's right / `+X` when looking from `-Z` toward `+Z`). Always double-check left/right asymmetry against coordinates, not just front renders.
