package com.stillhere.events;

import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.SafePlacementHelper;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Inverted Emotional Arc Event Director (v1.2.0):
 * - Smart contextual triggers (indoors vs outdoors, cave vs sky, water proximity, Survival vs Creative, anti-spam cooldowns).
 * - Early Days 1-3 (Phases 0-1): Brutal oppressive terror (#53, #54, #87, #102, #119-#122 + Pool G/J/K/A).
 * - Mid/Late (Phases 2-4): Transitions into heartbreaking existential guilt/sorrow & nostalgic memory realms (#101, #123-#127).
 * - Phase 5: Quiet Closure (no hostility).
 */
public final class EventDirector {
    private static final Random RNG = new Random();

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (data.getPhase() >= 5) return;
        if (player.isSpectator()) return;
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;
        if (data.getMercyWindowTicks() > 0) return;

        long now = level.getGameTime();
        long active = data.getActivePlayTicks();

        // 1. Guaranteed Early Terror Hooks
        if (!data.isEvent53Fired() && active > 20 * 180) {
            EventRegistry.trigger(player, 53);
            data.setMercyWindowTicks(20 * 180);
            return;
        }
        if (!data.isEvent54Fired() && active > 20 * 540) {
            EventRegistry.trigger(player, 54);
            data.setMercyWindowTicks(20 * 210);
            return;
        }
        if (!data.isEvent87Fired() && data.getPhase() >= 1 && active > 20 * 960 && StillHereConfig.COMMON.enableBetaWhiteout.get()) {
            EventRegistry.trigger(player, 87);
            data.setMercyWindowTicks(20 * 240);
            return;
        }
        // Organic Teleport Setpiece Triggers (#101-#103 + #119-#122 terrifying realms!)
        if (!data.isEvent101Fired() && data.getPhase() >= 1 && active > 20 * 1350 && (level.getDayTime() % 24000L >= 11500L || data.getIgnoredKnocks() >= 1)) {
            EventRegistry.trigger(player, 101);
            data.setMercyWindowTicks(20 * 260);
            return;
        }
        if (!data.isEvent102Fired() && data.getPhase() >= 1 && active > 20 * 1750 && (SafePlacementHelper.isUnderground(level, player.blockPosition()) || data.getTerror() >= 72.0)) {
            EventRegistry.trigger(player, 102);
            data.setMercyWindowTicks(20 * 260);
            return;
        }
        if (!data.isEvent103Fired() && data.getPhase() >= 2 && active > 20 * 2300 && (SafePlacementHelper.isOutdoors(level, player.blockPosition()) || data.getCorruption() >= 38.0)) {
            EventRegistry.trigger(player, 103);
            data.setMercyWindowTicks(20 * 280);
            return;
        }
        // Organic triggers for the 4 new horrifying teleport realms (#119-#122) in Phases 1-3
        if (data.getPhase() >= 1 && data.getPhase() <= 3 && active > 20 * 1150 && StillHereConfig.pace().allowAcuteSnaps && !player.isCreative()) {
            BlockPos bp = player.blockPosition();
            if (!data.hasTriggeredEvent(119) && SafePlacementHelper.isIndoors(level, bp) && RNG.nextInt(1400) == 0) {
                EventRegistry.trigger(player, 119);
                data.setMercyWindowTicks(20 * 260);
                return;
            }
            if (!data.hasTriggeredEvent(120) && SafePlacementHelper.isUnderground(level, bp) && RNG.nextInt(1400) == 0) {
                EventRegistry.trigger(player, 120);
                data.setMercyWindowTicks(20 * 260);
                return;
            }
            if (!data.hasTriggeredEvent(121) && SafePlacementHelper.isIndoors(level, bp) && active > 20 * 1600 && RNG.nextInt(1500) == 0) {
                EventRegistry.trigger(player, 121);
                data.setMercyWindowTicks(20 * 260);
                return;
            }
            if (!data.hasTriggeredEvent(122) && SafePlacementHelper.isOutdoors(level, bp) && level.getDayTime() % 24000L >= 13000L && RNG.nextInt(1500) == 0) {
                EventRegistry.trigger(player, 122);
                data.setMercyWindowTicks(20 * 280);
                return;
            }
        }

        // Guaranteed Stage 4 Climax (#100 The Last Witness)
        if (!data.isEvent100Fired() && data.getPhase() >= 4 && data.getCorruptionStage() >= 4) {
            EventRegistry.trigger(player, 100);
            data.setMercyWindowTicks(20 * 480);
            return;
        }

        // Organic Layer-1 ARG acrostic signs ("NO ONE IS COMING BACK")
        if (data.getArgSignsRead() < EventRegistry.ARG_ACROSTIC_SIGNS.length && active > 20 * 420 && RNG.nextInt(9000) == 0) {
            int idx = data.getArgSignsRead();
            String[] lines = EventRegistry.ARG_ACROSTIC_SIGNS[idx].split(" / ");
            BlockPos pos = SafePlacementHelper.findSafeAhead(player, 10);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).blocksMotion()) {
                WorldSignHelper.placeSign(level, pos, 0,
                        lines.length > 0 ? lines[0] : "",
                        lines.length > 1 ? lines[1] : "",
                        lines.length > 2 ? lines[2] : "",
                        lines.length > 3 ? lines[3] : "");
                data.incrementArgSignsRead();
            }
        }

        // Regular event pacing scaled by phase & PacePreset (v1.4.0 tightened high-Terror cadence!)
        long baseInterval = switch (data.getPhase()) {
            case 0 -> 20 * 70;
            case 1 -> 20 * 80;
            case 2 -> 20 * 115;
            case 3 -> 20 * 155;
            default -> 20 * 210;
        };
        long scaledInterval = Math.max(20 * 35L, (long) (baseInterval / StillHereConfig.pace().paceMultiplier));
        if (now - data.getLastEventTick() < scaledInterval) return;

        EventPool.Entry chosen = pickWeightedEvent(level, player, data, now);
        if (chosen != null) {
            EventRegistry.trigger(player, chosen.id());
            // Rare Double-Wave / Fake-Relief Scare: quiet 3.5-5s lull -> brutal second jumpscare right behind player's turn!
            if (StillHereConfig.pace().allowAcuteSnaps && !player.isCreative() && data.getPhase() <= 2
                    && (chosen.isAcuteSnap() || chosen.pool() == EventPool.A_MICRO_ANOMALY)
                    && RNG.nextDouble() < (data.getTerror() >= 60.0 ? 0.28 : 0.18)) {
                ActiveHorrorScenarios.startDoubleWave(player);
            }
            // Compressed default Mercy Windows on Standard Fast Burn: 1.5-4.0 min (90-240s) in high-Terror phases!
            boolean highTerror = data.getPhase() <= 1 || data.getTerror() >= 55.0;
            long mercy = highTerror
                    ? 20L * (90 + RNG.nextInt(150))   // 1.5 - 4.0 minutes
                    : 20L * (120 + RNG.nextInt(120)); // 2.0 - 4.0 minutes
            data.setMercyWindowTicks((long) (mercy / Math.max(0.5, StillHereConfig.pace().paceMultiplier)));
        }
    }

    private static EventPool.Entry pickWeightedEvent(ServerLevel level, ServerPlayer player, StillHereSavedData data, long now) {
        int phase = data.getPhase();
        boolean allowSnaps = StillHereConfig.pace().allowAcuteSnaps && !player.isCreative();
        List<EventPool.Entry> pool = new ArrayList<>();

        for (EventPool.Entry e : EventRegistry.all()) {
            if (e.pool() == EventPool.SIGNATURE_HOOK) continue;
            if (phase < e.minPhase() || phase > e.maxPhase()) continue;
            if (e.isAcuteSnap() && !allowSnaps) continue;
            if (data.isEventOnCooldown(e.id(), now)) continue;
            if (!isContextSuitable(level, player, e.id())) continue;

            int weight = computeWeight(e, data);
            for (int i = 0; i < weight; i++) {
                pool.add(e);
            }
        }
        if (pool.isEmpty()) return null;
        return pool.get(RNG.nextInt(pool.size()));
    }

    /**
     * Smart contextual trigger filtering so scares land with surgical timing instead of inside solid dirt walls!
     */
    private static boolean isContextSuitable(ServerLevel level, ServerPlayer player, int id) {
        BlockPos bp = player.blockPosition();
        boolean outdoors = SafePlacementHelper.isOutdoors(level, bp);
        boolean underground = SafePlacementHelper.isUnderground(level, bp);
        boolean indoors = SafePlacementHelper.isIndoors(level, bp);
        boolean night = (level.getDayTime() % 24000L) >= 12500L;

        return switch (id) {
            // Sky / horizon / outdoor-only events
            case 6, 9, 13, 15, 16, 33, 35, 36, 39, 52, 90, 94, 104, 117, 132, 137 -> outdoors;
            // Cave / underground-only events
            case 8, 106, 130 -> underground || indoors;
            // Window / indoor-flavored events
            case 10, 47, 51, 77, 80, 108, 110, 133 -> indoors || SafePlacementHelper.findNearestDoor(level, bp, 12).isPresent()
                    || SafePlacementHelper.findNearestGlass(level, bp, 12).isPresent();
            // Darkness-biased extreme horror triggers (#128, #134, #135)
            case 128, 134 -> level.getMaxLocalRawBrightness(bp) <= 9 || night || underground;
            case 135 -> night || indoors || SafePlacementHelper.findNearestBlock(level, bp, 10,
                    st -> st.getBlock() instanceof net.minecraft.world.level.block.BedBlock).isPresent();
            // Water/ice proximity events
            case 75, 114 -> SafePlacementHelper.isNearWater(level, bp, 10);
            // Ladder event only when actually near ladders or climbing
            case 109 -> player.onClimbable() || SafePlacementHelper.findNearestBlock(level, bp, 4,
                    st -> st.is(net.minecraft.world.level.block.Blocks.LADDER)).isPresent();
            // Sleep-only events (#138-#144) are triggered cleanly by SleepHorrorController during actual sleep (or /stillhere force)
            case 138, 139, 140, 141, 142, 143, 144 -> false;
            // Sleep / night-biased scares
            case 66, 86 -> night || indoors;
            // Nostalgic memory realms (#123-#127) prefer calm open moments, not mid-combat
            case 123, 124, 125, 126, 127 -> player.getHealth() > 8.0f && !player.isUnderWater();
            default -> true;
        };
    }

    private static int computeWeight(EventPool.Entry e, StillHereSavedData d) {
        int p = d.getPhase();
        int w = 1;
        if (p <= 1) {
            if (e.pool() == EventPool.G_ACUTE_SNAP || e.pool() == EventPool.J_DARK_PSYCH_SNAP || e.pool() == EventPool.K_BROKEN_SCRIPT) w = 10;
            else if (e.pool() == EventPool.A_MICRO_ANOMALY || e.pool() == EventPool.F_AUDIO_ANOMALY) w = 3;
        } else if (p == 2) {
            if (e.pool() == EventPool.G_ACUTE_SNAP || e.pool() == EventPool.J_DARK_PSYCH_SNAP) w = 6;
            else if (e.pool() == EventPool.H_DONT_LEAVE_ME || e.pool() == EventPool.C_CHAT_UI_FOURTH_WALL || e.pool() == EventPool.E_WORLD_GEOMETRY) w = 5;
            if (d.getGuilt() >= 35.0 && e.pool() == EventPool.L_OVERWHELMING_GUILT) w = 6;
            if (d.getCling() >= 45.0 && e.pool() == EventPool.H_DONT_LEAVE_ME) w = 7;
        } else {
            if (e.pool() == EventPool.L_OVERWHELMING_GUILT || e.pool() == EventPool.D_EXISTENTIAL_CRISIS) w = 8;
            else if (e.pool() == EventPool.I_DEEP_NOSTALGIA || e.pool() == EventPool.B_NOSTALGIC) w = 5;
            else if (e.isAcuteSnap()) w = 3;
        }
        if (e.id() >= 128 && e.id() <= 137) w += 2;
        if (!d.hasTriggeredEvent(e.id())) w += 2;
        return w;
    }

    private EventDirector() {
    }
}
