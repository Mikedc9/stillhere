package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModSounds;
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
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

/**
 * Multi-beat stateful horror scenario engine powering dynamic sequences (#63, #80, #104-#118)
 * with safe solid-ground / headroom spawning and active entity caps.
 */
public final class ActiveHorrorScenarios {
    private static class Task {
        final UUID playerId;
        final int eventId;
        int ticks = 0;
        BlockPos anchorPos;
        UUID entityUuid;

        Task(UUID playerId, int eventId, BlockPos anchorPos) {
            this.playerId = playerId;
            this.eventId = eventId;
            this.anchorPos = anchorPos;
        }
    }

    private static final List<Task> ACTIVE = new ArrayList<>();

    public static void start(ServerPlayer player, int eventId, BlockPos anchorPos, UUID entityUuid) {
        // Prevent duplicate concurrent instances of the same scenario for one player
        ACTIVE.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == eventId);
        Task t = new Task(player.getUUID(), eventId, anchorPos);
        t.entityUuid = entityUuid;
        ACTIVE.add(t);
        while (ACTIVE.size() > 24) ACTIVE.remove(0);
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
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.05f, 0.78f);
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
            SoundDirector.playSfx(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.15f, 1.0f);
            StillHereNetworking.sendFakeSubtitle(p, "Heavy sprinting (right behind your shoulder)", 0, 0, -1, 35);
        }
        if (t.ticks == 75) {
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

    // #116 The Broken Heartbeat: warm july_porch cuts abruptly into flatline + point-blank lunge
    private static boolean tickBrokenHeartbeat(ServerLevel level, ServerPlayer p, StillHereSavedData d, Task t) {
        if (t.ticks == 95) {
            SoundDirector.triggerDeadAir(p, 25);
            SoundDirector.playSfx(p, ModSounds.SFX_FUSE_POP.get(), 1.25f, 0.7f);
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.75f);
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
