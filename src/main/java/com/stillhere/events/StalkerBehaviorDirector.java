package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.AbstractStillHereEntity;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.SeenEntity;
import com.stillhere.entities.UnseenEntity;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.SafePlacementHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * v1.5.0 Intelligent Stalker & Psychological Horror Director:
 * - Natural rare-to-uncommon distant Overworld stalking for BLANK_PLAYER (40-68 blocks, tilted stare, 5s vanish rule)
 * - Partial-body peeking spawns behind tree trunks, cabin corners, hill crests, or window edges
 * - Partial safe-zone erosion at night (snuff single corner torch, brief glass press, closed door rattle)
 * - Baiting & investigation traps (lone eerie breadcrumb around a cave bend/ridge -> distant silhouette shift)
 * - Aborted scares (~22% chance tension fog/audio duck aborts cleanly into dead silence)
 * - New spatial 3D horror SFX pack (ghost pickaxe + sealed 1x2 dying-torch cavity, upstairs chest creak,
 *   binaural behind-camera exhale, and subtitle-only invisible stalker in total silence)
 */
public final class StalkerBehaviorDirector {
    private static final Random RNG = new Random();

    private static final Map<UUID, Long> NEXT_BLANK_STALK_TICK = new HashMap<>();
    private static final Map<UUID, Long> NEXT_PEEK_SPAWN_TICK = new HashMap<>();
    private static final Map<UUID, Long> NEXT_EROSION_TICK = new HashMap<>();
    private static final Map<UUID, Long> NEXT_AMBIENT_SFX_TICK = new HashMap<>();
    private static final Map<UUID, Long> NEXT_UPSTAIRS_CHEST_TICK = new HashMap<>();
    private static final Map<UUID, BaitTrap> ACTIVE_BAITS = new HashMap<>();
    private static final Map<UUID, SubtitleStalkerSeq> SUBTITLE_SEQS = new HashMap<>();

    private static final class BaitTrap {
        final BlockPos pos;
        int ticksRemaining;

        BaitTrap(BlockPos pos, int ticksRemaining) {
            this.pos = pos;
            this.ticksRemaining = ticksRemaining;
        }
    }

    private static final class SubtitleStalkerSeq {
        int ticks = 0;
    }

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (data.getPhase() >= 5 || player.isSpectator()) return;
        if (StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return;
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;

        UUID id = player.getUUID();
        long now = level.getGameTime();

        // 1. Advance active subtitle-only invisible stalker (total audio silence!)
        tickSubtitleStalker(player, id);

        // 2. Advance active baiting investigation traps
        tickBaitTrap(level, player, id);

        // Only run background directors every 20 ticks (1 Hz) for negligible TPS impact
        if (now % 20L != 0L) return;

        boolean overworld = level.dimension() == Level.OVERWORLD;
        long tod = level.getDayTime() % 24000L;
        boolean nightOrDusk = tod >= 12000L || level.isRaining();
        double paceMult = Math.max(0.5, StillHereConfig.pace().paceMultiplier);

        // 3. Corrupted Steve (BLANK_PLAYER) Distant Overworld Stalking (40-68 blocks away!)
        if (overworld && StillHereConfig.COMMON.enableBlankPlayerStalking.get()
                && SafePlacementHelper.isOutdoors(level, player.blockPosition())) {
            long nextBlank = NEXT_BLANK_STALK_TICK.getOrDefault(id, now + 20L * 75L);
            if (!NEXT_BLANK_STALK_TICK.containsKey(id)) {
                NEXT_BLANK_STALK_TICK.put(id, nextBlank);
            } else if (now >= nextBlank) {
                long cooldown = (long) ((20L * (180 + RNG.nextInt(240))) / paceMult); // Rare-to-uncommon (~3-7 min)
                NEXT_BLANK_STALK_TICK.put(id, now + cooldown);
                trySpawnBlankPlayerDistantStalker(level, player);
            }
        }

        // 4. Smart Partial-Body Cover Peeking Stalker Spawns (with ~22% Aborted Scare clean silence!)
        long nextPeek = NEXT_PEEK_SPAWN_TICK.getOrDefault(id, now + 20L * 95L);
        if (!NEXT_PEEK_SPAWN_TICK.containsKey(id)) {
            NEXT_PEEK_SPAWN_TICK.put(id, nextPeek);
        } else if (now >= nextPeek) {
            long cooldown = (long) ((20L * (130 + RNG.nextInt(160))) / paceMult);
            NEXT_PEEK_SPAWN_TICK.put(id, now + cooldown);

            // ~22% Aborted Scare: duck audio & briefly roll in entity fog, then abort cleanly into dead silence!
            if (RNG.nextDouble() < 0.22) {
                triggerAbortedScare(player);
            } else if (nightOrDusk || SafePlacementHelper.isUnderground(level, player.blockPosition()) || RNG.nextFloat() < 0.35f) {
                trySpawnCoverPeekingStalker(level, player);
            }
        }

        // 5. Partial Safe-Zone Erosion at night (single corner torch snuff, brief glass press, closed door rattle)
        if (StillHereConfig.COMMON.enableSafeZoneErosion.get() && nightOrDusk) {
            long nextErode = NEXT_EROSION_TICK.getOrDefault(id, now + 20L * 140L);
            if (!NEXT_EROSION_TICK.containsKey(id)) {
                NEXT_EROSION_TICK.put(id, nextErode);
            } else if (now >= nextErode) {
                long cooldown = (long) ((20L * (150 + RNG.nextInt(180))) / paceMult);
                NEXT_EROSION_TICK.put(id, now + cooldown);
                trySafeZoneErosion(level, player);
            }
        }

        // 6. Spatial 3D Horror SFX Pack & Baiting Breadcrumbs
        long nextSfx = NEXT_AMBIENT_SFX_TICK.getOrDefault(id, now + 20L * 65L);
        if (!NEXT_AMBIENT_SFX_TICK.containsKey(id)) {
            NEXT_AMBIENT_SFX_TICK.put(id, nextSfx);
        } else if (now >= nextSfx) {
            long cooldown = (long) ((20L * (95 + RNG.nextInt(135))) / paceMult);
            NEXT_AMBIENT_SFX_TICK.put(id, now + cooldown);
            triggerSpatialAmbientHorror(level, player);
        }
    }

    /**
     * Upstairs chest creak & shut: when sorting storage inside a base, rarely play a spatial chest creak
     * 3-5 blocks directly above the player.
     */
    @SubscribeEvent
    public static void onRightClickChest(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;
        if (!(level.getBlockState(event.getPos()).getBlock() instanceof ChestBlock)) return;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        if (data.getPhase() >= 5 || StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return;
        if (!SafePlacementHelper.isIndoors(level, player.blockPosition())) return;

        long now = level.getGameTime();
        long nextAllowed = NEXT_UPSTAIRS_CHEST_TICK.getOrDefault(player.getUUID(), 0L);
        if (now < nextAllowed) return;

        if (RNG.nextFloat() < 0.20f) {
            NEXT_UPSTAIRS_CHEST_TICK.put(player.getUUID(), now + 20L * 240L);
            BlockPos above = player.blockPosition().above(4);
            level.playSound(null, above, ModSounds.SFX_UPSTAIRS_CHEST.get(), SoundSource.AMBIENT, 0.72f, 0.92f);
            StillHereNetworking.sendFakeSubtitle(player, "Chest creaks shut overhead", 0, 1, 0, 65);
        }
    }

    public static boolean trySpawnBlankPlayerDistantStalker(ServerLevel level, ServerPlayer player) {
        // Never double-stack BLANK_PLAYER within 112 blocks
        if (!level.getEntitiesOfClass(BlankPlayerEntity.class, player.getBoundingBox().inflate(112.0)).isEmpty()) {
            return false;
        }
        if (!SafePlacementHelper.enforceEntityCap(level, player)) return false;

        Optional<BlockPos> spot = SafePlacementHelper.findSafeDistantOutOfFov(player, 40, 68);
        if (spot.isEmpty()) return false;

        BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
        if (bp == null) return false;
        BlockPos pos = spot.get();
        Vec3 toPlayer = player.position().subtract(Vec3.atBottomCenterOf(pos));
        float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
        bp.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0.0F);
        bp.setDistantOverworldStalker(true);
        level.addFreshEntity(bp);
        return true;
    }

    private static void trySpawnCoverPeekingStalker(ServerLevel level, ServerPlayer player) {
        if (!SafePlacementHelper.enforceEntityCap(level, player)) return;
        boolean underground = SafePlacementHelper.isUnderground(level, player.blockPosition());
        int minD = underground ? 18 : 32;
        int maxD = underground ? 32 : 58;

        Optional<SafePlacementHelper.CoverPeekSpot> coverOpt = SafePlacementHelper.findCoverPeekSpot(level, player, minD, maxD);
        BlockPos spawnPos;
        BlockPos hidePos = null;
        if (coverOpt.isPresent()) {
            spawnPos = coverOpt.get().peekPos();
            hidePos = coverOpt.get().hidePos();
        } else {
            Optional<BlockPos> fallback = SafePlacementHelper.findSafeDistantOutOfFov(player, minD, maxD);
            if (fallback.isEmpty()) return;
            spawnPos = fallback.get();
        }

        // Regional check: don't clutter if another stalker is already close
        if (!level.getEntitiesOfClass(AbstractStillHereEntity.class, new AABB(spawnPos).inflate(40.0)).isEmpty()) {
            return;
        }

        // v1.6.0: SEEN (7.5%) and UNSEEN (5%) spawn 4x less often from cover-peeking than before
        int roll = RNG.nextInt(40);
        AbstractStillHereEntity ent;
        if (roll < 3) {
            ent = ModEntities.SEEN.get().create(level);
        } else if (roll < 5) {
            ent = ModEntities.UNSEEN.get().create(level);
        } else {
            ent = ModEntities.OUTLINE.get().create(level);
        }
        if (ent == null) return;

        Vec3 toPlayer = player.position().subtract(Vec3.atBottomCenterOf(spawnPos));
        float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
        ent.moveTo(spawnPos.getX() + 0.5, spawnPos.getY(), spawnPos.getZ() + 0.5, yaw, 0.0F);
        if (hidePos != null) {
            ent.setPeekHidePos(hidePos);
        }
        if (ent instanceof OutlineEntity o) {
            o.setLifetimeTicks(20 * 24);
        }
        level.addFreshEntity(ent);
    }

    private static void triggerAbortedScare(ServerPlayer player) {
        // Duck background music and creep entity fog briefly, then abort cleanly into dead silence (zero jumpscare!)
        SoundDirector.duckMusic(player, 110);
        StillHereNetworking.sendClientUi(player, "FOG_ABORT_TEASE", "", 75);
    }

    private static void trySafeZoneErosion(ServerLevel level, ServerPlayer player) {
        BlockPos bp = player.blockPosition();
        int roll = RNG.nextInt(3);

        if (roll == 0) {
            // 1. Snuff out ONE single corner torch farthest from the player (7-14 blocks)
            BlockPos cornerTorch = null;
            double farthestSq = 0.0;
            for (BlockPos p : BlockPos.betweenClosed(bp.offset(-14, -3, -14), bp.offset(14, 4, 14))) {
                double dSq = p.distSqr(bp);
                if (dSq < 49.0 || dSq > 196.0) continue;
                BlockState st = level.getBlockState(p);
                if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH)) {
                    if (dSq > farthestSq) {
                        farthestSq = dSq;
                        cornerTorch = p.immutable();
                    }
                }
            }
            if (cornerTorch != null) {
                level.setBlock(cornerTorch, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.SMOKE,
                        cornerTorch.getX() + 0.5, cornerTorch.getY() + 0.5, cornerTorch.getZ() + 0.5,
                        10, 0.18, 0.22, 0.18, 0.015);
                level.playSound(null, cornerTorch, SoundEvents.FIRE_EXTINGUISH, SoundSource.AMBIENT, 0.65f, 0.72f);
                StillHereNetworking.sendFakeSubtitle(player, "A corner torch sputters out", 0, 0, 0, 65);
            }
        } else if (roll == 1) {
            // 2. Press an OUTLINE briefly against an exterior glass pane for 2.5s
            Optional<BlockPos> glassOpt = SafePlacementHelper.findNearestGlass(level, bp, 12);
            if (glassOpt.isPresent() && SafePlacementHelper.enforceEntityCap(level, player)) {
                BlockPos glass = glassOpt.get();
                Vec3 away = Vec3.atCenterOf(glass).subtract(player.position()).multiply(1, 0, 1);
                if (away.lengthSqr() > 0.01) {
                    away = away.normalize();
                    BlockPos outside = SafePlacementHelper.findSafeGround(level, BlockPos.containing(
                            glass.getX() + 0.5 + away.x * 1.3, glass.getY() - 1, glass.getZ() + 0.5 + away.z * 1.3), 3);
                    if (SafePlacementHelper.isSafeStandPos(level, outside)) {
                        OutlineEntity o = ModEntities.OUTLINE.get().create(level);
                        if (o != null) {
                            float yaw = (float) (Math.atan2(-away.z, -away.x) * (180.0 / Math.PI)) - 90.0F;
                            o.moveTo(outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5, yaw, 0.0F);
                            o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                            o.setLifetimeTicks(50);
                            level.addFreshEntity(o);
                            level.playSound(null, glass, ModSounds.SFX_WINDOW_TAP.get(), SoundSource.AMBIENT, 0.7f, 0.85f);
                        }
                    }
                }
            }
        } else {
            // 3. Rattle a closed wooden door quietly
            Optional<BlockPos> doorOpt = SafePlacementHelper.findNearestDoor(level, bp, 12);
            if (doorOpt.isPresent()) {
                BlockPos doorPos = doorOpt.get();
                BlockState st = level.getBlockState(doorPos);
                if (st.getBlock() instanceof DoorBlock && !st.getValue(DoorBlock.OPEN)) {
                    level.playSound(null, doorPos, ModSounds.SFX_DOOR_BANG_VIOLENT.get(), SoundSource.HOSTILE, 1.35f, 0.88f);
                    level.playSound(null, doorPos, SoundEvents.WOODEN_DOOR_CLOSE, SoundSource.HOSTILE, 0.8f, 0.72f);
                    StillHereNetworking.sendFakeSubtitle(player, "Something bangs violently on your door", 0, 0, 0, 65);
                }
            }
        }
    }

    private static void triggerSpatialAmbientHorror(ServerLevel level, ServerPlayer player) {
        boolean underground = SafePlacementHelper.isUnderground(level, player.blockPosition());
        int roll = RNG.nextInt(5);

        if (underground && roll <= 1) {
            // 1. Muffled ghost pickaxe mining behind solid stone cave wall + sealed 1x2 cavity with dying torch!
            triggerGhostPickaxeBehindWall(level, player);
        } else if (roll == 2) {
            // 2. Subtitle-only invisible stalker (TOTAL audio silence while subtitles tick cleanly!)
            SUBTITLE_SEQS.put(player.getUUID(), new SubtitleStalkerSeq());
        } else if (roll == 3) {
            // 3. Distorted human-like exhale / low whisper panning binaurally behind camera yaw
            double ear = RNG.nextBoolean() ? -1.4 : 1.4;
            SoundDirector.playBinauralBehind(player, ModSounds.SFX_BEHIND_EXHALE.get(), 0.62f, 0.86f + RNG.nextFloat() * 0.14f, ear, 1.5);
        } else {
            // 4. Baiting & investigation breadcrumb around a cave bend or forest ridge
            tryPlaceInvestigationBait(level, player);
        }
    }

    private static void triggerGhostPickaxeBehindWall(ServerLevel level, ServerPlayer player) {
        BlockPos bp = player.blockPosition();
        // Find a solid stone wall 3-6 blocks away that is at least 4 blocks thick so cavity stays completely sealed
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        Direction chosen = dirs[RNG.nextInt(dirs.length)];
        for (int dist = 3; dist <= 6; dist++) {
            BlockPos cavityFeet = bp.relative(chosen, dist);
            BlockPos cavityHead = cavityFeet.above();
            if (!level.isLoaded(cavityFeet)) continue;
            if (!isPlainStone(level.getBlockState(cavityFeet)) || !isPlainStone(level.getBlockState(cavityHead))) continue;
            if (!isPlainStone(level.getBlockState(cavityFeet.below()))) continue;

            // Ensure all surrounding neighbors are solid stone (sealed cavity, no water/lava/air leak!)
            boolean sealed = true;
            for (Direction d : Direction.values()) {
                if (d == Direction.UP || d == Direction.DOWN) continue;
                if (!level.getBlockState(cavityFeet.relative(d)).blocksMotion()
                        || !level.getBlockState(cavityHead.relative(d)).blocksMotion()) {
                    sealed = false;
                    break;
                }
            }
            if (!sealed) continue;

            // Carve tiny sealed 1x2 cavity with one dying redstone torch inside!
            level.setBlock(cavityHead, Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(cavityFeet, Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
            level.playSound(null, cavityFeet, ModSounds.SFX_GHOST_PICKAXE.get(), SoundSource.AMBIENT, 0.80f, 0.92f);
            StillHereNetworking.sendFakeSubtitle(player, "Muffled pickaxe strikes stone behind the wall", 0, 0, 0, 75);
            return;
        }
        // Fallback: just play muffled ghost pickaxe sound from behind nearest wall
        BlockPos wallPos = bp.relative(chosen, 4);
        level.playSound(null, wallPos, ModSounds.SFX_GHOST_PICKAXE.get(), SoundSource.AMBIENT, 0.75f, 0.90f);
    }

    private static boolean isPlainStone(BlockState st) {
        return st.is(Blocks.STONE) || st.is(Blocks.DEEPSLATE) || st.is(Blocks.ANDESITE)
                || st.is(Blocks.DIORITE) || st.is(Blocks.GRANITE) || st.is(Blocks.TUFF);
    }

    private static void tryPlaceInvestigationBait(ServerLevel level, ServerPlayer player) {
        if (ACTIVE_BAITS.containsKey(player.getUUID())) return;
        Optional<BlockPos> baitOpt = SafePlacementHelper.findSafeDistantOutOfFov(player, 16, 26);
        if (baitOpt.isEmpty()) return;

        BlockPos pos = baitOpt.get();
        if (!level.isEmptyBlock(pos) || !level.getBlockState(pos.below()).blocksMotion()) return;

        if (RNG.nextBoolean()) {
            // Lone eerie flickering torch around the bend
            level.setBlock(pos, Blocks.REDSTONE_TORCH.defaultBlockState(), 3);
        } else {
            // Single eerie dropped breadcrumb item
            ItemStack item = new ItemStack(RNG.nextBoolean() ? Items.TORCH : Items.STICK);
            item.set(DataComponents.CUSTOM_NAME, Component.literal("left here"));
            ItemEntity ie = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.15, pos.getZ() + 0.5, item);
            ie.setDefaultPickUpDelay();
            level.addFreshEntity(ie);
        }
        ACTIVE_BAITS.put(player.getUUID(), new BaitTrap(pos, 20 * 50));
    }

    private static void tickBaitTrap(ServerLevel level, ServerPlayer player, UUID id) {
        BaitTrap trap = ACTIVE_BAITS.get(id);
        if (trap == null) return;
        trap.ticksRemaining--;
        if (trap.ticksRemaining <= 0) {
            ACTIVE_BAITS.remove(id);
            return;
        }
        if (trap.ticksRemaining % 10 != 0) return;

        if (player.position().distanceToSqr(Vec3.atCenterOf(trap.pos)) <= 10.0 * 10.0) {
            ACTIVE_BAITS.remove(id);
            // Curious player investigated the breadcrumb -> shift OUTLINE or NULL_CHUNK in the fog!
            if (SafePlacementHelper.enforceEntityCap(level, player)) {
                Optional<BlockPos> stalkSpot = SafePlacementHelper.findSafeDistantOutOfFov(player, 26, 40);
                if (stalkSpot.isPresent()) {
                    BlockPos sp = stalkSpot.get();
                    AbstractStillHereEntity stalker = RNG.nextBoolean()
                            ? ModEntities.OUTLINE.get().create(level)
                            : ModEntities.NULL_CHUNK.get().create(level);
                    if (stalker != null) {
                        Vec3 toP = player.position().subtract(Vec3.atBottomCenterOf(sp));
                        float yaw = (float) (Math.atan2(toP.z, toP.x) * (180.0 / Math.PI)) - 90.0F;
                        stalker.moveTo(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, yaw, 0.0F);
                        stalker.setLifetimeTicks(20 * 16);
                        level.addFreshEntity(stalker);
                        level.playSound(null, sp, ModSounds.SFX_VOID_HUM.get(), SoundSource.AMBIENT, 0.45f, 0.8f);
                    }
                }
            }
        }
    }

    private static void tickSubtitleStalker(ServerPlayer player, UUID id) {
        SubtitleStalkerSeq seq = SUBTITLE_SEQS.get(id);
        if (seq == null) return;
        seq.ticks++;
        // Total audio silence — pure accessibility subtitle paranoia!
        if (seq.ticks == 1) {
            StillHereNetworking.sendFakeSubtitle(player, "Quiet breathing", 0, 0, -1, 55);
        } else if (seq.ticks == 52) {
            StillHereNetworking.sendFakeSubtitle(player, "Floorboard shifts", -0.6, 0, -0.8, 50);
        } else if (seq.ticks == 96) {
            StillHereNetworking.sendFakeSubtitle(player, "Footsteps stop (close)", 0, 0, -1, 55);
        } else if (seq.ticks >= 145) {
            SUBTITLE_SEQS.remove(id);
        }
    }

    public static void clearPlayerState(UUID id) {
        ACTIVE_BAITS.remove(id);
        SUBTITLE_SEQS.remove(id);
    }

    private StalkerBehaviorDirector() {
    }
}
