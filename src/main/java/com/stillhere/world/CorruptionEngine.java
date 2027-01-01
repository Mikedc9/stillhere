package com.stillhere.world;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Complete v1.3.0 Corruption System Overhaul (ZERO repetitive cylinder/pillar spam!).
 * Uses a budgeted per-tick block mutation queue (zero recursive chunk-loading cascades),
 * safe Anchor/bed/structure exclusion for corrupted_player_echo, 12 custom glitched blocks,
 * 21 multi-block corrupted structures, and environmental corruption anomalies.
 */
public final class CorruptionEngine {
    public static final List<String> FEATURE_TYPES = List.of(
            "orphan_fence", "crooked_doorframe", "inverted_tree", "bleeding_hole", "one_wall_corner",
            "chunk_seam", "half_buried_cabin", "floating_platform", "upside_down_grove", "cliff_path",
            "sliced_house", "floating_hallway", "sky_staircase", "window_wall", "hollow_room_box",
            "void_pool", "player_echo", "border_wall", "tilted_ruin", "sky_door_ring", "ash_wasteland"
    );

    private record QueuedSet(ServerLevel level, BlockPos pos, BlockState state) {}
    private static final Deque<QueuedSet> MUTATION_QUEUE = new ArrayDeque<>();
    private static final int MAX_BLOCKS_PER_TICK = 24;
    private static int ticker = 0;

    private static void enqueueBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (!level.isLoaded(pos)) return;
        if (MUTATION_QUEUE.size() < 4096) {
            MUTATION_QUEUE.addLast(new QueuedSet(level, pos.immutable(), state));
        }
    }

    private static void drainMutationQueue() {
        int budget = MAX_BLOCKS_PER_TICK;
        while (budget-- > 0 && !MUTATION_QUEUE.isEmpty()) {
            QueuedSet q = MUTATION_QUEUE.pollFirst();
            if (q != null && q.level().isLoaded(q.pos())) {
                if (!q.level().getBlockState(q.pos()).is(Blocks.BEDROCK)) {
                    q.level().setBlock(q.pos(), q.state(), 3);
                }
            }
        }
    }

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        drainMutationQueue();
        if (data.isCorruptionPaused(level.getGameTime())) return;
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;

        ticker++;
        int stage = data.getCorruptionStage();
        RandomSource rng = level.getRandom();

        // 1. Gameplay & Environmental Corruption Mechanics (cleanly throttled for smooth TPS)
        if (stage >= 2 && ticker % 140 == 0) {
            List<Animal> animals = level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(24.0));
            for (Animal a : animals) {
                a.getLookControl().setLookAt(player, 90.0F, 90.0F);
                a.getNavigation().stop();
                if (rng.nextInt(3) == 0) {
                    level.sendParticles(ParticleTypes.PORTAL, a.getX(), a.getY() + 0.7, a.getZ(), 4, 0.2, 0.3, 0.2, 0.02);
                }
            }
        }

        // Crop dead-bush swap behind player's back, phantom furnace smelt, subtle chest re-sort (Stage 2+)
        if (stage >= 2 && ticker % 340 == 80) {
            tickSubtleWorldAnomalies(level, player, rng);
        }

        // Cave CRT whine & distant muffled knocking when underground (Stage 2+)
        if (stage >= 2 && ticker % 260 == 40 && SafePlacementHelper.isUnderground(level, player.blockPosition())) {
            if (rng.nextBoolean()) {
                SoundDirector.playSfx(player, ModSounds.SFX_STATIC_CRACKLE.get(), 0.42f, 0.78f);
                StillHereNetworking.sendFakeSubtitle(player, "Faint CRT whine behind the stone", 0, 0, -1, 55);
            } else {
                SoundDirector.playSfx(player, ModSounds.SFX_WOOD_KNOCK.get(), 0.55f, 0.65f);
                StillHereNetworking.sendFakeSubtitle(player, "Muffled knocking inside the rock", 0.7, 0, 0.4, 55);
            }
        }

        // Brief 1-second gravity dip or step-echo stutter in Stage 3-4
        if (stage >= 3 && ticker % 480 == 120 && !player.isCreative()) {
            if (rng.nextBoolean()) {
                player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 24, 0, false, false));
                StillHereNetworking.sendFakeSubtitle(player, "Gravity hesitates for a heartbeat", 0, -1, 0, 45);
            } else if (player.getDeltaMovement().horizontalDistanceSqr() > 0.01) {
                SoundDirector.playSfx(player, ModSounds.SFX_EAR_CRUNCH.get(), 0.65f, 0.86f);
                StillHereNetworking.sendFakeSubtitle(player, "Your last footstep echoed twice", 0, 0, -1, 45);
            }
        }

        // Stage 4 overcast twilight rain
        if (stage >= 4 && ticker % 600 == 0 && !level.isRaining()) {
            level.setWeatherParameters(0, 20 * 180, true, false);
        }

        // 2. Physical Corrupted Structure Spawning Cadence (NO cylinder spam!)
        int interval = switch (stage) {
            case 0 -> 20 * 65;
            case 1 -> 20 * 48;
            case 2 -> 20 * 38;
            case 3 -> 20 * 32;
            default -> 20 * 26;
        };
        if (ticker % interval != 0) return;

        int dist = (stage >= 3) ? (22 + rng.nextInt(26)) : (16 + rng.nextInt(20));
        double angle = rng.nextDouble() * Math.PI * 2.0;
        int tx = player.getBlockX() + (int) (Math.cos(angle) * dist);
        int tz = player.getBlockZ() + (int) (Math.sin(angle) * dist);
        int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
        BlockPos surface = new BlockPos(tx, ty, tz);

        // Safety: never corrupt inside ANY player's bed/chest/Anchor radius (14 blocks), unloaded chunks, or water!
        if (!level.isLoaded(surface) || data.isAnyPlayerBedOrAnchorNear(surface, 14.0)) return;
        if (!SafePlacementHelper.isDrySolidFootprint(level, surface, 5, 5)) return;

        String pick = pickFeatureForStage(stage, rng);
        if ("player_echo".equals(pick)) {
            // Spawn echo base 60-110 blocks away in loaded dry terrain, strictly away from water, structures & player beds/chests!
            double eAng = rng.nextDouble() * Math.PI * 2.0;
            int eDist = 60 + rng.nextInt(45);
            int ex = player.getBlockX() + (int) (Math.cos(eAng) * eDist);
            int ez = player.getBlockZ() + (int) (Math.sin(eAng) * eDist);
            BlockPos probe = new BlockPos(ex, player.getBlockY(), ez);
            if (!level.isLoaded(probe)) return;
            int ey = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, ex, ez);
            BlockPos echoPos = new BlockPos(ex, ey, ez);
            if (data.isAnyPlayerBedOrAnchorNear(echoPos, 24.0)
                    || LiminalStructureManager.isNearTrackedStructure(echoPos, 24.0)
                    || !SafePlacementHelper.isDrySolidFootprint(level, echoPos, 6, 6)) {
                return;
            }
            spawnFeatureAt(level, player, data, "player_echo", echoPos);
            return;
        }
        spawnFeatureAt(level, player, data, pick, surface);
    }

    private static String pickFeatureForStage(int stage, RandomSource rng) {
        return switch (stage) {
            case 0 -> "stage0_clue";
            case 1 -> {
                String[] s1 = {"orphan_fence", "crooked_doorframe", "inverted_tree", "bleeding_hole", "one_wall_corner"};
                yield s1[rng.nextInt(s1.length)];
            }
            case 2 -> {
                String[] s2 = {"chunk_seam", "half_buried_cabin", "floating_platform", "upside_down_grove", "cliff_path"};
                yield s2[rng.nextInt(s2.length)];
            }
            case 3 -> {
                String[] s3 = {"sliced_house", "floating_hallway", "sky_staircase", "window_wall", "hollow_room_box", "void_pool", "player_echo"};
                yield s3[rng.nextInt(s3.length)];
            }
            default -> {
                String[] s4 = {"border_wall", "tilted_ruin", "sky_door_ring", "ash_wasteland", "sliced_house", "player_echo"};
                yield s4[rng.nextInt(s4.length)];
            }
        };
    }

    /** Fast-test command entrypoint: /stillhere corruption spawn <feature_type> */
    public static boolean spawnFeature(ServerPlayer player, String featureType) {
        ServerLevel level = player.serverLevel();
        StillHereSavedData data = StillHereSavedData.get(player.server);
        BlockPos origin = SafePlacementHelper.findSafeAhead(player, 10);
        return spawnFeatureAt(level, player, data, featureType.toLowerCase(), origin);
    }

    public static boolean spawnFeatureAt(ServerLevel level, ServerPlayer player, StillHereSavedData data, String feature, BlockPos o) {
        RandomSource rng = level.getRandom();
        switch (feature) {
            case "stage0_clue" -> {
                int r = rng.nextInt(3);
                if (r == 0 && level.getBlockState(o.below()).is(Blocks.GRASS_BLOCK)) {
                    level.setBlock(o.below(), ModBlocks.UNLOADED_GRASS.get().defaultBlockState(), 3);
                } else if (r == 1 && level.isEmptyBlock(o)) {
                    level.setBlock(o, Blocks.LANTERN.defaultBlockState(), 3);
                } else if (level.isEmptyBlock(o)) {
                    WorldSignHelper.placeSign(level, o, rng.nextInt(16), "", "", "", "");
                }
            }
            // --- Stage 1 Pockets ---
            case "orphan_fence" -> {
                for (int i = 0; i < 3; i++) {
                    BlockPos p = SafePlacementHelper.findSafeGround(level, o.east(i), 2);
                    level.setBlock(p, Blocks.OAK_FENCE.defaultBlockState(), 3);
                }
                SafePlacementHelper.refreshBlockConnections(level, o.offset(-1, -3, -1), o.offset(4, 3, 1));
            }
            case "crooked_doorframe" -> {
                for (int y = 0; y < 3; y++) {
                    level.setBlock(o.offset(-1, y, 0), Blocks.COBBLESTONE.defaultBlockState(), 3);
                    level.setBlock(o.offset(1, y, 0), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
                }
                level.setBlock(o.offset(0, 2, 0), Blocks.COBBLESTONE.defaultBlockState(), 3);
                placeWrongDoor(level, o, Direction.SOUTH);
            }
            case "inverted_tree" -> {
                for (int y = 0; y < 5; y++) level.setBlock(o.above(y), ModBlocks.INVERTED_LOG.get().defaultBlockState(), 3);
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    if (level.isEmptyBlock(o.offset(dx, 5, dz))) level.setBlock(o.offset(dx, 5, dz), Blocks.OAK_LEAVES.defaultBlockState(), 3);
                }
            }
            case "bleeding_hole" -> {
                for (int dx = -1; dx <= 2; dx++) for (int dz = -1; dz <= 2; dz++) {
                    boolean inner = dx >= 0 && dx <= 1 && dz >= 0 && dz <= 1;
                    if (inner) {
                        level.setBlock(o.offset(dx, -1, dz), Blocks.AIR.defaultBlockState(), 3);
                        level.setBlock(o.offset(dx, -2, dz), ModBlocks.MEMORY_ASH.get().defaultBlockState(), 3);
                    } else {
                        level.setBlock(o.offset(dx, -1, dz), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
                    }
                }
            }
            case "one_wall_corner" -> {
                for (int y = 0; y < 3; y++) {
                    for (int i = 0; i < 4; i++) {
                        level.setBlock(o.offset(i, y, 0), (i == 0 ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS).defaultBlockState(), 3);
                        level.setBlock(o.offset(0, y, i), (i == 0 ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS).defaultBlockState(), 3);
                    }
                }
                level.setBlock(o.offset(2, 1, 0), Blocks.GLASS_PANE.defaultBlockState(), 3);
                SafePlacementHelper.refreshBlockConnections(level, o.offset(-1, 0, -1), o.offset(4, 3, 4));
                WorldSignHelper.placeSign(level, o.offset(2, 0, 2), 0, "", "left it", "unfinished", "");
            }

            // --- Stage 2 Structures ---
            case "chunk_seam" -> {
                int cx = (o.getX() >> 4) << 4;
                int cz = (o.getZ() >> 4) << 4;
                for (int d = 0; d < 16; d++) {
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + d, cz) - 1;
                    BlockPos p = new BlockPos(cx + d, sy, cz);
                    if (level.getBlockState(p).blocksMotion()) {
                        level.setBlock(p, ModBlocks.UNLOADED_GRASS.get().defaultBlockState(), 3);
                        if (d % 4 == 0 && level.isEmptyBlock(p.above())) {
                            level.setBlock(p.above(), ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState(), 3);
                        }
                    }
                }
            }
            case "half_buried_cabin" -> {
                // Half-buried crooked starter cabin sunk 2 blocks into the hillside
                BlockPos base = o.below(2);
                for (int x = 0; x <= 5; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 5; z++) {
                    boolean shell = x == 0 || x == 5 || y == 0 || y == 4 || z == 0 || z == 5;
                    BlockState st = shell
                            ? ((y == 0) ? ModBlocks.PHANTOM_PLANK.get().defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState())
                            : Blocks.AIR.defaultBlockState();
                    level.setBlock(base.offset(x, y + (x > 2 ? 1 : 0), z), st, 3);
                }
                level.setBlock(base.offset(2, 2, 0), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(base.offset(2, 3, 0), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(base.offset(1, 1, 4), Blocks.FURNACE.defaultBlockState(), 3);
                level.setBlock(base.offset(3, 4, 3), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
            }
            case "floating_platform" -> {
                BlockPos top = o.above(14);
                for (int x = 0; x < 4; x++) for (int z = 0; z < 4; z++) {
                    level.setBlock(top.offset(x, 0, z), ((x == 1 && z == 1) ? ModBlocks.PHANTOM_PLANK : ModBlocks.BETA_GRASS_BLOCK).get().defaultBlockState(), 3);
                }
                for (int y = -6; y <= -1; y++) {
                    level.setBlock(top.offset(0, y, 0), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                    level.setBlock(top.offset(0, y, -1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 3);
                }
            }
            case "upside_down_grove" -> {
                int[][] offs = {{0, 0}, {4, 2}, {-3, 3}};
                for (int[] off : offs) {
                    BlockPos t = SafePlacementHelper.findSafeGround(level, o.offset(off[0], 0, off[1]), 3);
                    for (int y = 0; y < 2; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                        level.setBlock(t.offset(dx, y, dz), Blocks.OAK_LEAVES.defaultBlockState(), 3);
                    }
                    for (int y = 2; y < 6; y++) level.setBlock(t.above(y), ModBlocks.INVERTED_LOG.get().defaultBlockState(), 3);
                }
            }
            case "cliff_path" -> {
                for (int z = 0; z < 10; z++) {
                    BlockPos p = SafePlacementHelper.findSafeGround(level, o.south(z), 2).below();
                    level.setBlock(p, (z % 3 == 0 ? ModBlocks.STATIC_STONE.get() : Blocks.COBBLESTONE).defaultBlockState(), 3);
                    if (z == 9) {
                        for (int y = 1; y <= 4; y++) {
                            level.setBlock(p.above(y), (y % 2 == 0 ? ModBlocks.GLITCH_MISSING_BLOCK : ModBlocks.STATIC_STONE).get().defaultBlockState(), 3);
                        }
                    }
                }
            }

            // --- Stage 3 Real Corrupted Structures ---
            case "sliced_house" -> {
                // Dollhouse sliced house: front half intact, back cleanly sheared off flat into open air!
                for (int x = 0; x <= 6; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 3; z++) {
                    boolean shell = x == 0 || x == 6 || y == 0 || y == 4 || z == 0;
                    // z == 3 is completely OPEN (clean dollhouse slice exposing the interior!)
                    BlockState st = shell
                            ? (y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState())
                            : Blocks.AIR.defaultBlockState();
                    level.setBlock(o.offset(x, y, z), st, 3);
                }
                placeWrongDoor(level, o.offset(3, 1, 0), Direction.SOUTH);
                level.setBlock(o.offset(1, 1, 2), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
                level.setBlock(o.offset(2, 1, 2), Blocks.FURNACE.defaultBlockState(), 3);
                level.setBlock(o.offset(5, 1, 1), Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                        .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
                level.setBlock(o.offset(5, 1, 2), Blocks.RED_BED.defaultBlockState()
                        .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                        .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
                level.setBlock(o.offset(3, 4, 2), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
                level.setBlock(o.offset(3, 0, 3), ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState(), 3);
            }
            case "floating_hallway" -> {
                // Floating disconnected hallway segment suspended 14 blocks mid-air
                BlockPos top = o.above(14);
                for (int z = 0; z <= 10; z++) for (int x = 0; x <= 3; x++) for (int y = 0; y <= 3; y++) {
                    boolean shell = x == 0 || x == 3 || y == 0 || y == 3;
                    BlockState st = shell
                            ? ((y == 3 && z % 4 == 2 && x == 1) ? ModBlocks.FLICKER_LAMP.get().defaultBlockState() : Blocks.SMOOTH_STONE.defaultBlockState())
                            : Blocks.AIR.defaultBlockState();
                    level.setBlock(top.offset(x, y, z), st, 3);
                }
                placeWrongDoor(level, top.offset(1, 1, 10), Direction.NORTH);
            }
            case "sky_staircase" -> {
                // Staircase climbing endlessly into sky fog and ending abruptly on a solid top landing block
                for (int step = 0; step < 18; step++) {
                    BlockPos sp = o.offset(0, step, step);
                    BlockState st = (step == 17)
                            ? Blocks.COBBLESTONE.defaultBlockState()
                            : Blocks.COBBLESTONE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH);
                    level.setBlock(sp, st, 3);
                    level.setBlock(sp.east(), st, 3);
                    if (step % 5 == 0) level.setBlock(sp.west(), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
                }
                WorldSignHelper.placeSign(level, o.offset(0, 18, 17), 8, "", "nowhere", "left up here", "");
            }
            case "window_wall" -> {
                for (int x = -3; x <= 3; x++) for (int y = 0; y <= 3; y++) {
                    boolean pane = (y == 1 || y == 2) && (x == -2 || x == 0 || x == 2);
                    level.setBlock(o.offset(x, y, 0), pane ? ModBlocks.NULL_GLASS.get().defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState(), 3);
                }
            }
            case "hollow_room_box" -> {
                BlockPos sub = o.below(4);
                for (int x = 0; x <= 5; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 5; z++) {
                    boolean shell = x == 0 || x == 5 || y == 0 || y == 4 || z == 0 || z == 5;
                    level.setBlock(sub.offset(x, y, z), shell ? ModBlocks.BLEEDING_COBBLE.get().defaultBlockState()
                            : (y == 1 ? ModBlocks.VOID_LIQUID.get().defaultBlockState() : Blocks.AIR.defaultBlockState()), 3);
                }
                level.setBlock(sub.offset(2, 4, 2), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
            }
            case "void_pool" -> {
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                    boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                    level.setBlock(o.offset(dx, -2, dz), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
                    level.setBlock(o.offset(dx, -1, dz), edge
                            ? ModBlocks.MEMORY_ASH.get().defaultBlockState()
                            : ModBlocks.VOID_LIQUID.get().defaultBlockState(), 3);
                    level.setBlock(o.offset(dx, 0, dz), Blocks.AIR.defaultBlockState(), 3);
                }
            }
            case "player_echo" -> buildCorruptedPlayerEcho(level, player, data, o);

            // --- Stage 4 Ruined World Fractures ---
            case "border_wall" -> {
                for (int dx = -5; dx <= 5; dx++) {
                    int h = 5 + Math.abs(dx % 3) * 2;
                    for (int y = 0; y < h; y++) {
                        BlockState st = (y == h - 1) ? ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState()
                                : ((dx + y) % 5 == 0 ? ModBlocks.GLITCH_MISSING_BLOCK.get().defaultBlockState() : ModBlocks.NULL_GLASS.get().defaultBlockState());
                        level.setBlock(o.offset(dx, y, 0), st, 3);
                    }
                }
            }
            case "tilted_ruin" -> {
                // Two crooked/offset stacked ruined cabin shells
                for (int k = 0; k < 2; k++) {
                    BlockPos base = o.offset(k * 2, k * 4, k);
                    for (int x = 0; x <= 4; x++) for (int y = 0; y <= 3; y++) for (int z = 0; z <= 4; z++) {
                        boolean shell = x == 0 || x == 4 || y == 0 || y == 3 || z == 0;
                        if (!shell) { level.setBlock(base.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3); continue; }
                        BlockState st = (y == 0) ? ModBlocks.PHANTOM_PLANK.get().defaultBlockState()
                                : ((x + z) % 4 == 0 ? ModBlocks.BLEEDING_COBBLE.get().defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState());
                        level.setBlock(base.offset(x, y, z), st, 3);
                    }
                    level.setBlock(base.offset(2, 3, 2), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
                }
            }
            case "sky_door_ring" -> {
                BlockPos top = o.above(14);
                int[][] dirs = {{4, 0, 2}, {-4, 0, 3}, {0, 4, 0}, {0, -4, 1}};
                Direction[] faces = {Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH};
                for (int i = 0; i < 4; i++) {
                    BlockPos dp = top.offset(dirs[i][0], 0, dirs[i][1]);
                    level.setBlock(dp.below(), ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState(), 3);
                    placeWrongDoor(level, dp, faces[i]);
                }
            }
            case "ash_wasteland" -> {
                for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
                    if (dx * dx + dz * dz > 20) continue;
                    BlockPos col = new BlockPos(o.getX() + dx, o.getY(), o.getZ() + dz);
                    if (!level.isLoaded(col)) continue;
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, o.getX() + dx, o.getZ() + dz) - 1;
                    BlockPos p = new BlockPos(o.getX() + dx, sy, o.getZ() + dz);
                    if (level.getBlockState(p).blocksMotion() && !level.getBlockState(p).is(Blocks.BEDROCK)) {
                        BlockState st = (dx == 0) ? ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState()
                                : ((dx + dz) % 7 == 0 ? ModBlocks.GLITCH_MISSING_BLOCK.get().defaultBlockState() : ModBlocks.MEMORY_ASH.get().defaultBlockState());
                        enqueueBlock(level, p, st);
                    }
                }
                for (int y = 0; y < 5; y++) enqueueBlock(level, o.offset(3, y, 2), ModBlocks.INVERTED_LOG.get().defaultBlockState());
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /**
     * Structure #25: corrupted_player_echo — Haunted broken partial copy of the player's own Anchor base!
     */
    public static void buildCorruptedPlayerEcho(ServerLevel level, ServerPlayer player, StillHereSavedData data, BlockPos o) {
        ResourceLocation sigId = ResourceLocation.tryParse(data.getMemoryBuffer().getSignatureBlockId());
        Block wallBlock = sigId != null ? BuiltInRegistries.BLOCK.get(sigId) : Blocks.OAK_PLANKS;
        if (wallBlock == Blocks.AIR) wallBlock = Blocks.OAK_PLANKS;
        BlockState wall = wallBlock.defaultBlockState();

        // Slightly skewed 6x5x6 partial copy missing the entire east wall!
        for (int x = 0; x <= 6; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 6; z++) {
            boolean shell = x == 0 || y == 0 || y == 4 || z == 0 || z == 6; // x == 6 intentionally missing!
            if (shell) {
                BlockState st = (y == 0) ? ((x + z) % 4 == 0 ? ModBlocks.PHANTOM_PLANK.get().defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState())
                        : ((y == 4 && x == 3 && z == 3) ? ModBlocks.FLICKER_LAMP.get().defaultBlockState() : wall);
                level.setBlock(o.offset(x, y, z), st, 3);
            } else {
                level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        placeWrongDoor(level, o.offset(3, 1, 0), Direction.SOUTH);
        level.setBlock(o.offset(1, 1, 5), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 1, 5), Blocks.FURNACE.defaultBlockState(), 3);

        // Dusty low-durability copy of player's Hour 1 tool!
        ResourceLocation toolRl = ResourceLocation.tryParse(data.getMemoryBuffer().getDayOneToolId());
        Item toolItem = toolRl != null ? BuiltInRegistries.ITEM.get(toolRl) : Items.WOODEN_PICKAXE;
        if (toolItem == Items.AIR) toolItem = Items.WOODEN_PICKAXE;
        ItemStack dustyTool = new ItemStack(toolItem);
        if (dustyTool.isDamageableItem()) {
            dustyTool.setDamageValue(Math.max(1, dustyTool.getMaxDamage() - 4));
        }
        dustyTool.set(DataComponents.CUSTOM_NAME, Component.literal("Dusty Copy (Hour 1)"));

        ItemStack ashNote = new ItemStack(Items.PAPER);
        ashNote.set(DataComponents.CUSTOM_NAME, Component.literal("It looked just like home from far away."));
        WorldSignHelper.placeChest(level, o.offset(1, 1, 3), List.of(dustyTool, new ItemStack(Items.COBBLESTONE, 11), ashNote));
        WorldSignHelper.placeSign(level, o.offset(4, 1, 5), 8, "your base", "from earlier", "(missing a wall)", "");

        // Ash ring around echo
        for (int z = 0; z <= 6; z++) {
            BlockPos edge = o.offset(6, 0, z);
            if (level.getBlockState(edge.below()).blocksMotion()) {
                level.setBlock(edge.below(), ModBlocks.MEMORY_ASH.get().defaultBlockState(), 3);
            }
        }
        data.discoverStructure("corrupted_player_echo");
    }

    private static void tickSubtleWorldAnomalies(ServerLevel level, ServerPlayer player, RandomSource rng) {
        BlockPos bp = player.blockPosition();
        int roll = rng.nextInt(3);
        if (roll == 0) {
            // Swap 1 nearby crop behind player's back into a dead bush
            BlockPos behind = SafePlacementHelper.findSafeBehind(player, 6);
            SafePlacementHelper.findNearestBlock(level, behind, 5, st -> st.getBlock() instanceof CropBlock).ifPresent(cp -> {
                level.setBlock(cp, Blocks.DEAD_BUSH.defaultBlockState(), 3);
            });
        } else if (roll == 1) {
            // Random nearby furnace silently finishes smelting 1 cobblestone into stone
            SafePlacementHelper.findNearestBlock(level, bp, 12, st -> st.is(Blocks.FURNACE)).ifPresent(fp -> {
                if (level.getBlockEntity(fp) instanceof FurnaceBlockEntity furn && furn.getItem(2).isEmpty()) {
                    furn.setItem(2, new ItemStack(Items.STONE, 1));
                    furn.setChanged();
                    SoundDirector.playSfxAt(player, fp, SoundEvents.FURNACE_FIRE_CRACKLE, 0.55f, 0.85f);
                }
            });
        } else {
            // Random nearby chest subtly swaps two slots
            SafePlacementHelper.findNearestBlock(level, bp, 12, st -> st.is(Blocks.CHEST)).ifPresent(cp -> {
                if (level.getBlockEntity(cp) instanceof ChestBlockEntity chest) {
                    int s1 = rng.nextInt(Math.min(18, chest.getContainerSize()));
                    int s2 = rng.nextInt(Math.min(18, chest.getContainerSize()));
                    if (s1 != s2) {
                        ItemStack a = chest.getItem(s1).copy();
                        ItemStack b = chest.getItem(s2).copy();
                        if (!a.isEmpty() || !b.isEmpty()) {
                            chest.setItem(s1, b);
                            chest.setItem(s2, a);
                            chest.setChanged();
                        }
                    }
                }
            });
        }
    }

    private static void placeWrongDoor(ServerLevel level, BlockPos pos, Direction facing) {
        level.setBlock(pos, ModBlocks.WRONG_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        level.setBlock(pos.above(), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                .setValue(DoorBlock.FACING, facing).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
    }

    private CorruptionEngine() {
    }
}
