package com.stillhere.events;

import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Inverted Emotional Arc Event Director:
 * - Days 1-3 (Phases 0-1): Hit hard and fast! Fires #53 Day 1 Dusk, #54 Second Knock, #87 Whiteout,
 *   and heavy Pool G/J/K/A scares with short 3-6 min Mercy Windows.
 * - Hour 1-2 (Phase 2): The Crack in the Mask — Cling & Guilt pools (H, C, E, I) surge.
 * - Hour 2-3.5+ (Phases 3-4): Terror tapers off; Existential Dread & Overwhelming Guilt (D, L, B) dominate -> #100 The Last Witness.
 * - Phase 5: Quiet Closure (no hostility).
 */
public final class EventDirector {
    private static final Random RNG = new Random();

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (data.getPhase() >= 5) return; // Phase 5 Closure is peaceful
        if (data.getMercyWindowTicks() > 0) return;

        long now = level.getGameTime();
        long active = data.getActivePlayTicks();

        // 1. Guaranteed Early Terror Hooks
        if (!data.isEvent53Fired() && active > 20 * 180) {
            EventRegistry.trigger(player, 53);
            data.setMercyWindowTicks(20 * 180); // 3 min Mercy Window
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
        // v1.1.0 Organic Teleport Setpiece Triggers (#101 Old House, #102 Zero Light, #103 Before It Loaded)
        if (!data.isEvent101Fired() && data.getPhase() >= 1 && active > 20 * 1350 && (level.getDayTime() % 24000L >= 11500L || data.getIgnoredKnocks() >= 1)) {
            EventRegistry.trigger(player, 101);
            data.setMercyWindowTicks(20 * 260);
            return;
        }
        if (!data.isEvent102Fired() && data.getPhase() >= 1 && active > 20 * 1750 && (player.getY() < 54 || data.getTerror() >= 72.0)) {
            EventRegistry.trigger(player, 102);
            data.setMercyWindowTicks(20 * 260);
            return;
        }
        if (!data.isEvent103Fired() && data.getPhase() >= 2 && active > 20 * 2300 && (level.canSeeSky(player.blockPosition()) || data.getCorruption() >= 38.0)) {
            EventRegistry.trigger(player, 103);
            data.setMercyWindowTicks(20 * 280);
            return;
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
            BlockPos pos = player.blockPosition().relative(player.getDirection(), 10);
            if (level.isEmptyBlock(pos) && level.getBlockState(pos.below()).isSolid()) {
                WorldSignHelper.placeSign(level, pos, 0,
                        lines.length > 0 ? lines[0] : "",
                        lines.length > 1 ? lines[1] : "",
                        lines.length > 2 ? lines[2] : "",
                        lines.length > 3 ? lines[3] : "");
                data.incrementArgSignsRead();
            }
        }

        // Regular event pacing scaled by phase & PacePreset (v1.1.0: tighter, scarier pacing!)
        long baseInterval = switch (data.getPhase()) {
            case 0 -> 20 * 95;  // Faster oppressive early terror
            case 1 -> 20 * 115;
            case 2 -> 20 * 155;
            case 3 -> 20 * 200;
            default -> 20 * 240;
        };
        long scaledInterval = Math.max(20 * 45L, (long) (baseInterval / StillHereConfig.pace().paceMultiplier));
        if (now - data.getLastEventTick() < scaledInterval) return;

        EventPool.Entry chosen = pickWeightedEvent(data, now);
        if (chosen != null) {
            EventRegistry.trigger(player, chosen.id());
            // Shorter tense Mercy Windows early/mid so dread never fully settles
            long mercy = (data.getPhase() <= 1) ? 20 * (120 + RNG.nextInt(90)) : 20 * (170 + RNG.nextInt(120));
            data.setMercyWindowTicks((long) (mercy / Math.max(0.5, StillHereConfig.pace().paceMultiplier)));
        }
    }

    private static EventPool.Entry pickWeightedEvent(StillHereSavedData data, long now) {
        int phase = data.getPhase();
        boolean allowSnaps = StillHereConfig.pace().allowAcuteSnaps;
        List<EventPool.Entry> pool = new ArrayList<>();

        for (EventPool.Entry e : EventRegistry.all()) {
            if (e.pool() == EventPool.SIGNATURE_HOOK) continue;
            if (phase < e.minPhase() || phase > e.maxPhase()) continue;
            if (e.isAcuteSnap() && !allowSnaps) continue;
            if (data.isEventOnCooldown(e.id(), now)) continue;

            int weight = computeWeight(e, data);
            for (int i = 0; i < weight; i++) {
                pool.add(e);
            }
        }
        if (pool.isEmpty()) return null;
        return pool.get(RNG.nextInt(pool.size()));
    }

    private static int computeWeight(EventPool.Entry e, StillHereSavedData d) {
        int p = d.getPhase();
        int w = 1;
        // Inverted arc weighting:
        if (p <= 1) {
            if (e.pool() == EventPool.G_ACUTE_SNAP || e.pool() == EventPool.J_DARK_PSYCH_SNAP || e.pool() == EventPool.K_BROKEN_SCRIPT) w = 6;
            else if (e.pool() == EventPool.A_MICRO_ANOMALY || e.pool() == EventPool.F_AUDIO_ANOMALY) w = 3;
        } else if (p == 2) {
            if (e.pool() == EventPool.H_DONT_LEAVE_ME || e.pool() == EventPool.C_CHAT_UI_FOURTH_WALL || e.pool() == EventPool.E_WORLD_GEOMETRY) w = 5;
            if (d.getGuilt() >= 35.0 && e.pool() == EventPool.L_OVERWHELMING_GUILT) w = 6;
            if (d.getCling() >= 45.0 && e.pool() == EventPool.H_DONT_LEAVE_ME) w = 7;
        } else {
            // Late game (Phases 3-4): devastating quiet, Existential Crisis & Overwhelming Guilt dominate; Snaps taper off
            if (e.pool() == EventPool.L_OVERWHELMING_GUILT || e.pool() == EventPool.D_EXISTENTIAL_CRISIS) w = 8;
            else if (e.pool() == EventPool.I_DEEP_NOSTALGIA || e.pool() == EventPool.B_NOSTALGIC) w = 5;
            else if (e.isAcuteSnap()) w = 1;
        }
        // Favor unvisited events
        if (!d.hasTriggeredEvent(e.id())) w += 2;
        return w;
    }

    private EventDirector() {
    }
}
