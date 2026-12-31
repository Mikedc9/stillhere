package com.stillhere.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stillhere.StillHereMod;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.entities.AbstractStillHereEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

/**
 * Full-screen bespoke horror overlay & visceral camera controller (v1.4.0):
 * - Entity-On-Screen Full-Screen Jumpscares (80-120% viewport height, 2-frame jaw/head twitch,
 *   RGB ghost splits, VHS vertical roll bars, scanline tears, FOV slam 70->38->108->70, roll tilt)
 * - Strictly honors Photosensitivity / Flash Guard (replaces strobes with smooth dark crimson pulse)
 * - #128 Look Behind You micro-camera hijack (~175° whip turn)
 * - #129 Peripheral Dart silhouette sprinting across outer 15% screen edge
 * - #131 Behind The Inventory Grid (peering eyes behind container GUI -> lunge on ESC/close!)
 * - #134 The Hands at the Edge creeping inward along bottom corners in darkness
 * - #136 Heartbeat Panic Sync accelerating proximity thump + pulsing crimson edge vignette
 */
public final class EntityJumpscareOverlay {
    private static final Random RNG = new Random();

    private static final ResourceLocation INV_EYES_TEX =
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "textures/gui/jumpscare/inventory_eyes.png");
    private static final ResourceLocation EDGE_HANDS_TEX =
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "textures/gui/jumpscare/edge_hands.png");

    // Active full-screen entity jumpscare
    private static String activeEntity = null;
    private static int jumpscareMaxTicks = 0;
    private static int jumpscareTicks = 0;

    // Brief FOV punch (e.g. SEEN look-aggro snap)
    private static int cameraPunchTicks = 0;

    // #128 Look Behind You micro-camera hijack
    private static int cameraTurnTicks = 0;
    private static int cameraTurnMaxTicks = 0;
    private static float turnPerTickYaw = 0.0f;

    // #129 Peripheral Dart
    private static int dartTicks = 0;
    private static int dartMaxTicks = 10;
    private static boolean dartLeftSide = true;

    // #131 Behind The Inventory Grid
    private static int inventoryEyesTicks = 0;
    private static boolean inventoryEyesSawOpenScreen = false;

    // #134 The Hands at the Edge
    private static int edgeHandsTicks = 0;
    private static int edgeHandsMaxTicks = 160;

    // #136 Heartbeat Panic Sync
    private static int heartbeatSurgeTicks = 0;
    private static float heartbeatPulse = 0.0f;
    private static int heartbeatBeatTimer = 0;
    private static int stillnessTicks = 0;

    // #132 Lightning Freeze strobe
    private static int lightningStrobeTicks = 0;

    // Passive phantom echoing footsteps after player stops walking
    private static boolean wasMovingLastTick = false;
    private static int phantomStepDelay = 0;

    private EntityJumpscareOverlay() {}

    public static void triggerJumpscare(String entityKey, int durationTicks) {
        activeEntity = sanitizeEntity(entityKey);
        jumpscareMaxTicks = Math.max(10, durationTicks);
        jumpscareTicks = jumpscareMaxTicks;
    }

    public static void triggerCameraPunch(int ticks) {
        cameraPunchTicks = Math.max(cameraPunchTicks, Math.max(4, ticks));
    }

    public static void triggerCameraTurnBehind(int ticks) {
        cameraTurnMaxTicks = Math.max(8, ticks);
        cameraTurnTicks = cameraTurnMaxTicks;
        // Turn ~175 degrees across the turn window (left or right randomly)
        float dir = RNG.nextBoolean() ? 1.0f : -1.0f;
        turnPerTickYaw = (dir * 175.0f) / (float) cameraTurnMaxTicks;
    }

    public static void triggerPeripheralDart(boolean leftSide) {
        dartLeftSide = leftSide;
        dartMaxTicks = 9;
        dartTicks = dartMaxTicks;
    }

    public static void armInventoryEyes(int durationTicks) {
        inventoryEyesTicks = Math.max(inventoryEyesTicks, Math.max(80, durationTicks));
        inventoryEyesSawOpenScreen = false;
    }

    public static void triggerEdgeHands(int durationTicks) {
        edgeHandsMaxTicks = Math.max(80, durationTicks);
        edgeHandsTicks = edgeHandsMaxTicks;
    }

    public static void triggerHeartbeatSurge(int durationTicks) {
        heartbeatSurgeTicks = Math.max(heartbeatSurgeTicks, Math.max(80, durationTicks));
    }

    public static void triggerLightningStrobe(int ticks) {
        lightningStrobeTicks = Math.max(lightningStrobeTicks, Math.max(3, ticks));
    }

    public static void reset() {
        activeEntity = null;
        jumpscareTicks = 0;
        cameraPunchTicks = 0;
        cameraTurnTicks = 0;
        dartTicks = 0;
        inventoryEyesTicks = 0;
        inventoryEyesSawOpenScreen = false;
        edgeHandsTicks = 0;
        heartbeatSurgeTicks = 0;
        heartbeatPulse = 0.0f;
        lightningStrobeTicks = 0;
        phantomStepDelay = 0;
    }

    private static String sanitizeEntity(String raw) {
        if (raw == null || raw.isBlank()) return "seen";
        return switch (raw.toLowerCase()) {
            case "seen", "unseen", "blank_player", "null_chunk", "outline", "remember", "old_friend", "the_host" -> raw.toLowerCase();
            default -> "seen";
        };
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (jumpscareTicks > 0) {
            jumpscareTicks--;
            if (jumpscareTicks == 0) activeEntity = null;
        }
        if (cameraPunchTicks > 0) cameraPunchTicks--;
        if (dartTicks > 0) dartTicks--;
        if (inventoryEyesTicks > 0) inventoryEyesTicks--;
        if (edgeHandsTicks > 0) {
            edgeHandsTicks--;
            // Vanish immediately if the player holds or steps into bright torchlight!
            if (mc.player != null && mc.level != null && mc.level.getMaxLocalRawBrightness(mc.player.blockPosition()) >= 11) {
                edgeHandsTicks = Math.min(edgeHandsTicks, 6);
            }
        }
        if (heartbeatSurgeTicks > 0) heartbeatSurgeTicks--;
        if (lightningStrobeTicks > 0) lightningStrobeTicks--;

        // #128 Look Behind You micro-camera rotation hijack
        if (cameraTurnTicks > 0 && mc.player != null) {
            cameraTurnTicks--;
            mc.player.setYRot(mc.player.getYRot() + turnPerTickYaw);
            mc.player.setYHeadRot(mc.player.getYRot());
        }

        // #136 Heartbeat Panic Sync + Phantom Echoing Footsteps
        heartbeatPulse *= 0.84f;
        if (mc.player != null && mc.level != null && ClientHorrorState.phase < 5 && !mc.isPaused()) {
            boolean moving = mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
            if (!moving && mc.player.onGround()) {
                stillnessTicks = Math.min(stillnessTicks + 1, 200);
                // Phantom echoing footstep 1-2 extra steps after stopping at high Terror!
                if (wasMovingLastTick && ClientHorrorState.terror >= 55.0f && RNG.nextInt(14) == 0) {
                    phantomStepDelay = 7;
                }
            } else {
                stillnessTicks = 0;
            }
            wasMovingLastTick = moving;

            if (phantomStepDelay > 0) {
                phantomStepDelay--;
                if (phantomStepDelay == 0) {
                    double rad = Math.toRadians(mc.player.getYRot());
                    double bx = mc.player.getX() + Math.sin(rad) * 1.4;
                    double bz = mc.player.getZ() - Math.cos(rad) * 1.4;
                    mc.level.playLocalSound(bx, mc.player.getY(), bz, ModSounds.SFX_EAR_CRUNCH.get(), SoundSource.HOSTILE, 0.42f, 0.88f, false);
                }
            }

            // Check closest horror entity within 22 blocks for Heartbeat Panic Sync
            double nearestDist = 999.0;
            if (ClientHorrorState.terror >= 70.0f || heartbeatSurgeTicks > 0 || mc.player.tickCount % 6 == 0) {
                for (AbstractStillHereEntity e : mc.level.getEntitiesOfClass(AbstractStillHereEntity.class, mc.player.getBoundingBox().inflate(22.0))) {
                    double d = e.distanceTo(mc.player);
                    if (d < nearestDist) nearestDist = d;
                }
            }

            boolean panicActive = heartbeatSurgeTicks > 0 || ClientHorrorState.terror >= 70.0f || nearestDist < 18.0;
            if (panicActive) {
                float proxFactor = nearestDist < 18.0 ? (float) Mth.clamp(1.0 - (nearestDist / 18.0), 0.0, 1.0) : 0.0f;
                float terrorFactor = Mth.clamp((ClientHorrorState.terror - 65.0f) / 35.0f, 0.0f, 1.0f);
                float stillFactor = Mth.clamp(stillnessTicks / 160.0f, 0.0f, 0.5f);
                float intensity = Math.max(heartbeatSurgeTicks > 0 ? 0.82f : 0.0f, Math.max(proxFactor, terrorFactor * 0.7f) + stillFactor * 0.35f);
                int beatPeriod = Math.max(9, (int) (26 - intensity * 15));
                heartbeatBeatTimer--;
                if (heartbeatBeatTimer <= 0) {
                    heartbeatBeatTimer = beatPeriod;
                    heartbeatPulse = Mth.clamp(0.35f + intensity * 0.65f, 0.25f, 1.0f);
                    float vol = Mth.clamp(0.22f + intensity * 0.48f, 0.18f, 0.75f);
                    mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                            ModSounds.SFX_SUB_DROP.get(), SoundSource.HOSTILE, vol, 0.55f + intensity * 0.20f, false);
                }
            }
        }
    }

    public static void applyFov(ViewportEvent.ComputeFov event) {
        if (jumpscareTicks > 0 && jumpscareMaxTicks > 0) {
            float progress = 1.0f - ((float) jumpscareTicks / (float) jumpscareMaxTicks);
            // Dramatic FOV slam: 70 -> 38 (0..25%) -> 108 (25..65%) -> 70 (65..100%)
            double base = event.getFOV();
            double target;
            if (progress < 0.25f) {
                target = Mth.lerp(progress / 0.25f, base, 38.0);
            } else if (progress < 0.65f) {
                target = Mth.lerp((progress - 0.25f) / 0.40f, 38.0, 108.0);
            } else {
                target = Mth.lerp((progress - 0.65f) / 0.35f, 108.0, base);
            }
            event.setFOV(target);
        } else if (cameraPunchTicks > 0) {
            event.setFOV(event.getFOV() - cameraPunchTicks * 2.6);
        }
    }

    public static void applyCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (jumpscareTicks > 0) {
            float mag = (float) jumpscareTicks / (float) Math.max(1, jumpscareMaxTicks);
            float shakeRoll = (RNG.nextFloat() - 0.5f) * 22.0f * mag;
            float shakePitch = (RNG.nextFloat() - 0.5f) * 14.0f * mag;
            float shakeYaw = (RNG.nextFloat() - 0.5f) * 12.0f * mag;
            event.setRoll(event.getRoll() + shakeRoll);
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
        } else if (cameraPunchTicks > 0) {
            event.setRoll(event.getRoll() + (RNG.nextFloat() - 0.5f) * 5.0f);
        }
    }

    public static void renderHud(GuiGraphics gg) {
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        boolean flashGuard = StillHereConfig.isFlashGuard();

        // 1. #136 Heartbeat Panic Sync crimson-black pulsing edge vignette
        if (heartbeatPulse > 0.04f) {
            int band = Math.max(22, (int) (h * 0.22f));
            int alpha = ((int) (Mth.clamp(heartbeatPulse * 0.52f, 0.0f, 0.56f) * 255.0f)) << 24;
            int col = alpha | 0x450408;
            gg.fillGradient(0, 0, w, band, col, 0x00450408);
            gg.fillGradient(0, h - band, w, h, 0x00450408, col);
        }

        // 2. #132 Lightning Freeze strobe (softened dark-silver flash when Flash Guard ON)
        if (lightningStrobeTicks > 0) {
            int a = flashGuard ? 0x55222630 : 0xD8EEF4FF;
            gg.fill(0, 0, w, h, a);
        }

        // 3. #129 Peripheral Dart: stretched pitch-black silhouette zipping across outer 15% edge!
        if (dartTicks > 0) {
            float prog = 1.0f - ((float) dartTicks / (float) dartMaxTicks);
            int bandW = Math.max(20, (int) (w * 0.15f));
            int silW = Math.max(12, bandW / 2);
            int silH = (int) (h * 0.78f);
            int x = dartLeftSide
                    ? (int) Mth.lerp(prog, -silW, bandW)
                    : (int) Mth.lerp(prog, w, w - bandW - silW);
            int y = (int) (h * 0.12f);
            gg.fill(x, y, x + silW, y + silH, 0xEE040407);
            // Elongated head & trailing blur streak
            gg.fill(x - 4, y + 6, x + silW + 4, y + 26, 0xCC06060A);
        }

        // 4. #134 The Hands at the Edge: pale blocky hands creeping inward along bottom corners
        if (edgeHandsTicks > 0) {
            float life = 1.0f - ((float) edgeHandsTicks / (float) Math.max(1, edgeHandsMaxTicks));
            float creep = life < 0.75f ? (life / 0.75f) : (1.0f - (life - 0.75f) / 0.25f);
            int handW = Math.max(96, (int) (w * 0.42f));
            int handH = Math.max(48, handW / 2);
            int yOff = (int) (h - handH + (1.0f - creep) * 24.0f) + (RNG.nextInt(5) == 0 ? -2 : 0);
            int slideIn = (int) ((1.0f - creep) * (handW * 0.35f));

            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(0.88f, 0.90f, 0.92f, Mth.clamp(creep * 0.85f, 0.1f, 0.85f));
            // Draw left & right creeping hands symmetrically at bottom edges
            gg.blit(EDGE_HANDS_TEX, -slideIn, yOff, 0, 0, handW, handH, handW, handH);
            gg.blit(EDGE_HANDS_TEX, w - handW + slideIn, yOff, 0, 0, handW, handH, handW, handH);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        // 5. FULL-SCREEN ENTITY-ON-SCREEN JUMPSCARE (80-120% viewport height + RGB split + VHS tears!)
        if (jumpscareTicks > 0 && activeEntity != null) {
            renderFullScreenEntityJumpscare(gg, w, h, flashGuard);
        }
    }

    private static void renderFullScreenEntityJumpscare(GuiGraphics gg, int w, int h, boolean flashGuard) {
        float progress = 1.0f - ((float) jumpscareTicks / (float) Math.max(1, jumpscareMaxTicks));
        int frame = (jumpscareTicks / 2) % 2;
        ResourceLocation faceTex = ResourceLocation.fromNamespaceAndPath(
                StillHereMod.MOD_ID, "textures/gui/jumpscare/" + activeEntity + "_" + frame + ".png");

        // Dark crimson/black strobe backing (smooth dark pulse under Flash Guard!)
        if (flashGuard) {
            int bgAlpha = ((int) ((1.0f - progress * 0.35f) * 215.0f)) << 24;
            gg.fill(0, 0, w, h, bgAlpha | 0x160306);
        } else {
            boolean invertPulse = (jumpscareTicks % 3 == 0);
            int bg = invertPulse ? 0xE22A0408 : 0xEB040407;
            gg.fill(0, 0, w, h, bg);
        }

        // Slam-zoom size: grows rapidly from 88% to 122% of screen height!
        float zoom = Mth.lerp(Math.min(1.0f, progress * 2.4f), 0.88f, 1.22f);
        int size = (int) (h * zoom);
        int jx = (int) ((RNG.nextFloat() - 0.5f) * 28.0f);
        int jy = (int) ((RNG.nextFloat() - 0.5f) * 24.0f);
        int cx = (w - size) / 2 + jx;
        int cy = (h - size) / 2 + jy;

        RenderSystem.enableBlend();
        // RGB Chromatic Ghost Split (red shifted left, cyan shifted right)
        int split = Math.max(4, size / 24);
        RenderSystem.setShaderColor(1.0f, 0.12f, 0.18f, 0.45f);
        gg.blit(faceTex, cx - split, cy, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(0.15f, 0.92f, 1.0f, 0.40f);
        gg.blit(faceTex, cx + split, cy - 2, 0, 0, size, size, size, size);

        // Main stark crisp high-contrast entity closeup face!
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.98f);
        gg.blit(faceTex, cx, cy, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // Vertical VHS roll bar & horizontal scanline tears
        int rollY = (int) ((System.currentTimeMillis() / 12L) % Math.max(1, h));
        gg.fill(0, rollY, w, Math.min(h, rollY + 10), 0x44FFFFFF);
        for (int i = 0; i < 6; i++) {
            int sy = RNG.nextInt(Math.max(1, h - 4));
            int sh = 1 + RNG.nextInt(4);
            gg.fill(0, sy, w, sy + sh, (i % 2 == 0) ? 0x66000000 : (flashGuard ? 0x33220408 : 0x55FF1830));
        }
    }

    // #131 Behind The Inventory Grid: render hollow eyes BEHIND translucent inventory/chest slots!
    public static void onContainerScreenRenderPre(ScreenEvent.Render.Pre event) {
        if (inventoryEyesTicks <= 0) return;
        if (!(event.getScreen() instanceof AbstractContainerScreen<?> screen)) return;
        inventoryEyesSawOpenScreen = true;

        GuiGraphics gg = event.getGuiGraphics();
        int sw = screen.width;
        int sh = screen.height;
        int size = Math.min(sw, sh) / 2 + 24;
        int x = (sw - size) / 2 + (RNG.nextInt(5) == 0 ? RNG.nextInt(5) - 2 : 0);
        int y = (sh - size) / 2 - 6;

        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 0.88f);
        gg.blit(INV_EYES_TEX, x, y, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
    }

    // #131 Lunge outward the EXACT frame the player presses ESC / closes the inventory/chest!
    public static void onContainerScreenClosing(ScreenEvent.Closing event) {
        if (inventoryEyesTicks <= 0 || !inventoryEyesSawOpenScreen) return;
        if (!(event.getScreen() instanceof AbstractContainerScreen<?>)) return;
        inventoryEyesTicks = 0;
        inventoryEyesSawOpenScreen = false;

        Minecraft mc = Minecraft.getInstance();
        triggerJumpscare(RNG.nextBoolean() ? "seen" : "null_chunk", 15);
        if (mc.player != null && mc.level != null) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.3f, 0.85f, false);
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    ModSounds.SFX_SUB_DROP.get(), SoundSource.HOSTILE, 1.25f, 0.75f, false);
        }
    }
}
