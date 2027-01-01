package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Centralized v1.5.0 strict gaze detection & 1.5-second (30-tick) gaze lock-on system:
 * - Tight direct view cone (dot >= 0.965, ~15° around center crosshair aimed at entity bounding box)
 * - Unobstructed server-side raycast (ClipContext.Block.VISUAL)
 * - Requires 30 continuous ticks (1.5s, configurable) with 3-tick mouse jitter grace and fast decay on look-away
 * - Emits subtle escalating dread feedback during lock-on right before an entity snaps!
 */
public final class GazeLockHelper {
    public static final double DIRECT_CONE_MIN_DOT = 0.965;
    public static final double GLANCE_CONE_MIN_DOT = 0.84;
    public static final int JITTER_GRACE_TICKS = 3;

    private GazeLockHelper() {
    }

    public static int requiredLockTicks() {
        return StillHereConfig.COMMON.gazeLockTicks.get();
    }

    /**
     * Strict direct gaze check:
     * 1. Within maxDist
     * 2. Player crosshair aimed tightly at target's bounding box (dot >= 0.965 against eye/chest/mid OR direct AABB ray hit with dot >= 0.965)
     * 3. Unobstructed server-side VISUAL raycast (never triggers through solid walls or dense foliage)
     */
    public static boolean isDirectlyAimedAt(ServerPlayer player, Entity target, double maxDist) {
        return checkAim(player, target, maxDist, DIRECT_CONE_MIN_DOT, true);
    }

    /**
     * Looser glance check (dot >= 0.84 + unobstructed VISUAL LOS) for partial-body peeking/ducking behavior.
     */
    public static boolean isGlancedAt(ServerPlayer player, Entity target, double maxDist) {
        return checkAim(player, target, maxDist, GLANCE_CONE_MIN_DOT, false);
    }

    private static boolean checkAim(ServerPlayer player, Entity target, double maxDist, double minDot, boolean requireTightBox) {
        if (player == null || target == null || !player.isAlive() || player.isSpectator()) return false;
        if (player.level() != target.level()) return false;

        double dist = player.distanceTo(target);
        if (dist > maxDist || dist < 0.2) return false;

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle().normalize();

        Vec3 targetEye = target.getEyePosition();
        Vec3 targetUpper = target.position().add(0.0, target.getBbHeight() * 0.78, 0.0);
        Vec3 targetMid = target.position().add(0.0, target.getBbHeight() * 0.50, 0.0);

        double dotEye = look.dot(targetEye.subtract(eye).normalize());
        double dotUpper = look.dot(targetUpper.subtract(eye).normalize());
        double dotMid = look.dot(targetMid.subtract(eye).normalize());
        double bestDot = Math.max(dotEye, Math.max(dotUpper, dotMid));

        boolean inCone = bestDot >= minDot;
        if (!inCone && requireTightBox) {
            // For close-range tall entities, allow direct crosshair intersection with the entity's bounding box
            AABB box = target.getBoundingBox().inflate(0.14);
            inCone = box.clip(eye, eye.add(look.scale(maxDist))).isPresent();
        }
        if (!inCone) return false;

        // Unobstructed server-side VISUAL raycast to whichever target point is best aligned
        Vec3 bestPoint = (dotEye >= dotUpper && dotEye >= dotMid) ? targetEye
                : (dotUpper >= dotMid ? targetUpper : targetMid);

        if (hasClearVisualLine(player, eye, bestPoint)) return true;
        if (bestPoint != targetEye && dotEye >= minDot - 0.015 && hasClearVisualLine(player, eye, targetEye)) return true;
        if (bestPoint != targetMid && dotMid >= minDot - 0.015 && hasClearVisualLine(player, eye, targetMid)) return true;
        return false;
    }

    public static boolean hasClearVisualLine(ServerPlayer player, Vec3 from, Vec3 to) {
        HitResult hit = player.level().clip(new ClipContext(
                from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS;
    }

    /**
     * Stateful per-entity tracker that accumulates continuous direct gaze ticks per player,
     * tolerating <= 3 ticks of mouse jitter, decaying quickly on look-away, and firing subtle
     * escalating dread cues during the 1.5s lock-on window.
     */
    public static final class GazeLockTracker {
        private static final class Progress {
            int lockTicks = 0;
            int graceTicks = 0;
            int peakTicks = 0;
        }

        private final Map<UUID, Progress> progressByPlayer = new HashMap<>();

        /**
         * Updates gaze lock for a player looking at target.
         *
         * @return true ONLY when the player has held direct unobstructed gaze for >= requiredLockTicks (default 30 ticks = 1.5s).
         */
        public boolean updateAndCheckTriggered(ServerLevel level, Entity target, ServerPlayer player, double maxDist, boolean emitDreadFeedback) {
            UUID id = player.getUUID();
            Progress p = progressByPlayer.computeIfAbsent(id, k -> new Progress());
            int required = requiredLockTicks();

            boolean directlyLooking = isDirectlyAimedAt(player, target, maxDist);
            if (directlyLooking) {
                p.graceTicks = JITTER_GRACE_TICKS;
                p.lockTicks++;
                if (p.lockTicks > p.peakTicks) p.peakTicks = p.lockTicks;

                if (emitDreadFeedback) {
                    emitEscalatingFeedback(level, target, player, p.lockTicks, required);
                }

                if (p.lockTicks >= required) {
                    progressByPlayer.remove(id);
                    return true;
                }
                return false;
            }

            if (p.graceTicks > 0) {
                p.graceTicks--;
                return false;
            }

            if (p.lockTicks > 0) {
                // Decay quickly when looking away so casual sweeps never accumulate into accidental triggers
                p.lockTicks = Math.max(0, p.lockTicks - 3);
            }
            if (p.lockTicks == 0) {
                progressByPlayer.remove(id);
            }
            return false;
        }

        /** Decays all players other than activeId (or all players if activeId == null). */
        public void decayOthers(UUID activeId) {
            Iterator<Map.Entry<UUID, Progress>> it = progressByPlayer.entrySet().iterator();
            while (it.hasNext()) {
                var e = it.next();
                if (activeId != null && e.getKey().equals(activeId)) continue;
                Progress p = e.getValue();
                p.lockTicks = Math.max(0, p.lockTicks - 3);
                if (p.lockTicks == 0) it.remove();
            }
        }

        public boolean isAnyPlayerLocking() {
            for (Progress p : progressByPlayer.values()) {
                if (p.lockTicks > 0) return true;
            }
            return false;
        }

        public int getLockTicks(UUID playerId) {
            Progress p = progressByPlayer.get(playerId);
            return p != null ? p.lockTicks : 0;
        }

        public void clear() {
            progressByPlayer.clear();
        }

        private static void emitEscalatingFeedback(ServerLevel level, Entity target, ServerPlayer player, int lockTicks, int required) {
            if (lockTicks == 5) {
                // Stage 1 (~0.25s): faint realization — subtle 1-tick FOV tighten + whisper-quiet low drone
                StillHereNetworking.sendClientUi(player, "GAZE_LOCK_PULSE", "1", 6);
                level.playSound(null, target.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.AMBIENT, 0.30f, 0.72f);
            } else if (lockTicks == Math.max(12, required / 2)) {
                // Stage 2 (~0.75s): rising dread — tighter subtle FOV pull + distant inhale
                StillHereNetworking.sendClientUi(player, "GAZE_LOCK_PULSE", "2", 8);
                level.playSound(null, player.blockPosition(), ModSounds.SFX_BEHIND_EXHALE.get(), SoundSource.HOSTILE, 0.28f, 0.75f);
            } else if (lockTicks == Math.max(22, required - 6)) {
                // Stage 3 (~1.2s): right before it snaps!
                StillHereNetworking.sendClientUi(player, "GAZE_LOCK_PULSE", "3", 8);
                level.playSound(null, player.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.HOSTILE, 0.42f, 0.58f);
            }
        }
    }
}
