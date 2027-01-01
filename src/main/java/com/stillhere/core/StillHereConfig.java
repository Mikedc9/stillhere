package com.stillhere.core;

import net.neoforged.neoforge.common.ModConfigSpec;
import org.apache.commons.lang3.tuple.Pair;

public final class StillHereConfig {
    public enum PacePreset {
        STANDARD_FAST_BURN(1.0, 20 * 60 * 180, true),   // ~3 hrs to climax
        NINETY_MINUTE_RUSH(2.0, 20 * 60 * 90, true),    // ~90 min rush
        SLOW_BURN(0.25, 20 * 60 * 720, true),           // ~12 hrs slow burn
        MUSEUM_PEACEFUL(0.5, 20 * 60 * 240, false);     // No acute Snap jumpscares

        public final double paceMultiplier;
        public final long targetClimaxTicks;
        public final boolean allowAcuteSnaps;

        PacePreset(double paceMultiplier, long targetClimaxTicks, boolean allowAcuteSnaps) {
            this.paceMultiplier = paceMultiplier;
            this.targetClimaxTicks = targetClimaxTicks;
            this.allowAcuteSnaps = allowAcuteSnaps;
        }
    }

    public static final Common COMMON;
    public static final ModConfigSpec SPEC;

    static {
        Pair<Common, ModConfigSpec> pair = new ModConfigSpec.Builder().configure(Common::new);
        COMMON = pair.getLeft();
        SPEC = pair.getRight();
    }

    public static final class Common {
        public final ModConfigSpec.EnumValue<PacePreset> pacePreset;
        public final ModConfigSpec.BooleanValue streamerPrivacyMode;
        public final ModConfigSpec.BooleanValue photosensitivityFlashGuard;
        public final ModConfigSpec.BooleanValue archiveFileOutput;
        public final ModConfigSpec.BooleanValue enableBetaWhiteout;
        public final ModConfigSpec.BooleanValue enableQuitInterception;
        public final ModConfigSpec.BooleanValue allowLethalEvents;
        public final ModConfigSpec.EnumValue<DeathInventoryMode> deathInventoryMode;
        public final ModConfigSpec.IntValue seenUnseenDespawnTicks;
        public final ModConfigSpec.DoubleValue seenBaseDamage;
        public final ModConfigSpec.DoubleValue seenMaxCorruptionBonusDamage;
        public final ModConfigSpec.IntValue unseenUnseenDespawnTicks;
        public final ModConfigSpec.IntValue gazeLockTicks;
        public final ModConfigSpec.BooleanValue enableDynamicEntityFog;
        public final ModConfigSpec.BooleanValue enableBlankPlayerStalking;
        public final ModConfigSpec.BooleanValue enableSafeZoneErosion;
        public final ModConfigSpec.BooleanValue enableCreepyPassiveAnimals;
        public final ModConfigSpec.BooleanValue enableCorruptedAnimals;
        public final ModConfigSpec.BooleanValue enableSleepHorrorEvents;

        public enum DeathInventoryMode {
            KEEP_INVENTORY,
            GRAVE_CHEST,
            VANILLA_DROP
        }

        private Common(ModConfigSpec.Builder builder) {
            builder.comment("Archive Settings — pacing, safety guardrails, and accessibility options for stillhere.")
                    .push("archive_settings");

            pacePreset = builder
                    .comment("Overall pacing preset:",
                            "STANDARD_FAST_BURN: ~2.5-3.5 hrs to climax (default)",
                            "NINETY_MINUTE_RUSH: ~90 minutes compressed arc",
                            "SLOW_BURN: ~12 hours extended playthrough",
                            "MUSEUM_PEACEFUL: Atmospheric exploration with acute Snap jumpscares disabled")
                    .defineEnum("pacePreset", PacePreset.STANDARD_FAST_BURN);

            streamerPrivacyMode = builder
                    .comment("Disables real-time wall-clock awareness (e.g. midnight check-ins) and OS/system name cues.")
                    .define("streamerPrivacyMode", false);

            photosensitivityFlashGuard = builder
                    .comment("Replaces harsh strobe, monochrome invert, and blinding whiteout flashes with smooth dark audio blackouts.")
                    .define("photosensitivityFlashGuard", false);

            archiveFileOutput = builder
                    .comment("Allows writing ARG text notes and desaturated snapshots strictly inside <game_dir>/stillhere_archive/.")
                    .define("archiveFileOutput", true);

            enableBetaWhiteout = builder
                    .comment("Enables Event #87 (Whiteout) non-lethal Beta white-fog dimension pulls.")
                    .define("enableBetaWhiteout", true);

            enableQuitInterception = builder
                    .comment("Enables theatrical first-click Quit/Pause retention events. Second click ALWAYS exits cleanly.")
                    .define("enableQuitInterception", true);

            allowLethalEvents = builder
                    .comment("Allow Lethal Events (v1.1.0): Eligible catches roll a conditional 15-30%+ lethal strike with 20-minute Post-Death Mercy.",
                            "When OFF, all horror damage is strictly capped at half a heart non-lethal.")
                    .define("allowLethalEvents", true);

            deathInventoryMode = builder
                    .comment("Keep Inventory on Mod Death (v1.1.0):",
                            "KEEP_INVENTORY: Keep all items when killed by a stillhere horror event (default)",
                            "GRAVE_CHEST: Store items safely in a chest at your bed/spawn",
                            "VANILLA_DROP: Standard hardcore vanilla item drops")
                    .defineEnum("deathInventoryMode", DeathInventoryMode.KEEP_INVENTORY);

            seenUnseenDespawnTicks = builder
                    .comment("Ticks SEEN silently vanishes after if not looked at (default 170 = 8.5s; 140-200 = 7-10s).")
                    .defineInRange("seenUnseenDespawnTicks", 170, 80, 600);

            seenBaseDamage = builder
                    .comment("Base non-lethal HP damage dealt by SEEN at 0% Corruption (default 2.0 HP = 1 heart; never kills).")
                    .defineInRange("seenBaseDamage", 2.0, 1.0, 10.0);

            seenMaxCorruptionBonusDamage = builder
                    .comment("Additional HP damage dealt by SEEN at 100% Corruption (default 14.0 -> 16 HP at 100%, strictly clamped >= 1 HP).")
                    .defineInRange("seenMaxCorruptionBonusDamage", 14.0, 4.0, 20.0);

            unseenUnseenDespawnTicks = builder
                    .comment("Ticks UNSEEN silently vanishes after if not looked at (default 170 = 8.5s; 140-200 = 7-10s).")
                    .defineInRange("unseenUnseenDespawnTicks", 170, 80, 600);

            gazeLockTicks = builder
                    .comment("Continuous direct gaze ticks required to trigger look-activated horror entities/events (default 30 = 1.5s).")
                    .defineInRange("gazeLockTicks", 30, 10, 100);

            enableDynamicEntityFog = builder
                    .comment("Smoothly rolls in cold dusk entity-proximity fog when horror stalkers are active within 75 blocks.")
                    .define("enableDynamicEntityFog", true);

            enableBlankPlayerStalking = builder
                    .comment("Allows Corrupted Steve (BLANK_PLAYER) to stalk silently from 40-68 blocks away in the Overworld and vanish 5s after being seen.")
                    .define("enableBlankPlayerStalking", true);

            enableSafeZoneErosion = builder
                    .comment("Allows stalkers at night to occasionally snuff a single corner torch, press briefly against glass, or rattle closed doors.")
                    .define("enableSafeZoneErosion", true);

            enableCreepyPassiveAnimals = builder
                    .comment("Allows passive land animals to occasionally freeze, lock eyes, and slowly walk toward the player (0 damage, pure dread).")
                    .define("enableCreepyPassiveAnimals", true);

            enableCorruptedAnimals = builder
                    .comment("Allows passive animals struck by a player to rarely turn hostile (scaled 0%-18% by World Corruption).")
                    .define("enableCorruptedAnimals", true);

            enableSleepHorrorEvents = builder
                    .comment("Enables sleep-triggered horror events (#138-#144) with cooldowns and safe spawn-point preservation.")
                    .define("enableSleepHorrorEvents", true);

            builder.pop();
        }
    }

    private StillHereConfig() {
    }

    public static PacePreset pace() {
        return COMMON.pacePreset.get();
    }

    public static boolean isStreamerMode() {
        return COMMON.streamerPrivacyMode.get();
    }

    public static boolean isFlashGuard() {
        return COMMON.photosensitivityFlashGuard.get();
    }

    public static boolean isArchiveOutputEnabled() {
        return COMMON.archiveFileOutput.get();
    }
}
