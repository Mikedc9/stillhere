package com.stillhere.client;

import com.stillhere.StillHereMod;
import com.stillhere.core.StillHereConfig;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.SeenEntity;
import com.stillhere.entities.UnseenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * v1.5.0 Dynamic Entity-Proximity Fog Controller (Client-Side, Smooth Fade):
 * - Rolls in oppressive cold-dusk / pale-gray fog whenever SEEN, UNSEEN, BLANK_PLAYER, OUTLINE,
 *   or NULL_CHUNK is active within 75 blocks in the Overworld (~2.5s smooth lerp in).
 * - Keeps silhouettes clearly readable at ~28-45 blocks while swallowing the far horizon.
 * - Smoothly fades back to normal over ~3.5s the moment all nearby horror entities vanish.
 * - NEVER overrides Whiteout's or any stillhere:* dimension's custom fog curve, and resets cleanly
 *   on disconnect, respawn, or dimension change.
 */
public final class EntityFogController {
    public static final double DETECTION_RADIUS = 75.0;

    private static float fogFactor = 0.0f;
    private static double nearestEntityDist = 999.0;
    private static String nearestEntityName = "none";
    private static int manualTestTicks = 0;
    private static int abortTeaseTicks = 0;
    private static int sleepWalkFogTicks = 0;

    private EntityFogController() {
    }

    public static void triggerManualTest(int ticks) {
        manualTestTicks = Math.max(20, ticks);
    }

    public static void triggerAbortTease(int ticks) {
        abortTeaseTicks = Math.max(abortTeaseTicks, Math.max(40, ticks));
    }

    public static void triggerSleepWalkFog(int ticks) {
        sleepWalkFogTicks = Math.max(sleepWalkFogTicks, Math.max(60, ticks));
    }

    public static void clearManualAndReset() {
        manualTestTicks = 0;
        abortTeaseTicks = 0;
        sleepWalkFogTicks = 0;
        fogFactor = 0.0f;
        nearestEntityDist = 999.0;
        nearestEntityName = "none";
    }

    public static void reset() {
        clearManualAndReset();
    }

    public static float getFogFactor() {
        return fogFactor;
    }

    public static void printClientStatus() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        String mode = manualTestTicks > 0 ? "TEST_OVERRIDE (" + (manualTestTicks / 20) + "s)"
                : (sleepWalkFogTicks > 0 ? "SLEEPWALK"
                : (abortTeaseTicks > 0 ? "ABORT_TEASE"
                : (nearestEntityDist <= DETECTION_RADIUS ? "ENTITY (" + nearestEntityName + " @ " + String.format("%.1f", nearestEntityDist) + "b)"
                : "CLEAR")));
        mc.player.displayClientMessage(Component.literal(String.format(
                "[stillhere] Entity Fog: %.0f%% | Source: %s | Enabled: %s",
                fogFactor * 100.0f, mode, StillHereConfig.COMMON.enableDynamicEntityFog.get())), false);
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || !mc.player.isAlive()) {
            reset();
            return;
        }
        // Only operate in Overworld; never interfere with stillhere:* custom dimensions (Whiteout, etc.)
        if (mc.level.dimension() != Level.OVERWORLD
                || StillHereMod.MOD_ID.equals(mc.level.dimension().location().getNamespace())) {
            fogFactor = 0.0f;
            nearestEntityDist = 999.0;
            nearestEntityName = "none";
            return;
        }

        if (manualTestTicks > 0) manualTestTicks--;
        if (abortTeaseTicks > 0) abortTeaseTicks--;
        if (sleepWalkFogTicks > 0) sleepWalkFogTicks--;

        if (!StillHereConfig.COMMON.enableDynamicEntityFog.get() && manualTestTicks <= 0) {
            fogFactor = Math.max(0.0f, fogFactor - 0.03f);
            return;
        }

        // Scan every 4 ticks for active stalker entities within 75 blocks
        if (mc.player.tickCount % 4 == 0) {
            double best = 999.0;
            String bestName = "none";
            var box = mc.player.getBoundingBox().inflate(DETECTION_RADIUS);
            for (Entity e : mc.level.getEntities(mc.player, box, EntityFogController::isFogTriggerEntity)) {
                double d = e.distanceTo(mc.player);
                if (d < best) {
                    best = d;
                    bestName = e.getType().getDescription().getString();
                }
            }
            nearestEntityDist = best;
            nearestEntityName = bestName;
        }

        float target = 0.0f;
        if (manualTestTicks > 0 || sleepWalkFogTicks > 0) {
            target = 1.0f;
        } else if (nearestEntityDist <= DETECTION_RADIUS) {
            // Smooth ramp: 0.72 at 75 blocks -> 1.0 at <= 42 blocks so distant silhouettes stand out in thick fog
            float closeness = (float) Mth.clamp((DETECTION_RADIUS - nearestEntityDist) / 33.0, 0.0, 1.0);
            target = Mth.lerp(closeness, 0.72f, 1.0f);
        } else if (abortTeaseTicks > 0) {
            // Aborted scare tease: creeps up to ~0.78 then fades back out cleanly
            target = 0.78f;
        }

        if (target > fogFactor) {
            // Roll in smoothly over ~2.5 seconds (50 ticks)
            fogFactor = Math.min(target, fogFactor + 0.020f);
        } else if (target < fogFactor) {
            // Fade out smoothly over ~3.5 seconds (70 ticks)
            fogFactor = Math.max(target, fogFactor - 0.014f);
        }
    }

    private static boolean isFogTriggerEntity(Entity e) {
        if (!e.isAlive()) return false;
        return e instanceof SeenEntity
                || e instanceof UnseenEntity
                || e instanceof BlankPlayerEntity
                || e instanceof OutlineEntity
                || e instanceof NullChunkEntity;
    }

    public static boolean applyFogDensity(ViewportEvent.RenderFog event) {
        if (fogFactor <= 0.005f) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return false;

        float baseNear = event.getNearPlaneDistance();
        float baseFar = event.getFarPlaneDistance();
        // Target 8..42 blocks: swallows far horizon while keeping silhouettes eerily visible at 28-45 blocks!
        float targetNear = Math.min(baseNear, 8.0F);
        float targetFar = Math.min(baseFar, 42.0F);

        event.setNearPlaneDistance(Mth.lerp(fogFactor, baseNear, targetNear));
        event.setFarPlaneDistance(Mth.lerp(fogFactor, baseFar, targetFar));
        event.setCanceled(true);
        return true;
    }

    public static boolean applyFogColor(ViewportEvent.ComputeFogColor event) {
        if (fogFactor <= 0.005f) return false;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return false;

        long tod = mc.level.getDayTime() % 24000L;
        boolean dark = tod >= 12000L || mc.level.isRaining();
        // Cold dusk / pale-gray eerie fog tint
        float tr = dark ? 0.42F : 0.66F;
        float tg = dark ? 0.45F : 0.69F;
        float tb = dark ? 0.50F : 0.74F;

        float blend = fogFactor * 0.86f;
        event.setRed(Mth.lerp(blend, event.getRed(), tr));
        event.setGreen(Mth.lerp(blend, event.getGreen(), tg));
        event.setBlue(Mth.lerp(blend, event.getBlue(), tb));
        return true;
    }
}
