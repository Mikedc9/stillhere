package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OldFriendEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.world.SafePlacementHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Multi-beat stateful horror scenario engine powering dynamic sequences
 * (#63, #80, #104-#118, #128, #130, #132, #133, #135, #136, #137, plus Double-Wave Fake-Relief scares)
 * with safe solid-ground / headroom spawning and active entity caps.
 */
public final class ActiveHorrorScenarios {
    public static final int DOUBLE_WAVE_ID = 999;
    private static final Random RNG = new Random();

    // Per-player armed window for #135 Bed Denial (gameTime tick expiry)
    private static final Map<UUID, Long> BED_DENIAL_ARMED_UNTIL = new HashMap<>();

    private static class Task {
        final UUID playerId;
        final int eventId;
        int ticks = 0;
        BlockPos anchorPos;
        UUID entityUuid;
        Vec3 directionVec;
        BlockState savedBlockState;
        int customDelay = 80;

        Task(UUID playerId, int eventId, BlockPos anchorPos) {
            this.playerId = playerId;
            this.eventId = eventId;
            this.anchorPos = anchorPos;
        }
    }

    private static final List<Task> ACTIVE = new ArrayList<>();

    public static void start(ServerPlayer player, int eventId, BlockPos anchorPos, UUID entityUuid) {
        ACTIVE.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == eventId);
        Task t = new Task(player.getUUID(), eventId, anchorPos);
        t.entityUuid = entityUuid;
        Vec3 flat = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        t.directionVec = flat.lengthSqr() < 0.001 ? new Vec3(0.0, 0.0, 1.0) : flat.normalize();
        ACTIVE.add(t);
        while (ACTIVE.size() > 32) ACTIVE.remove(0);
    }

    public static void startDoubleWave(ServerPlayer player) {
        ACTIVE.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == DOUBLE_WAVE_ID);
        Task t = new Task(player.getUUID(), DOUBLE_WAVE_ID, player.blockPosition());
        // 3.5 to 5.0 seconds of deceptive quiet relief before the real second wave slams in!
        t.customDelay = 70 + RNG.nextInt(32);
        ACTIVE.add(t);
    }

    public static void armBedDenial(ServerPlayer player, long durationTicks) {
        BED_DENIAL_ARMED_UNTIL.put(player.getUUID(), player.serverLevel().getGameTime() + durationTicks);
    }

    /**
     * #135 Bed Denial / Under The Floor: intercepts bed sleep attempts when armed by Event #135
     * or passively at high Terror during night/darkness, slamming beneath the mattress and spawning
     * a staring face peering straight up beside the bed.
     */
    @SubscribeEvent
    public static void onCanPlayerSleep(CanPlayerSleepEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getProblem() != null) return;
        ServerLevel level = player.serverLevel();
        StillHereSavedData data = StillHereSavedData.get(player.server);
        if (data.getPhase() >= 5 || player.isCreative() || !StillHereConfig.pace().allowAcuteSnaps) return;

        long now = level.getGameTime();
        Long armedUntil = BED_DENIAL_ARMED_UNTIL.get(player.getUUID());
        boolean explicitlyArmed = armedUntil != null && now <= armedUntil;
        boolean passiveTrigger = !explicitlyArmed && data.getTerror() >= 55.0 && RNG.nextInt(3) == 0;

        if (!explicitlyArmed && !passiveTrigger) return;
        BED_DENIAL_ARMED_UNTIL.remove(player.getUUID());

        // Refuse sleep cleanly!
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        triggerBedDenialSequence(level, player, data, event.getPos());
    }

    public static void triggerBedDenialSequence(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        SoundDirector.playSfxAt(player, bedPos.below(), ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.25f, 0.65f);
        SoundDirector.playSfxAt(player, bedPos.below(), ModSounds.SFX_WOOD_KNOCK.get(), 1.2f, 0.72f);
        StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 14);
        StillHereNetworking.sendViewport(player, "not while it's standing right there.", 0xFFDDDD, 0, 85, 3.2f);
        StillHereNetworking.sendFakeSubtitle(player, "Violent banging directly beneath the mattress", 0, -1, 0, 75);

        // Open a temporary 1-block floor crack beside the bed (restored after 45 ticks!)
        BlockPos crackPos = bedPos.east().below();
        BlockState original = level.getBlockState(crackPos);
        boolean openedCrack = false;
        if (!original.isAir() && !original.is(Blocks.BEDROCK) && original.getDestroySpeed(level, crackPos) >= 0.0f
                && level.getBlockEntity(crackPos) == null && original.blocksMotion()) {
            level.setBlock(crackPos, Blocks.AIR.defaultBlockState(), 3);
            level.sendParticles(ParticleTypes.SMOKE, crackPos.getX() + 0.5, crackPos.getY() + 0.8, crackPos.getZ() + 0.5, 16, 0.3, 0.25, 0.3, 0.02);
            openedCrack = true;
        }

        UUID spawnedId = null;
        if (SafePlacementHelper.enforceEntityCap(level, player)) {
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
            if (nc != null) {
                BlockPos peepPos = openedCrack ? crackPos : SafePlacementHelper.findSafeAhead(player, 2);
                nc.moveTo(peepPos.getX() + 0.5, peepPos.getY() - (openedCrack ? 0.35 : 0.0), peepPos.getZ() + 0.5, player.getYRot() + 180f, -75f);
                nc.setNoGravity(openedCrack);
                nc.setLifetimeTicks(42);
                level.addFreshEntity(nc);
                spawnedId = nc.getUUID();
            }
        }

        ACTIVE.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == 135);
        Task t = new Task(player.getUUID(), 135, crackPos);
        t.entityUuid = spawnedId;
        t.savedBlockState = openedCrack ? original : null;
        ACTIVE.add(t);
        data.addTerror(16.0);
    }

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Task> it = ACTIVE.iterator();
        while (it.hasNext()) {
            Task t = it.next();
            if (!t.playerId.equals(player.getUUID())) continue;
            t.ticks++;
            boolean done = switch (t.eventId) {
                case 63 -> tickUnfinishedCountdown(level, player, data, t);
                case 80 -> tickWindowTapRhythm(level, player, data, t);
                case 104 -> tickDoorRunsAtYou(level, player, data, t);
                case 106 -> tickCaveInhale(level, player, data, t);
                case 107 -> tickFakeFriendlyDog(level, player, data, t);
                case 109 -> tickLadderGrab(level, player, data, t);
                case 111 -> tickSprintBreathHunt(level, player, data, t);
                case 114 -> tickWaterStalker(level, player, data, t);
                case 116 -> tickBrokenHeartbeat(level, player, data, t);
                case 117 -> tickHangingSilhouette(level, player, data, t);
                case 118 -> tickFinalKnock(level, player, data, t);
                case 128 -> tickLookBehindYou(level, player, data, t);
                case 130 -> tickBlackoutTorchWave(level, player, data, t);
                case 132 -> tickLightningFreeze(level, player, data, t);
                case 133 -> tickWindowStareSlam(level, player, data, t);
                case 135 -> tickBedDenialRestore(level, player, data, t);
                case 136 -> tickHeartbeatPanicSync(level, player, data, t);
                case 137 -> tickUpwardRainFlip(level, player, data, t);
                case DOUBLE_WAVE_ID -> tickDoubleWaveScare(level, player, data, t);
                default -> true;
            };
            if (done) it.remove();
        }
    }

    // #63 Unfinished Countdown: live ticking 10 -> 7 -> 4 -> 1 -> dead air + heavy knock
    private static boolean tickUnfinishedCountdown(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 25) {
            StillHereNetworking.sendViewport(p, "7...", 0xEAEAEA, 0, 22, 1.2f);
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHT_SWITCH.get(), 0.55f, 0.9f);
        } else if (t.ticks == 50) {
            StillHereNetworking.sendViewport(p, "4...", 0xFFD8D8, 0, 22, 2.2f);
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHT_SWITCH.get(), 0.65f, 0.8f);
        } else if (t.ticks == 75) {
            StillHereNetworking.sendViewport(p, "1...", 0xFF9999, 0, 28, 3.8f);
            SoundDirector.triggerDeadAir(p, 40);
        } else if (t.ticks == 110) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.05f, 0.78f, 0.4, 1.6);
            StillHereNetworking.sendFakeSubtitle(p, "Slow heavy knock behind you", 0, 0, -1, 60);
            return true;
        }
        return t.ticks > 115;
    }

    // #80 Window Tap Rhythm: 5 frantic escalating taps + brief shadow glance outside
    private static boolean tickWindowTapRhythm(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 12 || t.ticks == 22 || t.ticks == 30 || t.ticks == 37) {
            float pitch = 0.88f + t.ticks * 0.008f;
            SoundDirector.playSfxAt(p, t.anchorPos, ModSounds.SFX_WINDOW_TAP.get(), 1.0f, pitch);
            level.sendParticles(ParticleTypes.ASH, t.anchorPos.getX() + 0.5, t.anchorPos.getY() + 0.5, t.anchorPos.getZ() + 0.5, 4, 0.25, 0.25, 0.25, 0.01);
        } else if (t.ticks == 46) {
            SoundDirector.playSfxAt(p, t.anchorPos, ModSounds.SFX_WINDOW_TAP.get(), 1.2f, 1.25f);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                OutlineEntity o = ModEntities.OUTLINE.get().create(level);
                if (o != null) {
                    BlockPos safe = SafePlacementHelper.findSafeBehind(p, 5);
                    o.moveTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, p.getYRot(), 0);
                    o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                    o.setLifetimeTicks(28);
                    level.addFreshEntity(o);
                }
            }
            return true;
        }
        return t.ticks > 50;
    }

    // #104 The Door That Runs At You: shifts 8 blocks closer safely on ground, slams open on 3rd beat
    private static boolean tickDoorRunsAtYou(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 45 || t.ticks == 90) {
            clearDoor(level, t.anchorPos);
            Vec3 toPlayer = p.position().subtract(Vec3.atCenterOf(t.anchorPos)).multiply(1, 0, 1);
            if (toPlayer.length() > 5.0) {
                Vec3 next = Vec3.atCenterOf(t.anchorPos).add(toPlayer.normalize().scale(8.0));
                t.anchorPos = SafePlacementHelper.findSafeGround(level, BlockPos.containing(next.x, p.getY(), next.z), 6);
                placeStandingDoor(level, t.anchorPos, p.getDirection().getOpposite());
                SoundDirector.playSfxAt(p, t.anchorPos, ModSounds.SFX_WOOD_KNOCK.get(), 1.1f, 0.75f);
                level.sendParticles(ParticleTypes.SMOKE, t.anchorPos.getX() + 0.5, t.anchorPos.getY() + 1.0, t.anchorPos.getZ() + 0.5, 10, 0.3, 0.6, 0.3, 0.02);
                StillHereNetworking.sendViewport(p, t.ticks == 45 ? "IT MOVED CLOSER." : "DON'T BLINK.", 0xFFFFFF, 0, 35, 3.0f);
            }
            return false;
        }
        if (t.ticks == 130) {
            BlockState st = level.getBlockState(t.anchorPos);
            if (st.getBlock() instanceof DoorBlock) {
                level.setBlock(t.anchorPos, st.setValue(DoorBlock.OPEN, true), 3);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.3f, 0.75f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
                if (nc != null) {
                    BlockPos safe = SafePlacementHelper.findSafeGround(level, t.anchorPos, 4);
                    nc.moveTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, p.getYRot() + 180f, 0);
                    nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
                    nc.setLifetimeTicks(90);
                    level.addFreshEntity(nc);
                }
            }
            if (p.position().distanceTo(Vec3.atCenterOf(t.anchorPos)) < 8.0) {
                LethalityEngine.resolveCatch(p, LethalityEngine.OPENED_THE_DOOR, false, false, "THE DOOR OPENED FOR YOU.");
            }
            return false;
        }
        if (t.ticks >= 175) {
            clearDoor(level, t.anchorPos);
            return true;
        }
        return false;
    }

    // #106 The Cave Inhale: extinguishes torches sequentially toward dark bend, then BLANK_PLAYER rushes
    private static boolean tickCaveInhale(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks % 12 == 0 && t.ticks <= 48) {
            int radius = 12 - (t.ticks / 4);
            BlockPos bp = p.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(bp.offset(-radius, -3, -radius), bp.offset(radius, 3, radius))) {
                if (level.getBlockState(pos).is(Blocks.TORCH) || level.getBlockState(pos).is(Blocks.WALL_TORCH)) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                    level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.02);
                    SoundDirector.playSfxAt(p, pos, SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.7f);
                    break;
                }
            }
        }
        if (t.ticks == 60) {
            SoundDirector.playSfx(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.2f, 0.9f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "blank_player", 16);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
                if (bp != null) {
                    BlockPos safe = SafePlacementHelper.findSafeGround(level, t.anchorPos, 5);
                    bp.moveTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, p.getYRot() + 180f, 0);
                    bp.setAnimState(BlankPlayerEntity.STATE_CHASE);
                    bp.setLifetimeTicks(55);
                    level.addFreshEntity(bp);
                }
            }
            StillHereNetworking.syncStateWithTransient(p, d, 10, 1, 0.95f, 35, false, 0, 0, 0, false);
            return true;
        }
        return t.ticks > 65;
    }

    // #107 Fake Friendly Dog: approaches -> neck-snap crack + screech lunge -> heavy dmg / rare kill
    private static boolean tickFakeFriendlyDog(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 55) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent instanceof Wolf wolf) {
                level.sendParticles(ParticleTypes.LARGE_SMOKE, wolf.getX(), wolf.getY() + 0.5, wolf.getZ(), 18, 0.3, 0.4, 0.3, 0.03);
                wolf.discard();
            }
            SoundDirector.playSfx(p, ModSounds.SFX_NECK_SNAP.get(), 1.3f, 0.85f);
            SoundDirector.playSfx(p, ModSounds.SFX_WOLF_WHINE.get(), 1.2f, 0.45f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "outline", 18);
            StillHereNetworking.sendViewport(p, "THAT WASN'T YOUR DOG.", 0xFF4444, 0, 65, 5.5f);
            LethalityEngine.resolveCatch(p, LethalityEngine.LOOKED_STRAIGHT, false, false, "ITS NECK BENT THE WRONG WAY.");
            return true;
        }
        return t.ticks > 60;
    }

    // #109 The Ladder Grab: bangs beneath boots, slows climb, rises from below
    private static boolean tickLadderGrab(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 15 || t.ticks == 35) {
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.25f, 0.65f);
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 2, false, false));
            StillHereNetworking.syncStateWithTransient(p, d, 8, 1, 0.7f, 20, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "SOMETHING IS CLIMBING FASTER THAN YOU.", 0xFFCCCC, 0, 45, 4.0f);
        }
        if (t.ticks == 65) {
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
                if (nc != null) {
                    BlockPos below = SafePlacementHelper.findSafeGround(level, p.blockPosition().below(2), 3);
                    nc.moveTo(below.getX() + 0.5, below.getY(), below.getZ() + 0.5, p.getYRot(), -60f);
                    nc.setLifetimeTicks(30);
                    level.addFreshEntity(nc);
                }
            }
            p.setDeltaMovement(p.getDeltaMovement().x, -0.55, p.getDeltaMovement().z);
            p.hurtMarked = true;
            LethalityEngine.resolveCatch(p, LethalityEngine.LEFT_IN_DARK, false, false, "IT GRABBED YOUR ANKLE.");
            return true;
        }
        return t.ticks > 70;
    }

    // #111 Sprint-Breath Hunt: thunderous steps behind shoulder; BLANK_PLAYER spawns safely behind
    private static boolean tickSprintBreathHunt(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks % 20 == 0 && t.ticks <= 80) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.15f, 1.0f, (t.ticks % 40 == 0) ? -1.0 : 1.0, 1.6);
            StillHereNetworking.sendFakeSubtitle(p, "Heavy sprinting (right behind your shoulder)", 0, 0, -1, 35);
        }
        if (t.ticks == 75) {
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "blank_player", 18);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
                if (bp != null) {
                    BlockPos behind = SafePlacementHelper.findSafeBehind(p, 3);
                    bp.moveTo(behind.getX() + 0.5, behind.getY(), behind.getZ() + 0.5, p.getYRot(), 0);
                    bp.setAnimState(BlankPlayerEntity.STATE_CHASE);
                    bp.setLifetimeTicks(45);
                    level.addFreshEntity(bp);
                }
            }
            LethalityEngine.resolveCatch(p, LethalityEngine.WORE_FACE, false, p.isSprinting(), "YOU SHOULDN'T HAVE LOOKED BACK.");
            return true;
        }
        return t.ticks > 85;
    }

    // #114 The Stalker Under Ice/Water: pale Steve-shaped figure stays aligned beneath boots
    private static boolean tickWaterStalker(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
        if (ent instanceof BlankPlayerEntity bp) {
            bp.setPos(p.getX(), Math.max(level.getMinBuildHeight() + 2, p.getY() - 3.5), p.getZ());
            bp.setXRot(-85.0F);
        }
        if (t.ticks >= 140) {
            if (ent != null) ent.discard();
            return true;
        }
        return false;
    }

    // #116 The Broken Heartbeat: warm july_porch cuts abruptly into flatline + point-blank full-screen lunge
    private static boolean tickBrokenHeartbeat(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 95) {
            SoundDirector.triggerDeadAir(p, 25);
            SoundDirector.playSfx(p, ModSounds.SFX_FUSE_POP.get(), 1.25f, 0.7f);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.75f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 22);
            StillHereNetworking.syncStateWithTransient(p, d, 18, 2, 1.0f, 28, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "YOU THOUGHT YOU WERE SAFE.", 0xFF2222, 0, 65, 6.5f);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
                if (nc != null) {
                    BlockPos front = SafePlacementHelper.findSafeAhead(p, 2);
                    nc.moveTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, p.getYRot() + 180f, 0);
                    nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
                    nc.setLifetimeTicks(28);
                    level.addFreshEntity(nc);
                }
            }
            LethalityEngine.resolveCatch(p, LethalityEngine.STAYED_TOO_LONG, false, false, "NOT EVEN THE MUSIC IS SAFE.");
            return true;
        }
        return t.ticks > 100;
    }

    // #117 The Hanging Silhouette: hovers rigidly overhead -> drop-impact lunge
    private static boolean tickHangingSilhouette(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 65) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent instanceof NullChunkEntity nc) {
                BlockPos drop = SafePlacementHelper.findSafeAhead(p, 2);
                nc.setPos(drop.getX() + 0.5, drop.getY(), drop.getZ() + 0.5);
                nc.setLifetimeTicks(20);
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.7f);
            SoundDirector.playSfx(p, ModSounds.SFX_NECK_SNAP.get(), 1.1f, 0.9f);
            StillHereNetworking.sendViewport(p, "DON'T WALK UNDER THE TREES AT NIGHT.", 0xFFCCCC, 0, 65, 5.0f);
            LethalityEngine.resolveCatch(p, LethalityEngine.LOOKED_STRAIGHT, false, false, "IT DROPPED STRAIGHT ONTO YOU.");
            return true;
        }
        return t.ticks > 70;
    }

    // #118 The Final Knock: 4 simultaneous knocks -> dead silence -> gentle front tap -> old_friend
    private static boolean tickFinalKnock(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 35) {
            SoundDirector.triggerDeadAir(p, 55);
        } else if (t.ticks == 95) {
            SoundDirector.playSfx(p, ModSounds.SFX_WINDOW_TAP.get(), 0.7f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "One gentle tap on the front door", 0, 0, 1, 70);
        } else if (t.ticks == 135) {
            SoundDirector.playSfx(p, SoundEvents.WOODEN_DOOR_OPEN, 0.85f, 0.72f);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(level);
                if (of != null) {
                    BlockPos front = SafePlacementHelper.findSafeAhead(p, 5);
                    of.moveTo(front.getX() + 0.5, front.getY(), front.getZ() + 0.5, p.getYRot() + 180f, 0);
                    of.setLifetimeTicks(120);
                    level.addFreshEntity(of);
                }
            }
            StillHereNetworking.sendViewport(p, "you never answered any of the doors.", 0xD4E8F0, 0, 105, 0.4f);
            return true;
        }
        return t.ticks > 140;
    }

    // #128 Look Behind You: dead silence -> binaural whisper -> entity spawns 3b behind -> 0.6s 175° camera turn -> jumpscare!
    private static boolean tickLookBehindYou(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 14) {
            BlockPos behind = SafePlacementHelper.findSafeBehind(p, 3);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                OutlineEntity stalker = ModEntities.OUTLINE.get().create(level);
                if (stalker != null) {
                    stalker.moveTo(behind.getX() + 0.5, behind.getY(), behind.getZ() + 0.5, p.getYRot(), 0.0f);
                    stalker.setAnimState(OutlineEntity.STATE_LUNGE);
                    stalker.setLifetimeTicks(20);
                    level.addFreshEntity(stalker);
                    t.entityUuid = stalker.getUUID();
                }
            }
            // Whip camera ~175° around for 0.6s (12 ticks) directly onto the entity!
            StillHereNetworking.sendClientUi(p, "CAMERA_TURN_BEHIND", "", 12);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.15f, 0.78f, 0.8, 1.2);
        } else if (t.ticks == 26) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent != null) ent.discard();
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "seen", 22);
            SoundDirector.playSnapBoom(p);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.7f);
            StillHereNetworking.sendViewport(p, "RIGHT BEHIND YOU.", 0xFF3333, 0, 55, 6.0f);
            d.addTerror(18.0);
            return true;
        }
        return t.ticks > 30;
    }

    // #130 Blackout Torch Wave: rolling wall of darkness kills torches linearly toward player + splashing chase
    private static boolean tickBlackoutTorchWave(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 6 || t.ticks == 18 || t.ticks == 30 || t.ticks == 42 || t.ticks == 54) {
            int step = t.ticks / 12; // 0..4 -> distance 16, 12, 9, 5, 2
            int dist = Math.max(2, 16 - step * 3);
            Vec3 center = p.position().add(t.directionVec.scale(dist));
            BlockPos sliceCenter = BlockPos.containing(center.x, p.getY(), center.z);
            int ext = 0;
            for (BlockPos bp : BlockPos.betweenClosed(sliceCenter.offset(-4, -3, -4), sliceCenter.offset(4, 4, 4))) {
                BlockState st = level.getBlockState(bp);
                if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH) || st.is(Blocks.SOUL_TORCH) || st.is(Blocks.SOUL_WALL_TORCH)) {
                    level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, bp.getX() + 0.5, bp.getY() + 0.5, bp.getZ() + 0.5, 10, 0.25, 0.25, 0.25, 0.02);
                    ext++;
                }
            }
            if (ext > 0) {
                SoundDirector.playSfxAt(p, sliceCenter, SoundEvents.FIRE_EXTINGUISH, 1.0f, 0.65f);
            }
            // Uneven running splashes racing inside the advancing dark wall!
            level.sendParticles(ParticleTypes.SQUID_INK, center.x, p.getY() + 1.0, center.z, 18, 1.8, 1.2, 1.8, 0.02);
            SoundDirector.playSfxAt(p, sliceCenter, ModSounds.SFX_SPRINT_STEPS.get(), 1.1f + step * 0.08f, 0.85f + step * 0.05f);
            SoundDirector.playSfxAt(p, sliceCenter, ModSounds.SFX_VOID_SLOSH.get(), 0.9f + step * 0.08f, 0.78f);
            StillHereNetworking.sendFakeSubtitle(p, "Heavy wet footsteps race inside the dark wall", 0, 0, 1, 25);
        } else if (t.ticks == 64) {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 75, 0, false, false));
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHTBULB_POP.get(), 1.25f, 0.75f);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.72f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 20);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 12);
            StillHereNetworking.sendViewport(p, "THE DARK REACHED YOU.", 0xFFDDDD, 0, 55, 5.0f);
            d.addTerror(18.0);
            return true;
        }
        return t.ticks > 68;
    }

    // #132 The Lightning Freeze: 3 silent strobe flashes advancing entity 24 -> 11 -> 3 blocks!
    private static boolean tickLightningFreeze(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 1) {
            StillHereNetworking.sendClientUi(p, "LIGHTNING_STROBE", "", 5);
            SoundDirector.playSfx(p, SoundEvents.LIGHTNING_BOLT_THUNDER, 0.35f, 0.6f);
            if (SafePlacementHelper.enforceEntityCap(level, p)) {
                OutlineEntity stalker = ModEntities.OUTLINE.get().create(level);
                if (stalker != null) {
                    BlockPos pos24 = SafePlacementHelper.findSafeAhead(p, 22);
                    stalker.moveTo(pos24.getX() + 0.5, pos24.getY(), pos24.getZ() + 0.5, p.getYRot() + 180f, 0.0f);
                    stalker.setAnimState(OutlineEntity.STATE_IDLE);
                    stalker.setLifetimeTicks(65);
                    level.addFreshEntity(stalker);
                    t.entityUuid = stalker.getUUID();
                }
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 22, 0, false, false));
        } else if (t.ticks == 24) {
            StillHereNetworking.sendClientUi(p, "LIGHTNING_STROBE", "", 5);
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_SNAP.get(), 0.9f, 0.85f);
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            BlockPos pos11 = SafePlacementHelper.findSafeAhead(p, 11);
            if (ent != null) {
                ent.moveTo(pos11.getX() + 0.5, pos11.getY(), pos11.getZ() + 0.5, p.getYRot() + 180f, 0.0f);
                if (ent instanceof OutlineEntity o) o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 22, 0, false, false));
        } else if (t.ticks == 46) {
            StillHereNetworking.sendClientUi(p, "LIGHTNING_STROBE", "", 6);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.25f, 0.72f);
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            BlockPos pos3 = SafePlacementHelper.findSafeAhead(p, 3);
            if (ent != null) {
                ent.moveTo(pos3.getX() + 0.5, pos3.getY(), pos3.getZ() + 0.5, p.getYRot() + 180f, 0.0f);
                if (ent instanceof OutlineEntity o) o.setAnimState(OutlineEntity.STATE_LUNGE);
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 50, 0, false, false));
        } else if (t.ticks == 53) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent != null) ent.discard();
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "seen", 22);
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.sendViewport(p, "IT ONLY MOVED IN THE FLASH.", 0xFFFFFF, 0, 55, 5.5f);
            d.addTerror(18.0);
            return true;
        }
        return t.ticks > 58;
    }

    // #133 Fake Player Knock & Window Stare: figure pressed against glass slams pane when approached
    private static boolean tickWindowStareSlam(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        double dist = p.position().distanceTo(Vec3.atCenterOf(t.anchorPos));
        if (t.ticks == 18 || t.ticks == 42) {
            SoundDirector.playSfxAt(p, t.anchorPos, ModSounds.SFX_WINDOW_TAP.get(), 1.0f, 0.88f);
        }
        if (dist <= 4.5 || t.ticks >= 72) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent != null) ent.discard();
            SoundDirector.playSfxAt(p, t.anchorPos, ModSounds.SFX_GLASS_SHATTER_SCARE.get(), 1.3f, 0.9f);
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.2f, 0.78f);
            level.sendParticles(ParticleTypes.WHITE_ASH, t.anchorPos.getX() + 0.5, t.anchorPos.getY() + 0.5, t.anchorPos.getZ() + 0.5, 22, 0.4, 0.5, 0.4, 0.04);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "old_friend", 20);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 10);
            StillHereNetworking.sendViewport(p, "LET ME INSIDE.", 0xFFE6E6, 0, 55, 5.5f);
            d.addTerror(16.0);
            return true;
        }
        return false;
    }

    // #135 Bed Denial: jumpscare beat + cleanly restore temporary floor crack after 42 ticks
    private static boolean tickBedDenialRestore(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 16) {
            SoundDirector.playSfx(p, ModSounds.SFX_CEILING_SPLINTER.get(), 1.2f, 0.75f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "unseen", 18);
        }
        if (t.ticks >= 44) {
            var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
            if (ent != null) ent.discard();
            if (t.savedBlockState != null && level.getBlockState(t.anchorPos).isAir()) {
                level.setBlock(t.anchorPos, t.savedBlockState, 3);
            }
            return true;
        }
        return false;
    }

    // #136 Heartbeat Panic Sync: climbing heartbeat peaks -> dead air silence -> sudden binaural snap!
    private static boolean tickHeartbeatPanicSync(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 135) {
            SoundDirector.triggerDeadAir(p, 32);
            StillHereNetworking.sendFakeSubtitle(p, "Heartbeat stops completely", 0, 0, 0, 35);
        } else if (t.ticks == 168) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_STATIC_SNAP.get(), 1.3f, 0.8f, RNG.nextBoolean() ? -1.4 : 1.4, 1.0);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.25f, 0.72f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "outline", 18);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 10);
            d.addTerror(14.0);
            return true;
        }
        return t.ticks > 175;
    }

    // #137 Upward Rain / Ash Gravity Flip: rising rain/ash particles + mobs frozen staring straight up
    private static boolean tickUpwardRainFlip(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks % 3 == 0) {
            for (int i = 0; i < 6; i++) {
                double rx = p.getX() + (RNG.nextDouble() - 0.5) * 22.0;
                double rz = p.getZ() + (RNG.nextDouble() - 0.5) * 22.0;
                double baseY = p.getY() - 1.0 + ((t.ticks * 0.45 + i * 2.1) % 14.0);
                level.sendParticles(p, ParticleTypes.WHITE_ASH, true, rx, baseY, rz, 2, 0.15, 0.8, 0.15, 0.14);
                if (i % 2 == 0) {
                    level.sendParticles(p, ParticleTypes.END_ROD, true, rx, baseY + 0.5, rz, 1, 0.05, 0.9, 0.05, 0.18);
                }
            }
        }
        if (t.ticks % 10 == 0) {
            List<LivingEntity> mobs = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(28.0),
                    e -> !(e instanceof Player) && e.isAlive());
            for (LivingEntity le : mobs) {
                le.setXRot(-85.0f);
                if (le instanceof Mob m) {
                    m.getNavigation().stop();
                    m.getLookControl().setLookAt(le.getX(), le.getY() + 24.0, le.getZ(), 90.0f, 90.0f);
                }
            }
        }
        if (t.ticks == 120) {
            SoundDirector.playSfx(p, ModSounds.SFX_WEEPING_RAIN.get(), 0.95f, 0.72f);
        }
        return t.ticks >= 240;
    }

    // Double-Wave / Fake-Relief Scare: quiet lull -> sudden real second jumpscare right behind your turn!
    private static boolean tickDoubleWaveScare(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == t.customDelay - 12) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.1f, 0.95f, RNG.nextBoolean() ? -1.3 : 1.3, 1.2);
            StillHereNetworking.sendFakeSubtitle(p, "One more step right behind you", 0, 0, -1, 25);
        } else if (t.ticks == t.customDelay) {
            String[] pool = {"seen", "null_chunk", "outline", "unseen"};
            String pick = pool[RNG.nextInt(pool.length)];
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", pick, 20);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 10);
            SoundDirector.playSnapBoom(p);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.72f);
            StillHereNetworking.sendViewport(p, "IT WASN'T OVER.", 0xFF3333, 0, 48, 6.0f);
            d.addTerror(12.0);
            return true;
        }
        return t.ticks > t.customDelay + 5;
    }

    public static void placeStandingDoor(ServerLevel level, BlockPos pos, Direction facing) {
        if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())) return;
        BlockState lower = ModBlocks.WRONG_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = ModBlocks.WRONG_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        level.setBlock(pos, lower, 3);
        level.setBlock(pos.above(), upper, 3);
    }

    private static void clearDoor(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).getBlock() instanceof DoorBlock) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        if (level.getBlockState(pos.above()).getBlock() instanceof DoorBlock) level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 3);
    }

    private ActiveHorrorScenarios() {
    }
}
