package com.stillhere.world;

import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModItems;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.TheHostEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates all 9 mundane-block liminal structures and ticks their non-Euclidean frustum loops & psychological escape rules.
 */
public final class LiminalStructureManager {
    private record ActiveLiminalZone(String type, BlockPos origin, BlockPos exitPos, int radius) {}

    private static final List<ActiveLiminalZone> ZONES = new ArrayList<>();
    private static final Map<UUID, Integer> STILL_TICKS = new ConcurrentHashMap<>();

    public static boolean spawnStructure(ServerPlayer player, String id, BlockPos origin) {
        ServerLevel level = player.serverLevel();
        BlockPos exit = player.blockPosition();
        return switch (id) {
            case "house_loop" -> { buildHouseLoop(level, origin, exit); yield true; }
            case "shallow_basin" -> { buildShallowBasin(level, origin, exit); yield true; }
            case "hallway_09" -> { buildHallway09(level, origin, exit); yield true; }
            case "descent_spiral" -> { buildDescentSpiral(level, origin, exit); yield true; }
            case "basement_cutout" -> { buildBasementCutout(level, origin, exit); yield true; }
            case "quiet_grid" -> { buildQuietGrid(level, origin, exit); yield true; }
            case "drain_room" -> { buildDrainRoom(level, origin, exit); yield true; }
            case "half_crossing" -> { buildHalfCrossing(level, origin, exit); yield true; }
            case "dock_00" -> { buildDock00(level, origin, exit); yield true; }
            default -> false;
        };
    }

    // 1. house_loop (The Starter House — includes 5-bit missing-torch binary clue + extinguish-all escape)
    private static void buildHouseLoop(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 9, 5, 16, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 0; x <= 9; x++) for (int z = 0; z <= 16; z++) {
            level.setBlock(o.offset(x, 0, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        // Entrance door
        level.setBlock(o.offset(4, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(4, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        // Missing NW roof corner (signature unfinished house motif)
        level.setBlock(o.offset(1, 5, 1), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 5, 1), Blocks.AIR.defaultBlockState(), 3);
        // 5-bit binary torch row along east wall (1, 0, 1, 1, 0) + sign hinting +412, +1024
        int[] bits = {1, 0, 1, 1, 0};
        for (int i = 0; i < bits.length; i++) {
            if (bits[i] == 1) {
                level.setBlock(o.offset(8, 2, 3 + i * 2), Blocks.TORCH.defaultBlockState(), 3);
            }
        }
        level.setBlock(o.offset(2, 1, 4), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 1, 5), Blocks.FURNACE.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(4, 1, 13), 8, "Nobody finished", "the roof.", "+412, +1024", "put out the lights");
        registerZone("house_loop", o, exit, 18);
    }

    // 2. shallow_basin (Poolrooms — cyan/white terracotta, quartz tiles, ankle-deep water, orange sunlight trail)
    private static void buildShallowBasin(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 16, 6, 16, Blocks.WHITE_TERRACOTTA.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x < 16; x++) {
            for (int z = 1; z < 16; z++) {
                boolean checker = ((x + z) & 1) == 0;
                BlockState floor = (x == 8 && z > 2) ? Blocks.ORANGE_TERRACOTTA.defaultBlockState()
                        : (checker ? Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState() : Blocks.QUARTZ_BLOCK.defaultBlockState());
                level.setBlock(o.offset(x, 0, z), floor, 3);
                level.setBlock(o.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 3);
            }
        }
        // Repeating tiled pillars
        for (int px : new int[]{4, 12}) {
            for (int pz : new int[]{4, 8, 12}) {
                for (int y = 1; y <= 5; y++) {
                    level.setBlock(o.offset(px, y, pz), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
                }
            }
        }
        // Overhead warm light strip
        for (int z = 2; z <= 14; z += 4) {
            level.setBlock(o.offset(8, 6, z), Blocks.GLOWSTONE.defaultBlockState(), 3);
        }
        level.setBlock(o.offset(8, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(8, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        registerZone("shallow_basin", o, exit, 18);
    }

    // 3. hallway_09 (Archive Hallway — repeating 12-block corridor, doors 01-08, drop item at Door 04 to escape)
    private static void buildHallway09(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 5, 4, 24, Blocks.SMOOTH_STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int z = 1; z < 24; z++) {
            for (int x = 1; x < 5; x++) {
                level.setBlock(o.offset(x, 0, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
            }
            if (z % 4 == 0) {
                level.setBlock(o.offset(2, 4, z), Blocks.GLOWSTONE.defaultBlockState(), 3);
                level.setBlock(o.offset(2, 3, z), Blocks.OAK_TRAPDOOR.defaultBlockState(), 3);
            }
        }
        for (int d = 1; d <= 8; d++) {
            int z = d * 2 + 2;
            WorldSignHelper.placeSign(level, o.offset(1, 1, z), 12, "DOOR 0" + d, d == 4 ? "leave something" : "", d == 4 ? "here" : "", "");
        }
        level.setBlock(o.offset(2, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        registerZone("hallway_09", o, exit, 26);
    }

    // 4. descent_spiral (Stairwell Down — walls age cobble -> stone -> wood -> slate; stand still 8s to escape)
    private static void buildDescentSpiral(ServerLevel level, BlockPos o, BlockPos exit) {
        BlockState[] ages = {
                Blocks.COBBLESTONE.defaultBlockState(),
                Blocks.STONE_BRICKS.defaultBlockState(),
                Blocks.OAK_PLANKS.defaultBlockState(),
                Blocks.DEEPSLATE_TILES.defaultBlockState()
        };
        for (int y = 0; y <= 12; y++) {
            BlockState wall = ages[Math.min(3, y / 3)];
            for (int x = 0; x <= 6; x++) {
                for (int z = 0; z <= 6; z++) {
                    boolean border = x == 0 || x == 6 || z == 0 || z == 6 || (x == 3 && z == 3);
                    level.setBlock(o.offset(x, -y, z), border ? wall : Blocks.AIR.defaultBlockState(), 3);
                }
            }
            // Spiral step ledge
            int side = y % 4;
            BlockPos step = switch (side) {
                case 0 -> o.offset(2, -y, 1);
                case 1 -> o.offset(1, -y, 4);
                case 2 -> o.offset(4, -y, 5);
                default -> o.offset(5, -y, 2);
            };
            level.setBlock(step, Blocks.STONE_BRICK_SLAB.defaultBlockState(), 3);
        }
        // Event #31 Graveyard of Old Saves pedestals at bottom
        level.setBlock(o.offset(2, -12, 2), Blocks.POLISHED_ANDESITE.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(2, -11, 2), 0, "OLD SAVE #1", "never opened", "again", "stand still 8s");
        registerZone("descent_spiral", o, exit, 14);
    }

    // 5. basement_cutout (Subterranean 5x5 Bedroom — poster-mark squares, bed, furnace, jukebox + tape_04_sunday!)
    private static void buildBasementCutout(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 6, 4, 6, Blocks.STONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x < 6; x++) {
            for (int z = 1; z < 6; z++) {
                level.setBlock(o.offset(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 1, z), Blocks.LIGHT_GRAY_CARPET.defaultBlockState(), 3);
            }
        }
        // Pale poster-mark squares on wall (Event #68)
        level.setBlock(o.offset(2, 2, 6), Blocks.WHITE_TERRACOTTA.defaultBlockState(), 3);
        level.setBlock(o.offset(4, 2, 6), Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState(), 3);
        // Bed, furnace, jukebox, and hidden chest with tape_04_sunday disc
        level.setBlock(o.offset(1, 1, 4), Blocks.FURNACE.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 1, 5), Blocks.JUKEBOX.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 3, 3), Blocks.LANTERN.defaultBlockState(), 3);
        WorldSignHelper.placeChest(level, o.offset(4, 1, 5), List.of(
                new ItemStack(ModItems.TAPE_04_SUNDAY_DISC.get()),
                new ItemStack(ModItems.FORGOTTEN_PAGE.get())
        ));
        WorldSignHelper.placeSign(level, o.offset(2, 1, 5), 8, "N O  O N E", "I S  C O M I N G", "B A C K", "play tape 04");
        level.setBlock(o.offset(3, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        registerZone("basement_cutout", o, exit, 10);
    }

    // 6. quiet_grid (Flat Alpha-green Plaza with lone park bench; sprinting loops to center, walking calmly escapes)
    private static void buildQuietGrid(ServerLevel level, BlockPos o, BlockPos exit) {
        int r = 18; // Compact fast-build plaza representing the infinite grid
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                level.setBlock(o.offset(x, 0, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                level.setBlock(o.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 2, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Lone oak park bench at center
        level.setBlock(o.offset(-1, 1, 0), Blocks.OAK_STAIRS.defaultBlockState(), 3);
        level.setBlock(o.offset(0, 1, 0), Blocks.OAK_STAIRS.defaultBlockState(), 3);
        level.setBlock(o.offset(1, 1, 0), Blocks.OAK_STAIRS.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(0, 1, 2), 0, "Don't run.", "Walk slowly", "and you can", "leave.");
        registerZone("quiet_grid", o, exit, r + 2);
    }

    // 7. drain_room (Flooded Laundry — damp pillars, shallow water, hanging white banners, NULL_CHUNK blink ambush)
    private static void buildDrainRoom(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 11, 4, 11, Blocks.STONE_BRICKS.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x < 11; x++) {
            for (int z = 1; z < 11; z++) {
                level.setBlock(o.offset(x, 0, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
                if ((x + z) % 3 == 0) {
                    level.setBlock(o.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 3);
                }
            }
        }
        level.setBlock(o.offset(4, 3, 4), Blocks.WHITE_BANNER.defaultBlockState(), 3);
        level.setBlock(o.offset(7, 3, 6), Blocks.WHITE_BANNER.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 4, 5), Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
        NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
        if (nc != null) {
            nc.moveTo(o.getX() + 8.5, o.getY() + 1, o.getZ() + 8.5, 180.0F, 0.0F);
            level.addFreshEntity(nc);
        }
        level.setBlock(o.offset(5, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        registerZone("drain_room", o, exit, 14);
    }

    // 8. half_crossing (1-wide cobble/glass skybridge ending mid-air with broken pickaxe + "brb.")
    private static void buildHalfCrossing(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int z = 0; z <= 22; z++) {
            BlockState b = (z % 4 == 0) ? Blocks.GLASS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            level.setBlock(o.offset(0, 0, z), b, 3);
            level.setBlock(o.offset(0, 1, z), Blocks.AIR.defaultBlockState(), 3);
            level.setBlock(o.offset(0, 2, z), Blocks.AIR.defaultBlockState(), 3);
        }
        ItemStack halfPick = new ItemStack(Items.STONE_PICKAXE);
        halfPick.setDamageValue(halfPick.getMaxDamage() / 2);
        WorldSignHelper.placeChest(level, o.offset(0, 1, 21), List.of(halfPick));
        WorldSignHelper.placeSign(level, o.offset(0, 1, 22), 8, "", "brb.", "", "");
        registerZone("half_crossing", o, exit, 24);
    }

    // 9. dock_00 (Unloaded Horizon Dock — mirror-flat water, oak pier, THE_HOST waiting serenely)
    private static void buildDock00(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = -10; x <= 10; x++) {
            for (int z = 0; z <= 22; z++) {
                level.setBlock(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 0, z), Blocks.WATER.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Oak pier
        for (int z = 0; z <= 14; z++) {
            for (int x = -1; x <= 1; x++) {
                level.setBlock(o.offset(x, 1, z), Blocks.OAK_SLAB.defaultBlockState(), 3);
            }
        }
        level.setBlock(o.offset(-1, 2, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(1, 2, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(-1, 3, 0), Blocks.LANTERN.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(0, 2, 13), 8, "You walked", "all the way", "to the edge.", "");

        // Spawn THE_HOST standing calmly on mirror-flat water at the far end of the pier
        TheHostEntity host = ModEntities.THE_HOST.get().create(level);
        if (host != null) {
            host.moveTo(o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 18.5, 180.0F, 0.0F);
            level.addFreshEntity(host);
        }
        registerZone("dock_00", o, exit, 24);
    }

    private static void registerZone(String type, BlockPos origin, BlockPos exit, int radius) {
        ZONES.add(new ActiveLiminalZone(type, origin.immutable(), exit.immutable(), radius));
        while (ZONES.size() > 16) ZONES.remove(0);
    }

    private static void fillBox(ServerLevel level, BlockPos o, int w, int h, int d, BlockState shell, BlockState inside) {
        for (int x = 0; x <= w; x++) {
            for (int y = 0; y <= h; y++) {
                for (int z = 0; z <= d; z++) {
                    boolean wall = x == 0 || x == w || y == 0 || y == h || z == 0 || z == d;
                    level.setBlock(o.offset(x, y, z), wall ? shell : inside, 3);
                }
            }
        }
    }

    /**
     * Ticks non-Euclidean frustum-gated loops & psychological escape conditions for active structures.
     */
    public static void tickActiveLoops(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (ZONES.isEmpty()) return;
        BlockPos p = player.blockPosition();

        for (ActiveLiminalZone z : ZONES) {
            if (!p.closerThan(z.origin, z.radius)) continue;

            switch (z.type) {
                case "house_loop" -> {
                    // Check if all 5 torches were extinguished (psychological escape + ARG Layer 4 step!)
                    int lit = 0;
                    for (int i = 0; i < 5; i++) {
                        if (level.getBlockState(z.origin.offset(8, 2, 3 + i * 2)).is(Blocks.TORCH)) lit++;
                    }
                    if (lit == 0 && !data.isHouseLoopExtinguished()) {
                        data.setHouseLoopExtinguished(true);
                        StillHereNetworking.sendViewport(player, "the house finally remembers how to end.", 0xFFF2D6, 0, 100, 0.0f);
                        player.level().playSound(null, p, ModSounds.SFX_LIGHT_SWITCH.get(), SoundSource.BLOCKS, 1.0f, 1.0f);
                    } else if (lit > 0 && p.getZ() >= z.origin.getZ() + 14 && player.getLookAngle().z > 0.3) {
                        // Frustum-gated seamless loop back to room start while looking forward
                        player.teleportTo(player.getX(), player.getY(), z.origin.getZ() + 2.5);
                        StillHereNetworking.sendFakeSubtitle(player, "Room repeats", 0, 0, 0, 40);
                    }
                }
                case "hallway_09" -> {
                    // Escape rule: drop an item near Door 04 (z + 10)
                    AABB door4Box = new AABB(z.origin.offset(1, 1, 9)).inflate(2.0);
                    boolean hasDroppedItem = !level.getEntitiesOfClass(ItemEntity.class, door4Box).isEmpty();
                    if (hasDroppedItem && p.getZ() >= z.origin.getZ() + 18) {
                        // Open ceiling to sky & release
                        level.setBlock(z.origin.offset(2, 4, 20), Blocks.AIR.defaultBlockState(), 3);
                        player.teleportTo(z.exitPos.getX() + 0.5, z.exitPos.getY(), z.exitPos.getZ() + 0.5);
                        StillHereNetworking.sendViewport(player, "you remembered to leave a marker.", 0xDCEAF0, 0, 80, 0.0f);
                    } else if (!hasDroppedItem && p.getZ() >= z.origin.getZ() + 21) {
                        // Seamless corridor loop
                        player.teleportTo(player.getX(), player.getY(), z.origin.getZ() + 3.5);
                    }
                }
                case "quiet_grid" -> {
                    // Sprinting loops back to center bench; walking calmly outward escapes
                    double dist = Math.hypot(player.getX() - z.origin.getX(), player.getZ() - z.origin.getZ());
                    if (player.isSprinting() && dist > 11.0) {
                        player.teleportTo(z.origin.getX() + 0.5, z.origin.getY() + 1.1, z.origin.getZ() + 2.5);
                        StillHereNetworking.sendViewport(player, "DON'T RUN.", 0xFFFFFF, 0, 40, 2.0f);
                    }
                }
                case "descent_spiral" -> {
                    // Stand still for 8 seconds (160 ticks) to escape
                    if (player.getDeltaMovement().horizontalDistanceSqr() < 0.0004) {
                        int st = STILL_TICKS.merge(player.getUUID(), 1, Integer::sum);
                        if (st >= 160) {
                            STILL_TICKS.remove(player.getUUID());
                            player.teleportTo(z.exitPos.getX() + 0.5, z.exitPos.getY(), z.exitPos.getZ() + 0.5);
                            StillHereNetworking.sendViewport(player, "you stopped running downward.", 0xE6ECEE, 0, 75, 0.0f);
                        }
                    } else {
                        STILL_TICKS.put(player.getUUID(), 0);
                    }
                }
                case "half_crossing" -> {
                    // Walking back takes ~2.5x longer via gentle horizontal drag
                    if (player.getLookAngle().z < -0.4 && player.getZ() > z.origin.getZ() + 3) {
                        Vec3 v = player.getDeltaMovement();
                        player.setDeltaMovement(v.x * 0.45, v.y, v.z * 0.45);
                    }
                }
                case "dock_00" -> {
                    // Sprinting away from THE_HOST triggers Event #52 Skybox Turn flip
                    if (player.isSprinting() && player.getLookAngle().z < -0.5) {
                        StillHereNetworking.syncStateWithTransient(player, data, 0, 1, 0.6f, 25, false, 0, 45, 0, false);
                        player.teleportTo(z.origin.getX() + 0.5, z.origin.getY() + 2.0, z.origin.getZ() + 6.5);
                        StillHereNetworking.sendViewport(player, "Wait. Don't turn away.", 0xFFE5CC, 0, 60, 1.0f);
                    }
                }
                default -> {}
            }
        }
    }

    private LiminalStructureManager() {
    }
}
