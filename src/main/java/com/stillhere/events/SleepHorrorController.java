package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.UnseenEntity;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.ExtendedRealmsController;
import com.stillhere.world.SafePlacementHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;

/**
 * v1.5.0 Sleep-Triggered Horror Events (#138-#144 -> 144 total events):
 * - #138 The Wrong Morning
 * - #139 Standing Over The Bed
 * - #140 Circling The House
 * - #141 Sleepwalk Relocation
 * - #142 Dream-Flash Corridor
 * - #143 Someone Else In The Room
 * - #144 The False Dawn
 *
 * Respects per-player cooldowns and always preserves spawn-point setting so sleeping
 * is never permanently soft-locked.
 */
public final class SleepHorrorController {
    private static final Random RNG = new Random();
    private static final long ORGANIC_COOLDOWN_TICKS = 20L * 60L * 10L; // 10 minutes between organic sleep scares

    private static final Map<UUID, Long> SLEEP_COOLDOWN_UNTIL = new HashMap<>();
    private static final Map<UUID, PendingSleep> PENDING = new HashMap<>();
    private static final List<ActiveSleepTask> ACTIVE_TASKS = new ArrayList<>();

    private record PendingSleep(int eventId, BlockPos bedPos, boolean midSleep) {}

    private static final class ActiveSleepTask {
        final UUID playerId;
        final int eventId;
        final BlockPos bedPos;
        int ticks = 0;
        UUID entityUuid = null;
        BlockPos auxPos = null;
        double startX, startY, startZ;
        float startYaw, startPitch;

        ActiveSleepTask(UUID playerId, int eventId, BlockPos bedPos) {
            this.playerId = playerId;
            this.eventId = eventId;
            this.bedPos = bedPos;
        }
    }

    private SleepHorrorController() {
    }

    @SubscribeEvent
    public static void onCanPlayerSleep(CanPlayerSleepEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (event.getProblem() != null) return;
        if (!StillHereConfig.COMMON.enableSleepHorrorEvents.get()) return;
        if (StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return;
        if (player.isCreative() || player.isSpectator()) return;

        ServerLevel level = player.serverLevel();
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        if (data.getPhase() >= 5) return;

        long now = level.getGameTime();
        long cdUntil = SLEEP_COOLDOWN_UNTIL.getOrDefault(player.getUUID(), 0L);
        if (now < cdUntil) return;

        // Early vs late pacing: ~28% in Phase 0, ~44% in Phases 1-3, ~34% in Phase 4
        double chance = switch (data.getPhase()) {
            case 0 -> 0.28;
            case 1, 2, 3 -> 0.44;
            default -> 0.34;
        };
        if (RNG.nextDouble() >= chance) return;

        // v1.6.0: Weight mid-sleep jumpscare (#139 Standing Over The Bed / direct bed jumpscare) nicely so players can get jumpscared while sleeping!
        int chosenId = RNG.nextInt(4) == 0 ? 139 : (138 + RNG.nextInt(7)); // 138..144
        BlockPos bedPos = event.getPos().immutable();
        SLEEP_COOLDOWN_UNTIL.put(player.getUUID(), now + ORGANIC_COOLDOWN_TICKS);

        if (chosenId == 140) {
            // Preserve player's spawn point cleanly even though Circling The House interrupts sleep!
            player.setRespawnPosition(level.dimension(), bedPos, player.getYRot(), false, true);
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            triggerEvent(player, 140, bedPos);
            data.markEventTriggered(140, now, 3600);
            StillHereNetworking.syncState(player, data);
            return;
        }

        boolean isMidSleep = (chosenId == 139 || chosenId == 143);
        PENDING.put(player.getUUID(), new PendingSleep(chosenId, bedPos, isMidSleep));
    }

    @SubscribeEvent
    public static void onSleepFinishedTime(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel sl)) return;
        for (ServerPlayer sp : sl.players()) {
            PendingSleep p = PENDING.get(sp.getUUID());
            if (p != null && p.eventId() == 138) {
                // #138 The Wrong Morning: force wake-up time to bruised late dusk (~13000)
                long dayStart = (sl.getDayTime() / 24000L) * 24000L;
                long duskTarget = dayStart + 13000L;
                if (duskTarget <= sl.getDayTime()) duskTarget += 24000L;
                event.setTimeAddition(Math.max(1L, duskTarget - sl.getDayTime()));
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerWakeUp(PlayerWakeUpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PendingSleep pending = PENDING.get(player.getUUID());
        if (pending == null) return;

        // If player manually clicked Leave Bed early before mid-sleep/dawn trigger, cancel cleanly
        if (event.wakeImmediately()) {
            PENDING.remove(player.getUUID());
            return;
        }

        if (!pending.midSleep()) {
            PENDING.remove(player.getUUID());
            StillHereSavedData data = StillHereSavedData.get(player.server);
            triggerEvent(player, pending.eventId(), pending.bedPos());
            data.markEventTriggered(pending.eventId(), player.serverLevel().getGameTime(), 3600);
            StillHereNetworking.syncState(player, data);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ServerLevel level = player.serverLevel();

        // 1. Check mid-sleep interruptions (#139 Standing Over The Bed, #143 Someone Else In The Room)
        PendingSleep pending = PENDING.get(player.getUUID());
        if (pending != null && pending.midSleep() && player.isSleeping()) {
            if (player.getSleepTimer() >= 40) { // ~2 seconds into sleep fade!
                PENDING.remove(player.getUUID());
                // Preserve respawn point cleanly
                player.setRespawnPosition(level.dimension(), pending.bedPos(), player.getYRot(), false, true);
                StillHereSavedData data = StillHereSavedData.get(player.server);
                triggerEvent(player, pending.eventId(), pending.bedPos());
                data.markEventTriggered(pending.eventId(), level.getGameTime(), 3600);
                StillHereNetworking.syncState(player, data);
            }
        }

        // 2. Tick active multi-beat sleep horror tasks
        if (ACTIVE_TASKS.isEmpty()) return;
        Iterator<ActiveSleepTask> it = ACTIVE_TASKS.iterator();
        while (it.hasNext()) {
            ActiveSleepTask t = it.next();
            if (!t.playerId.equals(player.getUUID())) continue;
            t.ticks++;
            boolean done = switch (t.eventId) {
                case 139 -> tickStandingOverBed(level, player, t);
                case 140 -> tickCirclingTheHouse(level, player, t);
                case 142 -> tickDreamFlashCorridor(level, player, t);
                case 143 -> tickSomeoneElseInRoom(level, player, t);
                case 144 -> tickTheFalseDawn(level, player, t);
                default -> true;
            };
            if (done) it.remove();
        }
    }

    /** Entry point for both organic sleep triggers and /stillhere force <138..144>. */
    public static void triggerEvent(ServerPlayer player, int eventId, BlockPos explicitBedPos) {
        ServerLevel level = player.serverLevel();
        StillHereSavedData data = StillHereSavedData.get(player.server);
        BlockPos bedPos = explicitBedPos != null ? explicitBedPos : findNearestBedOrSelf(level, player);

        switch (eventId) {
            case 138 -> startTheWrongMorning(level, player, data, bedPos);
            case 139 -> startStandingOverBed(level, player, data, bedPos);
            case 140 -> startCirclingTheHouse(level, player, data, bedPos);
            case 141 -> startSleepwalkRelocation(level, player, data, bedPos);
            case 142 -> startDreamFlashCorridor(level, player, data, bedPos);
            case 143 -> startSomeoneElseInRoom(level, player, data, bedPos);
            case 144 -> startTheFalseDawn(level, player, data, bedPos);
            default -> {}
        }
    }

    private static BlockPos findNearestBedOrSelf(ServerLevel level, ServerPlayer player) {
        return SafePlacementHelper.findNearestBlock(level, player.blockPosition(), 16,
                st -> st.getBlock() instanceof BedBlock).orElse(player.blockPosition());
    }

    // =========================================================================
    // #138 — THE WRONG MORNING
    // =========================================================================
    private static void startTheWrongMorning(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);

        // Set time to bruised late dusk (~13000)
        long dayStart = (level.getDayTime() / 24000L) * 24000L;
        level.setDayTime(dayStart + 13000L);

        // Extinguish every bedroom torch within 10 blocks
        int extinguished = extinguishTorches(level, bedPos, 10, 24);
        if (extinguished > 0) {
            SoundDirector.playSfx(player, SoundEvents.FIRE_EXTINGUISH, 0.85f, 0.68f);
        }

        // Open front door wide!
        SafePlacementHelper.findNearestDoor(level, bedPos, 14).ifPresent(doorPos -> {
            BlockState st = level.getBlockState(doorPos);
            if (st.getBlock() instanceof DoorBlock door && !st.getValue(DoorBlock.OPEN)) {
                door.setOpen(null, level, st, doorPos, true);
                level.playSound(null, doorPos, SoundEvents.WOODEN_DOOR_OPEN, SoundSource.BLOCKS, 0.9f, 0.72f);
            }
        });

        // Spawn OUTLINE or BLANK_PLAYER watching from the yard outside (~20-32 blocks away)
        if (SafePlacementHelper.enforceEntityCap(level, player)) {
            Optional<BlockPos> yardSpot = SafePlacementHelper.findSafeDistantOutOfFov(player, 20, 34);
            BlockPos watchPos = yardSpot.orElseGet(() -> SafePlacementHelper.findSafeAhead(player, 24));
            Vec3 toPlayer = player.position().subtract(Vec3.atBottomCenterOf(watchPos));
            float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;

            if (RNG.nextBoolean()) {
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
                if (bp != null) {
                    bp.moveTo(watchPos.getX() + 0.5, watchPos.getY(), watchPos.getZ() + 0.5, yaw, 0.0F);
                    bp.setDistantOverworldStalker(true);
                    level.addFreshEntity(bp);
                }
            } else {
                OutlineEntity o = ModEntities.OUTLINE.get().create(level);
                if (o != null) {
                    o.moveTo(watchPos.getX() + 0.5, watchPos.getY(), watchPos.getZ() + 0.5, yaw, 0.0F);
                    o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                    o.setLifetimeTicks(20 * 18);
                    level.addFreshEntity(o);
                }
            }
        }

        SoundDirector.playSfx(player, ModSounds.SFX_VOID_HUM.get(), 0.72f, 0.75f);
        StillHereNetworking.sendViewport(player, "IT WASN'T MORNING WHEN YOU WOKE UP.", 0xDCE0EA, 0, 90, 1.8f);
        StillHereNetworking.sendFakeSubtitle(player, "Cold dusk wind drifts through the open front door", 0, 0, 1, 80);
        data.addJournalNote("Woke to bruised dusk with every bedroom torch dead and the front door wide open.");
        data.addTerror(12.0);
    }

    // =========================================================================
    // #139 — STANDING OVER THE BED (v1.6.0: Direct Mid-Sleep Jumpscare WHILE Lying in Bed!)
    // =========================================================================
    private static void startStandingOverBed(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        // Trigger the full-screen jumpscare + shriek RIGHT WHILE the player is still lying in bed (mid-sleep!),
        // then jolt them out of bed staring straight up at the leaning silhouette!
        String[] scareEntities = {"unseen", "seen", "blank_player", "null_chunk"};
        String chosenFace = scareEntities[RNG.nextInt(scareEntities.length)];
        StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", chosenFace, 18);
        SoundDirector.playJumpscareSignature(player, chosenFace);
        StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", chosenFace, 10);
        StillHereNetworking.sendClientUi(player, "CAMERA_LOOK_UP", "", 28);
        StillHereNetworking.syncStateWithTransient(player, data, 26, 2, 0.95f, 24, false, 0, 0, 0, false);
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 44, 0, false, false));

        if (player.isSleeping()) player.stopSleepInBed(true, true);

        UUID spawnedId = null;
        if (SafePlacementHelper.enforceEntityCap(level, player)) {
            BlockPos footSpot = SafePlacementHelper.findSafeAhead(player, 2);
            OutlineEntity watcher = ModEntities.OUTLINE.get().create(level);
            if (watcher != null) {
                Vec3 toPlayer = player.position().subtract(Vec3.atBottomCenterOf(footSpot));
                float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
                watcher.moveTo(footSpot.getX() + 0.5, footSpot.getY(), footSpot.getZ() + 0.5, yaw, 45.0F);
                watcher.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                watcher.setLifetimeTicks(30);
                level.addFreshEntity(watcher);
                spawnedId = watcher.getUUID();
            }
        }

        StillHereNetworking.sendFakeSubtitle(player, "Something snaps straight into your face over the bed", 0, 1, 0, 55);

        ACTIVE_TASKS.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == 139);
        ActiveSleepTask task = new ActiveSleepTask(player.getUUID(), 139, bedPos);
        task.entityUuid = spawnedId;
        ACTIVE_TASKS.add(task);
        data.addJournalNote("Jolted awake mid-sleep by a face leaning directly over the bed.");
        data.addTerror(18.0);
    }

    private static boolean tickStandingOverBed(ServerLevel level, ServerPlayer player, ActiveSleepTask t) {
        if (t.ticks == 24) {
            if (t.entityUuid != null) {
                var ent = level.getEntity(t.entityUuid);
                if (ent != null) {
                    level.sendParticles(ParticleTypes.ASH, ent.getX(), ent.getY() + 1.2, ent.getZ(), 22, 0.4, 0.8, 0.4, 0.03);
                    ent.discard();
                }
            }
            SoundDirector.playSfx(player, ModSounds.SFX_STATIC_SNAP.get(), 1.35f, 0.88f);
            SoundDirector.playSfx(player, ModSounds.SFX_BEHIND_EXHALE.get(), 1.15f, 0.75f);
            StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 8);
            StillHereNetworking.sendViewport(player, "IT WAS RIGHT OVER YOU.", 0xFFCCCC, 0, 65, 3.8f);
            return true;
        }
        return t.ticks > 28;
    }

    // =========================================================================
    // #140 — CIRCLING THE HOUSE
    // =========================================================================
    private static void startCirclingTheHouse(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);

        StillHereNetworking.sendViewport(player, "SOMETHING IS WALKING AROUND THE HOUSE.", 0xFFE2D8, 0, 120, 2.4f);
        StillHereNetworking.sendFakeSubtitle(player, "Heavy footsteps circle outside on the grass", 0, 0, 1, 90);

        ACTIVE_TASKS.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == 140);
        ActiveSleepTask task = new ActiveSleepTask(player.getUUID(), 140, bedPos);
        task.auxPos = SafePlacementHelper.findNearestGlass(level, bedPos, 12).orElse(bedPos.north(4));
        ACTIVE_TASKS.add(task);
        data.addJournalNote("Heavy steps circled all four walls before two slow taps hit the bedroom window.");
        data.addTerror(13.0);
    }

    private static boolean tickCirclingTheHouse(ServerLevel level, ServerPlayer player, ActiveSleepTask t) {
        // 8 footsteps panning a full 360° circle around all 4 exterior walls (ticks 8..92)
        if (t.ticks <= 96 && t.ticks % 12 == 8) {
            int stepIdx = t.ticks / 12; // 0..7
            double angle = (stepIdx / 8.0) * Math.PI * 2.0;
            double radius = 5.5;
            double sx = t.bedPos.getX() + 0.5 + Math.cos(angle) * radius;
            double sz = t.bedPos.getZ() + 0.5 + Math.sin(angle) * radius;
            double sy = t.bedPos.getY();
            level.playSound(null, sx, sy, sz, SoundEvents.GRASS_STEP, SoundSource.HOSTILE, 1.05f, 0.72f);
            level.playSound(null, sx, sy, sz, ModSounds.SFX_WRONG_FOOTSTEP.get(), SoundSource.HOSTILE, 0.72f, 0.85f);
        } else if (t.ticks == 112 || t.ticks == 132) {
            // Pause right outside bedroom window -> two slow deliberate taps on the glass!
            BlockPos glass = t.auxPos != null ? t.auxPos : t.bedPos.north(4);
            level.playSound(null, glass, ModSounds.SFX_WINDOW_TAP.get(), SoundSource.HOSTILE, 1.15f, 0.82f);
            level.sendParticles(ParticleTypes.ASH, glass.getX() + 0.5, glass.getY() + 0.5, glass.getZ() + 0.5, 6, 0.25, 0.25, 0.25, 0.01);
            if (t.ticks == 112) {
                StillHereNetworking.sendFakeSubtitle(player, "Two slow taps on the bedroom glass", 0, 0, 1, 55);
            }
            if (t.ticks == 132) return true;
        }
        return t.ticks > 136;
    }

    // =========================================================================
    // #141 — SLEEPWALK RELOCATION
    // =========================================================================
    private static void startSleepwalkRelocation(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);

        // Find dry solid ground 25-45 blocks outside shelter
        BlockPos relocated = null;
        for (int attempt = 0; attempt < 32; attempt++) {
            double angle = RNG.nextDouble() * Math.PI * 2.0;
            double dist = 25.0 + RNG.nextDouble() * 20.0;
            int tx = (int) Math.floor(bedPos.getX() + Math.cos(angle) * dist);
            int tz = (int) Math.floor(bedPos.getZ() + Math.sin(angle) * dist);
            BlockPos probe = new BlockPos(tx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz), tz);
            if (!level.isLoaded(probe)) continue;
            BlockPos safe = SafePlacementHelper.findSafeGround(level, probe, 5);
            if (SafePlacementHelper.isSafeStandPos(level, safe) && SafePlacementHelper.hasHeadroom(level, safe, 2)) {
                BlockState floor = level.getBlockState(safe.below());
                if (!floor.is(Blocks.WATER) && !floor.is(Blocks.LAVA) && !floor.is(Blocks.ICE)) {
                    relocated = safe;
                    break;
                }
            }
        }
        if (relocated == null) {
            relocated = SafePlacementHelper.findSafeAhead(player, 26);
        }

        // Face straight back toward the player's own shelter / bed!
        Vec3 backToCabin = Vec3.atCenterOf(bedPos).subtract(Vec3.atBottomCenterOf(relocated));
        float yawBack = (float) (Math.atan2(backToCabin.z, backToCabin.x) * (180.0 / Math.PI)) - 90.0F;
        player.teleportTo(level, relocated.getX() + 0.5, relocated.getY(), relocated.getZ() + 0.5, yawBack, 0.0F);

        // Thick eerie fog
        StillHereNetworking.sendClientUi(player, "FOG_SLEEP_WALK", "", 20 * 10);

        // Lone figure standing inside doorway looking back out at player before vanishing
        if (SafePlacementHelper.enforceEntityCap(level, player)) {
            BlockPos doorway = SafePlacementHelper.findNearestDoor(level, bedPos, 12).orElse(bedPos);
            BlockPos stand = SafePlacementHelper.findSafeGround(level, doorway, 3);
            OutlineEntity figure = ModEntities.OUTLINE.get().create(level);
            if (figure != null) {
                figure.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, yawBack + 180.0F, 0.0F);
                figure.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                figure.setLifetimeTicks(85);
                level.addFreshEntity(figure);
            }
        }

        SoundDirector.playSfx(player, ModSounds.SFX_VOID_HUM.get(), 0.7f, 0.8f);
        StillHereNetworking.sendViewport(player, "YOU DON'T REMEMBER WALKING OUTSIDE.", 0xDDE4EE, 0, 95, 1.8f);
        StillHereNetworking.sendFakeSubtitle(player, "Someone stands inside your doorway watching you", 0, 0, 1, 85);
        data.addJournalNote("Woke up standing in thick fog outside, watching a figure in my own doorway.");
        data.addTerror(13.0);
    }

    // =========================================================================
    // #142 — DREAM-FLASH CORRIDOR (5-7s Non-Lethal Nightmare Flash -> Morning Bed!)
    // =========================================================================
    private static void startDreamFlashCorridor(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);

        ServerLevel hallDim = player.server.getLevel(ExtendedRealmsController.NARROW_HALL_DIM);
        if (hallDim == null) {
            // Safe fallback if custom dim unavailable
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
            SoundDirector.playJumpscareSignature(player, "null_chunk");
            StillHereNetworking.sendViewport(player, "YOU WOKE UP GASPING.", 0xFFDDDD, 0, 70, 3.0f);
            return;
        }

        // Save exact return coordinates so wake-up puts the player cleanly back beside their bed
        String origDim = level.dimension().location().toString();
        var prof = data.getProfile(player);
        prof.setTeleportReturn(origDim, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        data.setWhiteoutReturn(origDim, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        data.setActiveTeleportKind("dream_corridor");
        data.setDirty();

        // Build compact flickering bleeding-cobble nightmare corridor at x=40..41, y=10, z=0..28 (separate from #119 at x=0!)
        int bx = 40;
        int by = 10;
        for (var e : hallDim.getEntitiesOfClass(NullChunkEntity.class, new AABB(bx - 4, by - 2, -2, bx + 6, by + 6, 32))) {
            e.discard();
        }
        for (int z = -1; z <= 28; z++) {
            for (int x = bx - 1; x <= bx + 2; x++) {
                for (int y = by - 1; y <= by + 3; y++) {
                    boolean shell = x == bx - 1 || x == bx + 2 || y == by - 1 || y == by + 3 || z == -1 || z == 28;
                    if (shell) {
                        BlockState st = (y == by - 1 || (z % 4 == 0 && y == by + 1))
                                ? ModBlocks.BLEEDING_COBBLE.get().defaultBlockState()
                                : Blocks.GRAY_CONCRETE.defaultBlockState();
                        hallDim.setBlock(new BlockPos(x, y, z), st, 3);
                    } else {
                        hallDim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            if (z >= 0 && z <= 27) {
                hallDim.setBlock(new BlockPos(bx, by + 2, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
                hallDim.setBlock(new BlockPos(bx + 1, by + 2, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
            }
            if (z >= 3 && z <= 25 && z % 6 == 3) {
                hallDim.setBlock(new BlockPos(bx, by + 3, z), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
                hallDim.setBlock(new BlockPos(bx, by + 2, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }

        DimensionTransition tr = new DimensionTransition(
                hallDim, new Vec3(bx + 1.0, by, 2.5), Vec3.ZERO, 0.0F, 0.0F, DimensionTransition.DO_NOTHING);
        ServerPlayer moved = (ServerPlayer) player.changeDimension(tr);
        if (moved == null) moved = player;

        // Spawn rushing nightmare figure at the far end (z=25)
        UUID rusherId = null;
        NullChunkEntity rusher = ModEntities.NULL_CHUNK.get().create(hallDim);
        if (rusher != null) {
            rusher.moveTo(bx + 1.0, by, 25.0, 180.0F, 0.0F);
            rusher.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
            rusher.setLifetimeTicks(150);
            hallDim.addFreshEntity(rusher);
            rusherId = rusher.getUUID();
        }

        SoundDirector.playSfx(moved, ModSounds.SFX_LAMP_POP.get(), 1.15f, 0.85f);
        StillHereNetworking.sendViewport(moved, "WAKE UP.", 0xFFBBBB, 0, 50, 3.5f);

        final UUID movedId = moved.getUUID();
        ACTIVE_TASKS.removeIf(t -> t.playerId.equals(movedId) && t.eventId == 142);
        ActiveSleepTask task = new ActiveSleepTask(movedId, 142, bedPos);
        task.entityUuid = rusherId;
        task.startX = bx + 1.0;
        task.startY = by;
        task.startZ = 25.0;
        ACTIVE_TASKS.add(task);
        data.addJournalNote("Dreamed of a flickering bleeding-cobble hall before jolting awake at morning.");
        data.addTerror(14.0);
    }

    private static boolean tickDreamFlashCorridor(ServerLevel level, ServerPlayer player, ActiveSleepTask t) {
        if (!level.dimension().equals(ExtendedRealmsController.NARROW_HALL_DIM)) {
            return true;
        }
        // Rush figure smoothly from far end toward player over ~5.5 seconds
        var ent = t.entityUuid != null ? level.getEntity(t.entityUuid) : null;
        if (ent != null) {
            Vec3 toP = player.position().subtract(ent.position());
            double dist = toP.length();
            if (dist > 1.8) {
                Vec3 step = toP.normalize().scale(0.24);
                ent.setPos(ent.getX() + step.x, ent.getY(), ent.getZ() + step.z);
            }
            if (t.ticks % 12 == 0) {
                level.playSound(null, ent.blockPosition(), ModSounds.SFX_SPRINT_STEPS.get(), SoundSource.HOSTILE, 0.95f, 0.92f);
            }
            if (dist <= 2.4 || t.ticks >= 115) {
                ent.discard();
                finishDreamFlashWakeup(player);
                return true;
            }
        } else if (t.ticks >= 115) {
            finishDreamFlashWakeup(player);
            return true;
        }
        return false;
    }

    private static void finishDreamFlashWakeup(ServerPlayer player) {
        // Strictly NON-LETHAL jolt awake back in Overworld at morning with ringing ears + 1.5s darkness!
        DimensionEventController.returnToOrigin(player, false);
        ServerLevel overworld = player.server.getLevel(Level.OVERWORLD);
        if (overworld != null) {
            long nextDay = ((overworld.getDayTime() / 24000L) + 1L) * 24000L + 1000L;
            overworld.setDayTime(nextDay);
        }
        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 32, 0, false, false)); // ~1.5s darkness
        StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", "null_chunk", 16);
        SoundDirector.playJumpscareSignature(player, "null_chunk");
        StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 8);
        StillHereNetworking.sendViewport(player, "YOU JOLTED AWAKE IN YOUR OWN BED.", 0xE6ECF2, 0, 75, 2.2f);
    }

    // =========================================================================
    // #143 — SOMEONE ELSE IN THE ROOM
    // =========================================================================
    private static void startSomeoneElseInRoom(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        BlockPos chestPos = SafePlacementHelper.findNearestBlock(level, bedPos, 10,
                st -> st.getBlock() instanceof ChestBlock).orElse(bedPos.east(3));
        level.playSound(null, chestPos, ModSounds.SFX_UPSTAIRS_CHEST.get(), SoundSource.HOSTILE, 0.95f, 0.94f);
        StillHereNetworking.sendFakeSubtitle(player, "A bedroom chest creaks open and shuts", 0, 0, 1, 55);

        ACTIVE_TASKS.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == 143);
        ActiveSleepTask task = new ActiveSleepTask(player.getUUID(), 143, bedPos);
        ACTIVE_TASKS.add(task);
        data.addJournalNote("Heard a bedroom chest open and close beside my bed while my eyes were shut.");
        data.addTerror(12.0);
    }

    private static boolean tickSomeoneElseInRoom(ServerLevel level, ServerPlayer player, ActiveSleepTask t) {
        if (t.ticks == 28) {
            SoundDirector.playBinauralBehind(player, ModSounds.SFX_BEHIND_EXHALE.get(), 0.95f, 0.85f, -1.2, 0.8);
            StillHereNetworking.sendViewport(player, "don't close your eyes yet", 0xE2D8E6, 0, 75, 1.6f);
            StillHereNetworking.sendFakeSubtitle(player, "Whisper (beside your pillow): don't close your eyes yet", -1, 0, 0, 65);
        } else if (t.ticks == 48) {
            // Mid-sleep pillow jumpscare before jolting awake!
            if (RNG.nextBoolean()) {
                StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", "blank_player", 15);
                SoundDirector.playJumpscareSignature(player, "blank_player");
                StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 8);
            }
            if (player.isSleeping()) player.stopSleepInBed(true, true);
            rearrangeOneBedroomBlock(level, t.bedPos);
            return true;
        }
        return t.ticks > 52;
    }

    private static void rearrangeOneBedroomBlock(ServerLevel level, BlockPos bedPos) {
        // 1. Subtly rotate a furnace / smoker / blast furnace by 90 degrees (non-destructive!)
        Optional<BlockPos> utility = SafePlacementHelper.findNearestBlock(level, bedPos, 8,
                st -> st.getBlock() instanceof FurnaceBlock
                        || st.is(Blocks.SMOKER) || st.is(Blocks.BLAST_FURNACE));
        if (utility.isPresent()) {
            BlockPos pos = utility.get();
            BlockState st = level.getBlockState(pos);
            if (st.hasProperty(HorizontalDirectionalBlock.FACING)) {
                Direction next = st.getValue(HorizontalDirectionalBlock.FACING).getClockWise();
                level.setBlock(pos, st.setValue(HorizontalDirectionalBlock.FACING, next), 3);
                level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.01);
                return;
            }
        }
        // 2. Otherwise subtly clear a single potted flower cleanly
        Optional<BlockPos> pot = SafePlacementHelper.findNearestBlock(level, bedPos, 8,
                st -> st.getBlock() instanceof FlowerPotBlock && !st.is(Blocks.FLOWER_POT));
        pot.ifPresent(pos -> level.setBlock(pos, Blocks.FLOWER_POT.defaultBlockState(), 3));
    }

    // =========================================================================
    // #144 — THE FALSE DAWN
    // =========================================================================
    private static void startTheFalseDawn(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos bedPos) {
        if (player.isSleeping()) player.stopSleepInBed(true, true);

        // Bright cheerful morning sunlight + warm birdsong chime
        long dayStart = (level.getDayTime() / 24000L) * 24000L;
        level.setDayTime(dayStart + 1000L);
        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.85f, 1.05f);
        StillHereNetworking.sendFakeSubtitle(player, "Warm morning sunlight & distant birdsong", 0, 1, 0, 70);

        ACTIVE_TASKS.removeIf(t -> t.playerId.equals(player.getUUID()) && t.eventId == 144);
        ActiveSleepTask task = new ActiveSleepTask(player.getUUID(), 144, bedPos);
        ACTIVE_TASKS.add(task);
        data.addJournalNote("Morning sunlight snapped straight back to midnight four seconds after waking.");
        data.addTerror(16.0);
    }

    private static boolean tickTheFalseDawn(ServerLevel level, ServerPlayer player, ActiveSleepTask t) {
        if (t.ticks == 80) { // Exact 4 seconds after waking!
            long dayStart = (level.getDayTime() / 24000L) * 24000L;
            level.setDayTime(dayStart + 18000L); // Violently snap to pitch-black midnight!

            SoundDirector.playSfx(player, ModSounds.SFX_BREAKER_POP.get(), 1.45f, 0.92f);
            SoundDirector.playSfx(player, ModSounds.SFX_FUSE_POP.get(), 1.2f, 0.78f);
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false));
            StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 9);
            extinguishTorches(level, t.bedPos, 8, 6);

            // Spawn UNSEEN outside bedroom window (or outside in the dark facing in)
            if (SafePlacementHelper.enforceEntityCap(level, player)) {
                Optional<BlockPos> glassOpt = SafePlacementHelper.findNearestGlass(level, t.bedPos, 12);
                BlockPos unseenPos;
                if (glassOpt.isPresent()) {
                    BlockPos glass = glassOpt.get();
                    Vec3 away = Vec3.atCenterOf(glass).subtract(player.position()).multiply(1, 0, 1);
                    if (away.lengthSqr() < 0.01) away = new Vec3(0, 0, 1);
                    else away = away.normalize();
                    unseenPos = SafePlacementHelper.findSafeGround(level, BlockPos.containing(
                            glass.getX() + 0.5 + away.x * 3.5, glass.getY() - 1, glass.getZ() + 0.5 + away.z * 3.5), 4);
                } else {
                    unseenPos = SafePlacementHelper.findSafeAhead(player, 18);
                }
                UnseenEntity unseen = ModEntities.UNSEEN.get().create(level);
                if (unseen != null) {
                    Vec3 toP = player.position().subtract(Vec3.atBottomCenterOf(unseenPos));
                    float yaw = (float) (Math.atan2(toP.z, toP.x) * (180.0 / Math.PI)) - 90.0F;
                    unseen.moveTo(unseenPos.getX() + 0.5, unseenPos.getY(), unseenPos.getZ() + 0.5, yaw, 0.0F);
                    level.addFreshEntity(unseen);
                }
            }

            StillHereNetworking.sendViewport(player, "MORNING WASN'T REAL.", 0xFFBBBB, 0, 80, 3.6f);
            StillHereNetworking.sendFakeSubtitle(player, "Breaker snaps — midnight returns outside the window", 0, 0, 1, 75);
            return true;
        }
        return t.ticks > 85;
    }

    private static int extinguishTorches(ServerLevel level, BlockPos center, int radius, int maxCount) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-radius, -3, -radius), center.offset(radius, 4, radius))) {
            if (count >= maxCount) break;
            BlockState st = level.getBlockState(pos);
            if (st.is(Blocks.TORCH) || st.is(Blocks.WALL_TORCH) || st.is(Blocks.SOUL_TORCH) || st.is(Blocks.SOUL_WALL_TORCH)) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.2, 0.2, 0.2, 0.015);
                count++;
            }
        }
        return count;
    }
}
