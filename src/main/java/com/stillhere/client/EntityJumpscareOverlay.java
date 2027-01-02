package com.stillhere.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.stillhere.StillHereMod;
import com.stillhere.core.ModAttachments;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.RememberEntity;
import com.stillhere.entities.SeenEntity;
import com.stillhere.entities.UnseenEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Random;

/**
 * Full-screen bespoke horror overlay & visceral camera controller (v1.5.0):
 * - Entity-On-Screen Full-Screen Jumpscares with silence-cut audio ducking & Flash Guard safety
 * - Gaze Lock-On Dread Feedback (subtle escalating FOV tighten during 1.5s lock-on)
 * - STRICT Entity-Proximity Gated Heartbeat Thuds (ZERO idle ambient thuds when nothing is around!
 *   Fires ONLY when an active horror entity or Corrupted Animal is within <= 36 blocks, or during a
 *   scripted chase/climax surge; scales smoothly by distance with clean minimum cooldown and instant cutoff)
 * - Wrong-surface post-stop footstep (rare, cooldown-gated 0.5s after stopping on stone/grass)
 * - Sleep Event #139 ceiling look-up camera lock
 */
public final class EntityJumpscareOverlay {
    private static final Random RNG = new Random();
    private static final double HEARTBEAT_MAX_ENTITY_DIST = 36.0;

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

    // Subtle escalating dread feedback during 1.5s direct gaze lock
    private static int gazeLockPulseTicks = 0;
    private static int gazeLockStage = 0;

    // Sleep Event #139: camera locked looking straight up at ceiling
    private static int lookUpLockTicks = 0;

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

    // Strictly entity-proximity-gated heartbeat pulse (zero idle spam!)
    private static int heartbeatSurgeTicks = 0;
    private static float heartbeatPulse = 0.0f;
    private static int heartbeatBeatTimer = 0;
    private static double cachedNearestHorrorDist = 999.0;

    // #132 Lightning Freeze strobe
    private static int lightningStrobeTicks = 0;

    // Wrong-surface post-stop footstep (0.5s after player stops walking on stone/grass, long cooldown)
    private static boolean wasMovingLastTick = false;
    private static int phantomStepDelay = 0;
    private static int phantomStepCooldown = 0;

    private EntityJumpscareOverlay() {}

    public static void triggerJumpscare(String entityKey, int durationTicks) {
        activeEntity = sanitizeEntity(entityKey);
        jumpscareMaxTicks = Math.max(10, durationTicks);
        jumpscareTicks = jumpscareMaxTicks;
        // Silence-cut duck music & ambient immediately so jumpscare hits decisively
        duckForJumpscare();
    }

    public static void duckForJumpscare() {
        Minecraft mc = Minecraft.getInstance();
        mc.getSoundManager().stop(null, SoundSource.MUSIC);
        mc.getSoundManager().stop(null, SoundSource.AMBIENT);
    }

    public static void triggerGazeLockPulse(int stage, int ticks) {
        gazeLockStage = Mth.clamp(stage, 1, 3);
        gazeLockPulseTicks = Math.max(gazeLockPulseTicks, Math.max(4, ticks));
    }

    public static void triggerLookUpLock(int ticks) {
        lookUpLockTicks = Math.max(lookUpLockTicks, Math.max(10, ticks));
    }

    public static void triggerCameraPunch(int ticks) {
        cameraPunchTicks = Math.max(cameraPunchTicks, Math.max(4, ticks));
    }

    public static void triggerCameraTurnBehind(int ticks) {
        cameraTurnMaxTicks = Math.max(8, ticks);
        cameraTurnTicks = cameraTurnMaxTicks;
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
        heartbeatSurgeTicks = Math.max(heartbeatSurgeTicks, Math.max(60, durationTicks));
    }

    public static void triggerLightningStrobe(int ticks) {
        lightningStrobeTicks = Math.max(lightningStrobeTicks, Math.max(3, ticks));
    }

    public static void reset() {
        activeEntity = null;
        jumpscareTicks = 0;
        cameraPunchTicks = 0;
        gazeLockPulseTicks = 0;
        gazeLockStage = 0;
        lookUpLockTicks = 0;
        cameraTurnTicks = 0;
        dartTicks = 0;
        inventoryEyesTicks = 0;
        inventoryEyesSawOpenScreen = false;
        edgeHandsTicks = 0;
        heartbeatSurgeTicks = 0;
        heartbeatPulse = 0.0f;
        heartbeatBeatTimer = 0;
        cachedNearestHorrorDist = 999.0;
        lightningStrobeTicks = 0;
        phantomStepDelay = 0;
        phantomStepCooldown = 0;
    }

    private static String sanitizeEntity(String raw) {
        if (raw == null || raw.isBlank()) return "seen";
        return switch (raw.toLowerCase()) {
            case "seen", "unseen", "blank_player", "null_chunk", "outline", "remember", "old_friend", "the_host" -> raw.toLowerCase();
            default -> "seen";
        };
    }

    private static boolean isHeartbeatHorrorEntity(Entity e) {
        if (!e.isAlive()) return false;
        if (e instanceof SeenEntity
                || e instanceof UnseenEntity
                || e instanceof OutlineEntity
                || e instanceof BlankPlayerEntity
                || e instanceof NullChunkEntity
                || e instanceof RememberEntity) {
            return true;
        }
        return e instanceof LivingEntity le && Boolean.TRUE.equals(le.getData(ModAttachments.CORRUPTED_ANIMAL));
    }

    public static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (jumpscareTicks > 0) {
            jumpscareTicks--;
            if (jumpscareTicks == 0) activeEntity = null;
        }
        if (cameraPunchTicks > 0) cameraPunchTicks--;
        if (gazeLockPulseTicks > 0) {
            gazeLockPulseTicks--;
            if (gazeLockPulseTicks == 0) gazeLockStage = 0;
        }
        if (lookUpLockTicks > 0 && mc.player != null) {
            lookUpLockTicks--;
            mc.player.setXRot(Mth.lerp(0.45f, mc.player.getXRot(), -82.0f));
        }
        if (dartTicks > 0) dartTicks--;
        if (inventoryEyesTicks > 0) inventoryEyesTicks--;
        if (edgeHandsTicks > 0) {
            edgeHandsTicks--;
            if (mc.player != null && mc.level != null && mc.level.getMaxLocalRawBrightness(mc.player.blockPosition()) >= 11) {
                edgeHandsTicks = Math.min(edgeHandsTicks, 6);
            }
        }
        if (heartbeatSurgeTicks > 0) heartbeatSurgeTicks--;
        if (lightningStrobeTicks > 0) lightningStrobeTicks--;
        if (phantomStepCooldown > 0) phantomStepCooldown--;

        // #128 Look Behind You micro-camera rotation hijack
        if (cameraTurnTicks > 0 && mc.player != null) {
            cameraTurnTicks--;
            mc.player.setYRot(mc.player.getYRot() + turnPerTickYaw);
            mc.player.setYHeadRot(mc.player.getYRot());
        }

        // Decay vignette pulse smoothly
        heartbeatPulse *= 0.80f;

        if (mc.player != null && mc.level != null && ClientHorrorState.phase < 5 && !mc.isPaused()) {
            // 1. Wrong-surface post-stop footstep (1 heavy wet/wooden step 0.5s after stopping on stone/grass!)
            boolean moving = mc.player.getDeltaMovement().horizontalDistanceSqr() > 0.0025;
            if (!moving && mc.player.onGround()) {
                if (wasMovingLastTick && phantomStepCooldown <= 0 && RNG.nextInt(26) == 0) {
                    BlockState under = mc.level.getBlockState(mc.player.blockPosition().below());
                    boolean stoneOrGrass = under.is(Blocks.STONE) || under.is(Blocks.DEEPSLATE)
                            || under.is(Blocks.COBBLESTONE) || under.is(Blocks.GRASS_BLOCK) || under.is(Blocks.DIRT);
                    if (stoneOrGrass) {
                        phantomStepDelay = 10; // Exact 0.5s after stopping
                        phantomStepCooldown = 20 * 75; // >= 75s cooldown so it never feels spammy
                    }
                }
            }
            wasMovingLastTick = moving;

            if (phantomStepDelay > 0) {
                phantomStepDelay--;
                if (phantomStepDelay == 0) {
                    double rad = Math.toRadians(mc.player.getYRot());
                    double bx = mc.player.getX() + Math.sin(rad) * 1.5;
                    double bz = mc.player.getZ() - Math.cos(rad) * 1.5;
                    mc.level.playLocalSound(bx, mc.player.getY(), bz,
                            ModSounds.SFX_WRONG_FOOTSTEP.get(), SoundSource.HOSTILE, 0.52f, 0.90f, false);
                }
            }

            // 2. STRICT Entity-Proximity Heartbeat Gate (<= 36 blocks of a real horror entity or Corrupted Animal!)
            if (mc.player.tickCount % 5 == 0) {
                double best = 999.0;
                for (Entity e : mc.level.getEntities(mc.player, mc.player.getBoundingBox().inflate(HEARTBEAT_MAX_ENTITY_DIST),
                        EntityJumpscareOverlay::isHeartbeatHorrorEntity)) {
                    double d = e.distanceTo(mc.player);
                    if (d < best) best = d;
                }
                cachedNearestHorrorDist = best;
            }

            boolean entityNearby = cachedNearestHorrorDist <= HEARTBEAT_MAX_ENTITY_DIST;
            boolean panicActive = entityNearby || heartbeatSurgeTicks > 0;

            if (panicActive) {
                float proxIntensity;
                if (entityNearby) {
                    // Subtle at 30-36b (0.12..0.24), moderate 16-30b (0.24..0.62), intense under 16b (0.62..1.0)
                    if (cachedNearestHorrorDist >= 16.0) {
                        float t = (float) Mth.clamp((HEARTBEAT_MAX_ENTITY_DIST - cachedNearestHorrorDist) / 20.0, 0.0, 1.0);
                        proxIntensity = Mth.lerp(t, 0.12f, 0.58f);
                    } else {
                        float t = (float) Mth.clamp((16.0 - cachedNearestHorrorDist) / 14.0, 0.0, 1.0);
                        proxIntensity = Mth.lerp(t, 0.58f, 1.0f);
                    }
                } else {
                    proxIntensity = 0.72f;
                }

                // Clean minimum cooldown (>= 12 ticks at point blank, slow ~34 ticks at 30+ blocks)
                int beatPeriod = Math.max(12, Math.round(Mth.lerp(proxIntensity, 36.0f, 12.0f)));
                heartbeatBeatTimer--;
                if (heartbeatBeatTimer <= 0) {
                    heartbeatBeatTimer = beatPeriod;
                    heartbeatPulse = Mth.clamp(0.18f + proxIntensity * 0.74f, 0.16f, 0.95f);
                    float vol = Mth.clamp(0.15f + proxIntensity * 0.55f, 0.15f, 0.72f);
                    float pitch = 0.72f + proxIntensity * 0.28f;
                    mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                            ModSounds.SFX_HEARTBEAT_THUMP.get(), SoundSource.HOSTILE, vol, pitch, false);
                }
            } else {
                // Immediately cut off when no horror entity is nearby — ZERO idle ambient screen thuds!
                heartbeatBeatTimer = 0;
                heartbeatPulse *= 0.65f;
            }
        } else {
            heartbeatBeatTimer = 0;
            cachedNearestHorrorDist = 999.0;
        }
    }

    public static void applyFov(ViewportEvent.ComputeFov event) {
        if (jumpscareTicks > 0 && jumpscareMaxTicks > 0) {
            float progress = 1.0f - ((float) jumpscareTicks / (float) jumpscareMaxTicks);
            double base = event.getFOV();
            double target;
            if (progress < 0.22f) {
                target = Mth.lerp(progress / 0.22f, base, 28.0);
            } else if (progress < 0.62f) {
                target = Mth.lerp((progress - 0.22f) / 0.40f, 28.0, 118.0);
            } else {
                target = Mth.lerp((progress - 0.62f) / 0.38f, 118.0, base);
            }
            event.setFOV(target);
        } else if (cameraPunchTicks > 0) {
            event.setFOV(event.getFOV() - cameraPunchTicks * 3.2);
        } else if (gazeLockPulseTicks > 0 && gazeLockStage > 0) {
            double tighten = gazeLockStage * 1.45;
            event.setFOV(Math.max(42.0, event.getFOV() - tighten));
        }
    }

    public static void applyCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (jumpscareTicks > 0) {
            float mag = (float) jumpscareTicks / (float) Math.max(1, jumpscareMaxTicks);
            float shakeRoll = (RNG.nextFloat() - 0.5f) * 34.0f * mag;
            float shakePitch = (RNG.nextFloat() - 0.5f) * 22.0f * mag;
            float shakeYaw = (RNG.nextFloat() - 0.5f) * 18.0f * mag;
            event.setRoll(event.getRoll() + shakeRoll);
            event.setPitch(event.getPitch() + shakePitch);
            event.setYaw(event.getYaw() + shakeYaw);
        } else if (cameraPunchTicks > 0) {
            event.setRoll(event.getRoll() + (RNG.nextFloat() - 0.5f) * 7.5f);
        } else if (lookUpLockTicks > 0) {
            event.setPitch(-82.0f);
        }
    }

    public static void renderHud(GuiGraphics gg) {
        int w = gg.guiWidth();
        int h = gg.guiHeight();
        boolean flashGuard = StillHereConfig.isFlashGuard();

        // 1. Proximity-gated heartbeat crimson-black pulsing edge vignette
        if (heartbeatPulse > 0.04f) {
            int band = Math.max(20, (int) (h * 0.20f));
            int alpha = ((int) (Mth.clamp(heartbeatPulse * 0.48f, 0.0f, 0.54f) * 255.0f)) << 24;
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
            gg.blit(EDGE_HANDS_TEX, -slideIn, yOff, 0, 0, handW, handH, handW, handH);
            gg.blit(EDGE_HANDS_TEX, w - handW + slideIn, yOff, 0, 0, handW, handH, handW, handH);
            RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        }

        // 5. FULL-SCREEN ENTITY-ON-SCREEN JUMPSCARE
        if (jumpscareTicks > 0 && activeEntity != null) {
            renderFullScreenEntityJumpscare(gg, w, h, flashGuard);
        }
    }

    private static void renderFullScreenEntityJumpscare(GuiGraphics gg, int w, int h, boolean flashGuard) {
        int elapsed = jumpscareMaxTicks - jumpscareTicks;
        // 2-tick dead-black silence cut right before the face explodes into camera!
        if (elapsed < 2) {
            gg.fill(0, 0, w, h, 0xF8020204);
            return;
        }

        float progress = (float) (elapsed - 2) / (float) Math.max(1, jumpscareMaxTicks - 2);
        int frame = (jumpscareTicks) % 2; // Rapid visceral twitching every single tick!
        ResourceLocation faceTex = ResourceLocation.fromNamespaceAndPath(
                StillHereMod.MOD_ID, "textures/gui/jumpscare/" + activeEntity + "_" + frame + ".png");

        if (flashGuard) {
            int bgAlpha = ((int) ((1.0f - progress * 0.30f) * 230.0f)) << 24;
            gg.fill(0, 0, w, h, bgAlpha | 0x1A0205);
        } else {
            int bg = switch (jumpscareTicks % 4) {
                case 0 -> 0xF23A0208;
                case 2 -> 0xEC160205;
                case 3 -> (elapsed < 5) ? 0xD8D8D8E0 : 0xF0030306;
                default -> 0xF2030306;
            };
            gg.fill(0, 0, w, h, bg);
        }

        // Violent explosive lunge straight out of the screen: 94% -> 148% viewport height!
        float zoom = Mth.lerp(Math.min(1.0f, progress * 3.2f), 0.94f, 1.48f);
        int size = (int) (h * zoom);
        int jx = (int) ((RNG.nextFloat() - 0.5f) * 44.0f);
        int jy = (int) ((RNG.nextFloat() - 0.5f) * 38.0f);
        int cx = (w - size) / 2 + jx;
        int cy = (h - size) / 2 + jy;

        RenderSystem.enableBlend();
        int split = Math.max(6, size / 18);
        RenderSystem.setShaderColor(1.0f, 0.06f, 0.12f, 0.62f);
        gg.blit(faceTex, cx - split, cy, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(0.10f, 0.92f, 1.0f, 0.48f);
        gg.blit(faceTex, cx + split, cy - 3, 0, 0, size, size, size, size);

        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);
        gg.blit(faceTex, cx, cy, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(1.0f, 1.0f, 1.0f, 1.0f);

        // Aggressive VHS static tears & blood-crimson scanlines
        int rollY = (int) ((System.currentTimeMillis() / 9L) % Math.max(1, h));
        gg.fill(0, rollY, w, Math.min(h, rollY + 14), flashGuard ? 0x33661018 : 0x66FFFFFF);
        for (int i = 0; i < 10; i++) {
            int sy = RNG.nextInt(Math.max(1, h - 6));
            int sh = 2 + RNG.nextInt(6);
            gg.fill(0, sy, w, sy + sh, (i % 2 == 0) ? 0x77000000 : (flashGuard ? 0x44280408 : 0x66FF1428));
        }
    }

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

    public static void onContainerScreenClosing(ScreenEvent.Closing event) {
        if (inventoryEyesTicks <= 0 || !inventoryEyesSawOpenScreen) return;
        if (!(event.getScreen() instanceof AbstractContainerScreen<?>)) return;
        inventoryEyesTicks = 0;
        inventoryEyesSawOpenScreen = false;

        Minecraft mc = Minecraft.getInstance();
        String chosen = RNG.nextBoolean() ? "seen" : "null_chunk";
        triggerJumpscare(chosen, 16);
        if (mc.player != null && mc.level != null) {
            mc.level.playLocalSound(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    "seen".equals(chosen) ? ModSounds.SFX_JUMPSCARE_SEEN.get() : ModSounds.SFX_JUMPSCARE_NULL_CHUNK.get(),
                    SoundSource.HOSTILE, 1.5f, 1.0f, false);
        }
    }
}
