package com.stillhere.world;

import com.stillhere.StillHereMod;
import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModItems;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OldFriendEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.TheHostEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Minecart;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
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
    private static final Map<UUID, Long> WELL_TELEPORT_COOLDOWN = new ConcurrentHashMap<>();
    private static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.levelgen.structure.Structure> FLOODED_WELL_KEY =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE,
                    ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "flooded_cellar_well"));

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
            // v1.1.0 8 New Naturally-Spawning Structures
            case "old_cobble_tower" -> { buildOldCobbleTower(level, origin, exit); yield true; }
            case "abandoned_minecart_line" -> { buildAbandonedMinecartLine(level, origin, exit); yield true; }
            case "empty_classroom" -> { buildEmptyClassroom(level, origin, exit); yield true; }
            case "floating_dirt_hut" -> { buildFloatingDirtHut(level, origin, exit); yield true; }
            case "empty_sandstone_hall" -> { buildEmptySandstoneHall(level, origin, exit); yield true; }
            case "one_street_town" -> { buildOneStreetTown(level, origin, exit); yield true; }
            case "overgrown_greenhouse" -> { buildOvergrownGreenhouse(level, origin, exit); yield true; }
            case "flooded_cellar_well" -> { buildFloodedCellarWell(level, origin, exit); yield true; }
            // v1.2.0 — 8 New Lore-Rich Structures (#18 - #25 -> 25 Total)
            case "broken_bridge_archive" -> { buildBrokenBridgeArchive(level, origin, exit); yield true; }
            case "the_forgotten_dockhouse" -> { buildForgottenDockhouse(level, origin, exit); yield true; }
            case "memory_mailbox_row" -> { buildMemoryMailboxRow(level, player, origin, exit); yield true; }
            case "old_server_spawn_platform" -> { buildOldServerSpawnPlatform(level, origin, exit); yield true; }
            case "the_unfinished_fence_farm" -> { buildUnfinishedFenceFarm(level, origin, exit); yield true; }
            case "hollow_lighthouse" -> { buildHollowLighthouse(level, origin, exit); yield true; }
            case "childhood_bunker" -> { buildChildhoodBunker(level, origin, exit); yield true; }
            case "corrupted_player_echo" -> {
                StillHereSavedData data = StillHereSavedData.get(player.server);
                CorruptionEngine.buildCorruptedPlayerEcho(level, player, data, origin);
                registerZone("corrupted_player_echo", origin, exit, 16);
                yield true;
            }
            // v1.4.0 — Structure #26: Lived-in 2-story survival player base + fenced farm
            case "abandoned_player_base" -> {
                yield buildAbandonedPlayerBase(level, origin, exit);
            }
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
        // 5-bit binary wall-torch row along east wall (1, 0, 1, 1, 0), attached cleanly to x=9 oak wall!
        int[] bits = {1, 0, 1, 1, 0};
        for (int i = 0; i < bits.length; i++) {
            if (bits[i] == 1) {
                level.setBlock(o.offset(8, 2, 3 + i * 2),
                        Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.WEST), 3);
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
        level.setBlock(o.offset(3, 3, 3), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);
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
        // Wall-mounted banners attached solidly to west (x=0) and east (x=11) stone-brick walls (zero floating banners!)
        level.setBlock(o.offset(1, 3, 4), Blocks.WHITE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.EAST), 3);
        level.setBlock(o.offset(10, 3, 6), Blocks.WHITE_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, Direction.WEST), 3);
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

    // 9. dock_00 (Unloaded Horizon Dock — enclosed dry-rimmed stone mirror basin, oak pier, THE_HOST waiting serenely)
    private static void buildDock00(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = -10; x <= 10; x++) {
            for (int z = 0; z <= 22; z++) {
                boolean rim = Math.abs(x) == 10 || z == 0 || z == 22;
                level.setBlock(o.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 0, z), rim ? Blocks.STONE_BRICKS.defaultBlockState() : Blocks.WATER.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Oak pier with full oak plank pedestal under the sign at (0, 1, 13) so sign sits flush with zero air gap
        for (int z = 0; z <= 14; z++) {
            for (int x = -1; x <= 1; x++) {
                BlockState plank = (x == 0 && z == 13) ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.OAK_SLAB.defaultBlockState();
                level.setBlock(o.offset(x, 1, z), plank, 3);
            }
        }
        level.setBlock(o.offset(-1, 2, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(1, 2, 0), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(-1, 3, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        WorldSignHelper.placeSign(level, o.offset(0, 2, 13), 8, "You walked", "all the way", "to the edge.", "");

        // Spawn THE_HOST standing calmly on mirror-flat water at the far end of the pier
        TheHostEntity host = ModEntities.THE_HOST.get().create(level);
        if (host != null) {
            host.moveTo(o.getX() + 0.5, o.getY() + 1.0, o.getZ() + 18.5, 180.0F, 0.0F);
            level.addFreshEntity(host);
        }
        registerZone("dock_00", o, exit, 24);
    }

    // =========================================================================
    // v1.1.0 — 8 NEW NATURALLY-SPAWNING STRUCTURES (#10 - #17)
    // =========================================================================

    // 10. old_cobble_tower (The Beta Watchtower)
    private static void buildOldCobbleTower(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            level.setBlock(o.offset(dx, 0, dz), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        for (int y = 1; y <= 14; y++) {
            int cz = (y >= 9) ? 1 : 0; // Crooked 1-wide Beta lean
            BlockState mat = (y % 4 == 0) ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.COBBLESTONE.defaultBlockState();
            level.setBlock(o.offset(0, y, cz), mat, 3);
            level.setBlock(o.offset(0, y, cz - 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 3);
        }
        for (int dx = -1; dx <= 1; dx++) for (int dz = 0; dz <= 2; dz++) {
            level.setBlock(o.offset(dx, 15, dz), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        level.setBlock(o.offset(0, 15, 1), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        level.setBlock(o.offset(-1, 16, 0), Blocks.TORCH.defaultBlockState(), 3);
        WorldSignHelper.placeChest(level, o.offset(1, 16, 2), List.of());
        WorldSignHelper.placeSign(level, o.offset(0, 16, 0), 8, "", "checking if far", "", "");

        // At dusk/night, spawn OUTLINE or NULL_CHUNK watching from the roof
        long tod = level.getDayTime() % 24000L;
        if (tod >= 11500L || level.getRandom().nextBoolean()) {
            if (level.getRandom().nextBoolean()) {
                OutlineEntity watcher = ModEntities.OUTLINE.get().create(level);
                if (watcher != null) {
                    watcher.moveTo(o.getX() + 0.5, o.getY() + 16.0, o.getZ() + 1.5, 180.0F, 0.0F);
                    level.addFreshEntity(watcher);
                }
            } else {
                NullChunkEntity watcher = ModEntities.NULL_CHUNK.get().create(level);
                if (watcher != null) {
                    watcher.moveTo(o.getX() + 0.5, o.getY() + 16.0, o.getZ() + 1.5, 180.0F, 0.0F);
                    level.addFreshEntity(watcher);
                }
            }
        }
        registerZone("old_cobble_tower", o, exit, 22);
    }

    // 11. abandoned_minecart_line (Dead Track — 68-block straight tunnel with stranded cart & flicker-behind torches)
    private static void buildAbandonedMinecartLine(ServerLevel level, BlockPos o, BlockPos exit) {
        int len = 68;
        fillBox(level, o, 4, 4, len, Blocks.COBBLESTONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int z = 1; z < len; z++) {
            for (int x = 1; x <= 3; x++) level.setBlock(o.offset(x, 0, z), Blocks.STONE.defaultBlockState(), 3);
            if (z % 5 == 0) {
                level.setBlock(o.offset(1, 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                level.setBlock(o.offset(1, 2, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                level.setBlock(o.offset(3, 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                level.setBlock(o.offset(3, 2, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                for (int x = 1; x <= 3; x++) level.setBlock(o.offset(x, 3, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
            if (z % 3 != 0 && z % 7 != 0) {
                level.setBlock(o.offset(2, 1, z), (z % 4 == 0 ? Blocks.POWERED_RAIL : Blocks.RAIL).defaultBlockState(), 3);
            }
            if (z % 9 == 2) {
                level.setBlock(o.offset(1, 2, z), Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(RedstoneWallTorchBlock.FACING, Direction.EAST)
                        .setValue(RedstoneWallTorchBlock.LIT, false), 3);
            }
        }
        level.setBlock(o.offset(2, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(2, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        Minecart cart = new Minecart(level, o.getX() + 2.5, o.getY() + 1.1, o.getZ() + 28.5);
        level.addFreshEntity(cart);
        WorldSignHelper.placeSign(level, o.offset(3, 1, len - 3), 8, "END OF LINE", "do not walk", "backwards", "");
        registerZone("abandoned_minecart_line", o, exit, 72);
        SafePlacementHelper.refreshBlockConnections(level, o, o.offset(5, 5, len));
    }

    // 12. empty_classroom (Quiet Room — 6 rows of oak stair desks, green chalkboard, zero daylight windows, "attendance: 1")
    private static void buildEmptyClassroom(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 12, 5, 16, Blocks.BRICKS.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x < 12; x++) for (int z = 1; z < 16; z++) {
            level.setBlock(o.offset(x, 0, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
            level.setBlock(o.offset(x, 5, z), Blocks.SMOOTH_STONE.defaultBlockState(), 3);
        }
        for (int z = 3; z <= 13; z += 4) {
            level.setBlock(o.offset(4, 5, z), Blocks.GLOWSTONE.defaultBlockState(), 3);
            level.setBlock(o.offset(8, 5, z), Blocks.GLOWSTONE.defaultBlockState(), 3);
        }
        for (int x = 3; x <= 9; x++) {
            level.setBlock(o.offset(x, 2, 15), Blocks.GREEN_TERRACOTTA.defaultBlockState(), 3);
            level.setBlock(o.offset(x, 3, 15), Blocks.GREEN_TERRACOTTA.defaultBlockState(), 3);
            level.setBlock(o.offset(x, 1, 15), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
        }
        // Solid stripped oak teacher's podium beneath the "attendance: 1" sign (zero air gap!)
        level.setBlock(o.offset(6, 1, 14), Blocks.STRIPPED_OAK_LOG.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(6, 2, 14), 8, "", "attendance: 1", "", "");
        // All 6 rows of oak stair chairs face directly toward the chalkboard at z=15 (high backrest on NORTH / -Z)!
        for (int row = 0; row < 6; row++) {
            int z = 3 + row * 2;
            for (int x : new int[]{3, 4, 8, 9}) {
                level.setBlock(o.offset(x, 1, z), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.NORTH), 3);
            }
        }
        placeDoor(level, o.offset(6, 1, 0), Direction.SOUTH);
        registerZone("empty_classroom", o, exit, 18);
    }

    // 13. floating_dirt_hut (First Night Box — 5x5 Alpha-green dirt hut +22 blocks high, broken dangling ladder, starter chest)
    private static void buildFloatingDirtHut(ServerLevel level, BlockPos o, BlockPos exit) {
        BlockPos base = o.above(16);
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
            level.setBlock(base.offset(x, -1, z), Blocks.DIRT.defaultBlockState(), 3);
            level.setBlock(base.offset(x, 0, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
        }
        fillBox(level, base.offset(-2, 1, -2), 4, 3, 4, Blocks.DIRT.defaultBlockState(), Blocks.AIR.defaultBlockState());
        // Clear the interior floor layer of fillBox so there is NO extra dirt layer blocking the door or floor!
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            level.setBlock(base.offset(x, 1, z), Blocks.AIR.defaultBlockState(), 3);
        }
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            level.setBlock(base.offset(x, 4, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
        }
        placeDoor(level, base.offset(0, 1, -2), Direction.SOUTH);
        level.setBlock(base.offset(-1, 1, 1), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        level.setBlock(base.offset(0, 3, 1), Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH), 3);
        ItemStack wornPick = new ItemStack(Items.WOODEN_PICKAXE);
        wornPick.setDamageValue(Math.max(1, wornPick.getMaxDamage() - 10));
        WorldSignHelper.placeChest(level, base.offset(1, 1, 1), List.of(
                wornPick, new ItemStack(Items.COBBLESTONE, 3), new ItemStack(Items.PORKCHOP, 1)));
        // Broken dangling ladder ending mid-air
        for (int y = -7; y <= 0; y++) {
            level.setBlock(base.offset(0, y, -3), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            level.setBlock(base.offset(0, y, -4), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 3);
        }
        registerZone("floating_dirt_hut", base, exit, 22);
    }

    // 14. empty_sandstone_hall (Forgotten Temple — repeating arches, sand-covered stairwell, blank Steve statue facing wall)
    private static void buildEmptySandstoneHall(ServerLevel level, BlockPos o, BlockPos exit) {
        fillBox(level, o, 12, 7, 24, Blocks.SANDSTONE.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x < 12; x++) for (int z = 1; z < 24; z++) {
            level.setBlock(o.offset(x, 0, z), Blocks.SMOOTH_SANDSTONE.defaultBlockState(), 3);
        }
        for (int x = 5; x <= 7; x++) for (int y = 1; y <= 4; y++) {
            level.setBlock(o.offset(x, y, 0), Blocks.AIR.defaultBlockState(), 3);
        }
        for (int z = 4; z <= 19; z += 5) {
            for (int y = 1; y <= 5; y++) {
                level.setBlock(o.offset(2, y, z), Blocks.CUT_SANDSTONE.defaultBlockState(), 3);
                level.setBlock(o.offset(10, y, z), Blocks.CUT_SANDSTONE.defaultBlockState(), 3);
            }
            for (int x = 2; x <= 10; x++) level.setBlock(o.offset(x, 6, z), Blocks.CHISELED_SANDSTONE.defaultBlockState(), 3);
        }
        for (int x = 1; x <= 3; x++) for (int z = 11; z <= 15; z++) level.setBlock(o.offset(x, 1, z), Blocks.SAND.defaultBlockState(), 3);
        for (int x = 1; x <= 2; x++) for (int z = 12; z <= 14; z++) level.setBlock(o.offset(x, 2, z), Blocks.SAND.defaultBlockState(), 3);
        // Pale blank Steve-shaped statue standing in back corner facing the wall
        level.setBlock(o.offset(9, 1, 22), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
        level.setBlock(o.offset(9, 2, 22), Blocks.SMOOTH_QUARTZ.defaultBlockState(), 3);
        level.setBlock(o.offset(8, 2, 22), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
        level.setBlock(o.offset(10, 2, 22), Blocks.QUARTZ_PILLAR.defaultBlockState(), 3);
        level.setBlock(o.offset(9, 3, 22), Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(9, 1, 20), 8, "", "don't tap", "its shoulder.", "");
        registerZone("empty_sandstone_hall", o, exit, 26);
    }

    // 15. one_street_town (The Street That Stopped — straight cobble street flanked by 4 identical empty cabins)
    private static void buildOneStreetTown(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x <= 18; x++) for (int z = 0; z <= 31; z++) {
            BlockState ground = (x >= 7 && x <= 11) ? Blocks.COBBLESTONE.defaultBlockState() : ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState();
            level.setBlock(o.offset(x, 0, z), ground, 3);
            for (int y = 1; y <= 6; y++) level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        int[][] cabins = {{0, 3, 1, 1}, {0, 18, 1, 0}, {13, 3, 0, 0}, {13, 18, 0, 1}};
        for (int[] c : cabins) {
            int cx = c[0], cz = c[1];
            boolean eastDoor = c[2] == 1, hasDoor = c[3] == 1;
            fillBox(level, o.offset(cx, 1, cz), 5, 4, 6, Blocks.OAK_PLANKS.defaultBlockState(), Blocks.AIR.defaultBlockState());
            for (int x = cx; x <= cx + 5; x++) for (int z = cz; z <= cz + 6; z++) {
                level.setBlock(o.offset(x, 1, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 5, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
            }
            int dx = eastDoor ? cx + 5 : cx;
            int porchX = eastDoor ? cx + 6 : cx - 1;
            if (hasDoor) placeDoor(level, o.offset(dx, 2, cz + 3), eastDoor ? Direction.EAST : Direction.WEST);
            else {
                level.setBlock(o.offset(dx, 2, cz + 3), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(o.offset(dx, 3, cz + 3), Blocks.AIR.defaultBlockState(), 3);
            }
            WorldSignHelper.placeSign(level, o.offset(porchX, 1, cz + 1), eastDoor ? 12 : 4, "", "", "", "");
            level.setBlock(o.offset(porchX, 1, cz + 5), Blocks.OAK_FENCE.defaultBlockState(), 3);
            level.setBlock(o.offset(porchX, 1, cz + 6), Blocks.OAK_FENCE.defaultBlockState(), 3);
        }
        registerZone("one_street_town", o.offset(9, 1, 16), exit, 24);
        SafePlacementHelper.refreshBlockConnections(level, o, o.offset(19, 6, 32));
    }

    // 16. overgrown_greenhouse (Glass Box — glass/oak greenhouse, dry farmland, broken north pane, lone glowing poppy)
    private static void buildOvergrownGreenhouse(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x <= 10; x++) for (int z = 0; z <= 12; z++) {
            level.setBlock(o.offset(x, 0, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        }
        for (int x = 0; x <= 10; x++) for (int y = 1; y <= 5; y++) for (int z = 0; z <= 12; z++) {
            boolean wall = x == 0 || x == 10 || z == 0 || z == 12 || y == 5;
            if (!wall) { level.setBlock(o.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3); continue; }
            boolean frame = ((x == 0 || x == 10) && (z == 0 || z == 12)) || y == 1;
            level.setBlock(o.offset(x, y, z), (frame ? Blocks.OAK_LOG : Blocks.GLASS).defaultBlockState(), 3);
        }
        // Broken glass pane on north side
        level.setBlock(o.offset(5, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 3, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(6, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        // Entrance south
        level.setBlock(o.offset(5, 1, 12), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 2, 12), Blocks.AIR.defaultBlockState(), 3);
        for (int z = 2; z <= 10; z++) for (int x : new int[]{2, 3, 7, 8}) {
            level.setBlock(o.offset(x, 0, z), Blocks.FARMLAND.defaultBlockState(), 3);
            if ((x + z) % 2 == 0) level.setBlock(o.offset(x, 1, z), Blocks.WHEAT.defaultBlockState(), 3);
        }
        level.setBlock(o.offset(5, 0, 6), Blocks.GLOWSTONE.defaultBlockState(), 3);
        level.setBlock(o.offset(5, 1, 6), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
        level.setBlock(o.offset(5, 2, 6), Blocks.POTTED_POPPY.defaultBlockState(), 3);
        registerZone("overgrown_greenhouse", o.offset(5, 1, 6), exit, 14);
    }

    // 17. flooded_cellar_well (Simple village-style well alone in meadow dropping into water-logged stone tunnel)
    private static void buildFloodedCellarWell(ServerLevel level, BlockPos o, BlockPos exit) {
        BlockPos cellar = o.below(12);
        fillBox(level, cellar, 4, 4, 18, Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), Blocks.AIR.defaultBlockState());
        for (int x = 1; x <= 3; x++) for (int z = 1; z <= 17; z++) {
            level.setBlock(cellar.offset(x, 1, z), Blocks.WATER.defaultBlockState(), 3);
        }
        level.setBlock(cellar.offset(2, 0, 15), Blocks.LIGHT_BLUE_TERRACOTTA.defaultBlockState(), 3);
        level.setBlock(cellar.offset(2, 0, 16), Blocks.ORANGE_TERRACOTTA.defaultBlockState(), 3);
        // Solid stone brick ledge beneath sign so it never floats over water
        level.setBlock(cellar.offset(2, 1, 17), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, cellar.offset(2, 2, 17), 8, "old_friend:", "still down", "here?", "");
        // Vertical well shaft rising to surface
        for (int y = 3; y <= 13; y++) {
            for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
                boolean ring = x == 0 || x == 4 || z == 0 || z == 4;
                level.setBlock(cellar.offset(x, y, z), ring ? Blocks.COBBLESTONE.defaultBlockState()
                        : (y <= 4 ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState()), 3);
            }
        }
        for (int[] f : new int[][]{{0,0},{4,0},{0,4},{4,4}}) {
            level.setBlock(cellar.offset(f[0], 14, f[1]), Blocks.OAK_FENCE.defaultBlockState(), 3);
            level.setBlock(cellar.offset(f[0], 15, f[1]), Blocks.OAK_FENCE.defaultBlockState(), 3);
        }
        for (int x = 0; x <= 4; x++) for (int z = 0; z <= 4; z++) {
            level.setBlock(cellar.offset(x, 16, z), Blocks.COBBLESTONE_SLAB.defaultBlockState(), 3);
        }
        registerZone("flooded_cellar_well", cellar.offset(2, 2, 8), exit, 22);
        SafePlacementHelper.refreshBlockConnections(level, cellar, cellar.offset(5, 17, 19));
    }

    // =========================================================================
    // v1.2.0 — 8 NEW LORE-RICH STRUCTURES (#18 - #25 -> 25 TOTAL)
    // =========================================================================

    private static ItemStack loreBook(String title, String author, String... pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> list = new ArrayList<>();
        for (String pg : pages) list.add(Filterable.passThrough((Component) Component.literal(pg)));
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), author, 0, list, true));
        return stack;
    }

    // 18. broken_bridge_archive (The Half-Bridge That Stopped)
    private static void buildBrokenBridgeArchive(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x < 19; x++) {
            if (x >= 6 && x <= 12) continue; // 7 blocks short of meeting in the middle!
            for (int z = 0; z < 5; z++) {
                level.setBlock(o.offset(x, 1, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 2, z), (z == 0 || z == 4 ? Blocks.COBBLESTONE_WALL : Blocks.OAK_PLANKS).defaultBlockState(), 3);
            }
            if (x == 0 || x == 5 || x == 13 || x == 18) {
                level.setBlock(o.offset(x, 0, 0), Blocks.COBBLESTONE.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 0, 4), Blocks.COBBLESTONE.defaultBlockState(), 3);
            }
        }
        WorldSignHelper.placeSign(level, o.offset(1, 3, 2), 12, "i'll finish", "my half", "later", "");
        ItemStack brokenIron = new ItemStack(Items.IRON_PICKAXE);
        brokenIron.setDamageValue(brokenIron.getMaxDamage() / 2);
        WorldSignHelper.placeChest(level, o.offset(14, 3, 2), List.of(brokenIron, new ItemStack(Items.COBBLESTONE, 7)));
        level.setBlock(o.offset(13, 3, 1), Blocks.COBBLESTONE.defaultBlockState(), 3);
        registerZone("broken_bridge_archive", o.offset(9, 2, 2), exit, 22);
        SafePlacementHelper.refreshBlockConnections(level, o, o.offset(19, 4, 5));
    }

    // 19. the_forgotten_dockhouse (Bait & Tackle Shed)
    private static void buildForgottenDockhouse(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x < 7; x++) for (int z = 0; z < 8; z++) {
            level.setBlock(o.offset(x, 2, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            if ((x == 0 || x == 6) && (z == 0 || z == 7)) {
                level.setBlock(o.offset(x, 0, z), Blocks.OAK_LOG.defaultBlockState(), 3);
                level.setBlock(o.offset(x, 1, z), Blocks.OAK_LOG.defaultBlockState(), 3);
            }
        }
        for (int x = 1; x <= 5; x++) for (int y = 3; y <= 6; y++) for (int z = 1; z <= 6; z++) {
            boolean wall = x == 1 || x == 5 || z == 1 || z == 6 || y == 6;
            level.setBlock(o.offset(x, y, z), wall ? (y == 6 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS).defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(o.offset(3, 3, 1), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 4, 1), Blocks.AIR.defaultBlockState(), 3);
        // Porch awning overhang at y=6, z=0 so both hanging lantern and chain attach solidly above!
        for (int x = 1; x <= 5; x++) {
            level.setBlock(o.offset(x, 6, 0), Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
        }
        // Boots implied by two dark slabs by the door + one live lantern, one dead chain
        level.setBlock(o.offset(2, 3, 0), Blocks.DARK_OAK_SLAB.defaultBlockState(), 3);
        level.setBlock(o.offset(4, 3, 0), Blocks.DARK_OAK_SLAB.defaultBlockState(), 3);
        level.setBlock(o.offset(1, 5, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);
        level.setBlock(o.offset(5, 5, 0), Blocks.CHAIN.defaultBlockState(), 3);
        ItemStack rod = new ItemStack(Items.FISHING_ROD);
        rod.setDamageValue(rod.getMaxDamage() - 12);
        ItemStack journal = loreBook("Fog on the Dock", "anonymous",
                "Sat out here watching the water go flat.\n\nKept casting just in case somebody heard the splash.\n\nEventually nobody answered at all.");
        WorldSignHelper.placeChest(level, o.offset(2, 3, 5), List.of(rod, new ItemStack(Items.BUCKET), journal));
        level.setBlock(o.offset(3, 3, 5), Blocks.LECTERN.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(4, 3, 5), 8, "waited on", "the dock", "until the fog", "answered.");
        registerZone("the_forgotten_dockhouse", o.offset(3, 3, 3), exit, 16);
    }

    // 20. memory_mailbox_row (Dead End Mailboxes — 4th chest bears player's own username!)
    private static void buildMemoryMailboxRow(ServerLevel level, ServerPlayer player, BlockPos o, BlockPos exit) {
        for (int z = 0; z < 14; z++) {
            level.setBlock(o.offset(0, 0, z), Blocks.COARSE_DIRT.defaultBlockState(), 3);
            level.setBlock(o.offset(1, 0, z), Blocks.COARSE_DIRT.defaultBlockState(), 3);
            for (int x = 2; x <= 4; x++) level.setBlock(o.offset(x, 0, z), Blocks.GRAVEL.defaultBlockState(), 3);
        }
        String[] notes = {"be on soon", "busy all week", "maybe next weekend"};
        for (int i = 0; i < 4; i++) {
            int z = 2 + i * 3;
            level.setBlock(o.offset(1, 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
            if (i < 3) {
                ItemStack msg = new ItemStack(Items.PAPER);
                msg.set(DataComponents.CUSTOM_NAME, Component.literal(notes[i]));
                WorldSignHelper.placeChest(level, o.offset(1, 2, z), List.of(msg));
                WorldSignHelper.placeSign(level, o.offset(0, 1, z), 12, "BOX 0" + (i + 1), notes[i], "", "");
            } else {
                String who = com.stillhere.core.StillHereConfig.isStreamerMode() ? "you" : player.getGameProfile().getName();
                WorldSignHelper.placeChest(level, o.offset(1, 2, z), List.of(new ItemStack(Items.DEAD_BUSH)));
                WorldSignHelper.placeSign(level, o.offset(0, 1, z), 12, who, "(empty)", "", "");
            }
        }
        registerZone("memory_mailbox_row", o.offset(2, 1, 7), exit, 18);
    }

    // 21. old_server_spawn_platform (Original Spawn Square)
    private static void buildOldServerSpawnPlatform(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            level.setBlock(o.offset(x, 0, z), ((x + z) % 3 == 0 ? Blocks.MOSSY_COBBLESTONE : Blocks.COBBLESTONE).defaultBlockState(), 3);
            if (x > 0 && x < 8 && z > 0 && z < 8 && (x * z) % 7 == 0) {
                level.setBlock(o.offset(x, 1, z), Blocks.SHORT_GRASS.defaultBlockState(), 3);
            }
        }
        for (int[] c : new int[][]{{0,0},{8,0},{0,8},{8,8}}) {
            level.setBlock(o.offset(c[0], 1, c[1]), Blocks.COBBLESTONE_WALL.defaultBlockState(), 3);
            level.setBlock(o.offset(c[0], 2, c[1]), Blocks.OAK_FENCE.defaultBlockState(), 3);
        }
        level.setBlock(o.offset(4, 1, 4), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(4, 1, 2), 8, "NORTH:", "base", "", "");
        WorldSignHelper.placeSign(level, o.offset(6, 1, 4), 12, "EAST:", "harbor", "", "");
        WorldSignHelper.placeSign(level, o.offset(4, 1, 6), 0, "SOUTH:", "mine", "", "");
        WorldSignHelper.placeSign(level, o.offset(2, 1, 4), 4, "WEST:", "hill", "", "");
        registerZone("old_server_spawn_platform", o.offset(4, 1, 4), exit, 16);
        SafePlacementHelper.refreshBlockConnections(level, o, o.offset(9, 4, 9));
    }

    // 22. the_unfinished_fence_farm (Three-Sided Pen)
    private static void buildUnfinishedFenceFarm(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            boolean inside = x >= 2 && x <= 6 && z >= 2 && z <= 6;
            level.setBlock(o.offset(x, 0, z), (inside ? Blocks.FARMLAND : Blocks.COARSE_DIRT).defaultBlockState(), 3);
            if (inside && (x + z) % 2 == 0) level.setBlock(o.offset(x, 1, z), Blocks.WHEAT.defaultBlockState(), 3);
        }
        for (int z = 1; z <= 7; z++) {
            level.setBlock(o.offset(1, 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
            level.setBlock(o.offset(7, 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
        }
        for (int x = 1; x <= 7; x++) level.setBlock(o.offset(x, 1, 1), Blocks.OAK_FENCE.defaultBlockState(), 3);
        level.setBlock(o.offset(4, 1, 8), Blocks.OAK_FENCE_GATE.defaultBlockState().setValue(FenceGateBlock.OPEN, true), 3);
        WorldSignHelper.placeChest(level, o.offset(0, 1, 7), List.of(new ItemStack(Items.BUCKET), new ItemStack(Items.WHEAT_SEEDS, 5)));
        WorldSignHelper.placeSign(level, o.offset(2, 1, 8), 0, "", "closing it", "in a sec", "");
        Sheep stray = EntityType.SHEEP.create(level);
        if (stray != null) {
            stray.moveTo(o.getX() + 4.5, o.getY() + 1.0, o.getZ() + 10.5, 0.0F, 0.0F);
            level.addFreshEntity(stray);
        }
        registerZone("the_unfinished_fence_farm", o.offset(4, 1, 4), exit, 16);
        SafePlacementHelper.refreshBlockConnections(level, o, o.offset(9, 3, 9));
    }

    // 23. hollow_lighthouse (Dark Beacon)
    private static void buildHollowLighthouse(ServerLevel level, BlockPos o, BlockPos exit) {
        for (int y = 0; y < 14; y++) {
            for (int x = 0; x < 7; x++) for (int z = 0; z < 7; z++) {
                boolean corner = (x == 0 || x == 6) && (z == 0 || z == 6);
                if (corner) continue;
                boolean edge = x == 0 || x == 6 || z == 0 || z == 6;
                if (y < 11) {
                    if (edge) level.setBlock(o.offset(x, y, z), (y % 3 == 0 ? Blocks.DIORITE : Blocks.COBBLESTONE).defaultBlockState(), 3);
                    else level.setBlock(o.offset(x, y, z), (y == 0 ? Blocks.COBBLESTONE : Blocks.AIR).defaultBlockState(), 3);
                } else if (y < 13) {
                    level.setBlock(o.offset(x, y, z), edge ? ModBlocks.NULL_GLASS.get().defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
                } else {
                    level.setBlock(o.offset(x, y, z), Blocks.COBBLESTONE_SLAB.defaultBlockState(), 3);
                }
            }
            if (y >= 1 && y <= 10) {
                level.setBlock(o.offset(3, y, 3), Blocks.OAK_LOG.defaultBlockState(), 3);
                int side = y % 4;
                BlockPos step = side == 0 ? o.offset(2, y, 3) : side == 1 ? o.offset(3, y, 2) : side == 2 ? o.offset(4, y, 3) : o.offset(3, y, 4);
                level.setBlock(step, Blocks.OAK_SLAB.defaultBlockState(), 3);
                if (y % 2 == 1) {
                    // Attach tally signs cleanly as wall signs to solid west wall (x=0) so zero signs float!
                    WorldSignHelper.placeWallSign(level, o.offset(1, y, 3), Direction.EAST, "|||| ||||", "|||| ||||", "no boats", "");
                }
            }
        }
        level.setBlock(o.offset(3, 1, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 2, 0), Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(o.offset(3, 11, 3), Blocks.REDSTONE_LAMP.defaultBlockState().setValue(RedstoneLampBlock.LIT, false), 3);
        // Solid cobblestone ledge beneath top beacon sign
        level.setBlock(o.offset(3, 10, 1), Blocks.COBBLESTONE.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, o.offset(3, 11, 1), 0, "still", "watching", "the water.", "");
        registerZone("hollow_lighthouse", o.offset(3, 2, 3), exit, 18);
    }

    // 24. childhood_bunker (Secret Dirt Hole)
    private static void buildChildhoodBunker(ServerLevel level, BlockPos o, BlockPos exit) {
        BlockPos base = o.below(4);
        for (int x = 0; x < 6; x++) for (int y = 0; y < 5; y++) for (int z = 0; z < 7; z++) {
            boolean shell = x == 0 || x == 5 || y == 0 || y == 4 || z == 0 || z == 6;
            BlockState mat = !shell ? Blocks.AIR.defaultBlockState()
                    : (y == 4 ? Blocks.MOSS_BLOCK.defaultBlockState()
                    : ((x + y + z) % 3 == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                    : (y == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.OAK_PLANKS.defaultBlockState())));
            level.setBlock(base.offset(x, y, z), mat, 3);
        }
        level.setBlock(base.offset(2, 4, 2), Blocks.OAK_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, false), 3);
        for (int y = 1; y <= 3; y++) {
            level.setBlock(base.offset(2, y, 1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH), 3);
        }
        level.setBlock(base.offset(1, 2, 3), Blocks.LEVER.defaultBlockState(), 3);
        WorldSignHelper.placeSign(level, base.offset(1, 1, 3), 4, "secret door", "(does nothing)", "", "");
        level.setBlock(base.offset(4, 1, 3), Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.FOOT), 3);
        level.setBlock(base.offset(4, 1, 4), Blocks.RED_BED.defaultBlockState()
                .setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH)
                .setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD), 3);
        ItemStack diary = loreBook("Secret Base Log", "kid",
                "Nobody will ever find this base!!\n\nEven if they walk right over the moss they'll never look down.\n\nBest hideout ever.");
        WorldSignHelper.placeChest(level, base.offset(1, 1, 5), List.of(diary, new ItemStack(Items.TORCH, 2), new ItemStack(Items.APPLE, 1)));
        WorldSignHelper.placeSign(level, base.offset(3, 1, 5), 8, "nobody will", "ever find", "this base.", "");
        registerZone("childhood_bunker", base.offset(3, 2, 3), exit, 14);
    }

    // 26. abandoned_player_base (v1.4.0 2-story lofted timber player base + 3 enchanted armor stands + fenced survival farm)
    private static boolean buildAbandonedPlayerBase(ServerLevel level, BlockPos o, BlockPos exit) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "abandoned_player_base");
        var opt = level.getStructureManager().get(id);
        if (opt.isEmpty()) return false;
        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setIgnoreEntities(false)
                .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
        opt.get().placeInWorld(level, o, o, settings, level.getRandom(), 3);
        SafePlacementHelper.refreshBlockConnections(level, o.offset(-1, 0, -1), o.offset(23, 12, 15));
        registerZone("abandoned_player_base", o.offset(11, 2, 7), exit, 24);
        return true;
    }

    private static void placeDoor(ServerLevel level, BlockPos pos, Direction facing) {
        BlockState lower = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
        BlockState upper = Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER);
        level.setBlock(pos, lower, 3);
        level.setBlock(pos.above(), upper, 3);
    }

    private static void registerZone(String type, BlockPos origin, BlockPos exit, int radius) {
        ZONES.add(new ActiveLiminalZone(type, origin.immutable(), exit.immutable(), radius));
        while (ZONES.size() > 24) ZONES.remove(0);
    }

    public static boolean isNearTrackedStructure(BlockPos pos, double margin) {
        for (ActiveLiminalZone z : ZONES) {
            if (pos.closerThan(z.origin, z.radius + margin)) return true;
        }
        return false;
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
     * Ticks non-Euclidean frustum-gated loops & psychological escape conditions for active structures,
     * plus natural worldgen structure triggers (e.g., flooded_cellar_well -> stillhere:the_below).
     */
    public static void tickActiveLoops(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        BlockPos p = player.blockPosition();

        // Check natural worldgen `flooded_cellar_well` tunnel portal -> stillhere:the_below (works even without command-spawned ZONES!)
        if (!DimensionEventController.isStillHereDimension(level.dimension())
                && level.getGameTime() % 20L == 0L
                && !level.canSeeSky(p)) {
            long now = level.getGameTime();
            long cdUntil = WELL_TELEPORT_COOLDOWN.getOrDefault(player.getUUID(), 0L);
            if (now >= cdUntil && isAtFloodedWellPortalEnd(level, p)) {
                var start = level.structureManager().getStructureWithPieceAt(p, h -> h.is(FLOODED_WELL_KEY));
                if (start != null && start.isValid()) {
                    triggerFloodedWellPortal(player, data, now);
                    return;
                }
            }
        }

        if (ZONES.isEmpty()) return;

        for (ActiveLiminalZone z : ZONES) {
            if (!p.closerThan(z.origin, z.radius)) continue;

            // Automatically record structure discoveries in the Field Journal!
            if (data.discoverStructure(z.type)) {
                StillHereNetworking.sendFakeSubtitle(player, "Field Journal updated", 0, 0, 0, 55);
            }

            switch (z.type) {
                case "house_loop" -> {
                    // Check if all 5 torches were extinguished (psychological escape + ARG Layer 4 step!)
                    int lit = 0;
                    for (int i = 0; i < 5; i++) {
                        BlockState ts = level.getBlockState(z.origin.offset(8, 2, 3 + i * 2));
                        if (ts.is(Blocks.TORCH) || ts.is(Blocks.WALL_TORCH)) lit++;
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
                case "abandoned_minecart_line" -> {
                    // Unlit torches briefly flicker on behind the player when walking backward
                    if (level.getGameTime() % 25 == 0 && player.getLookAngle().z < -0.3) {
                        BlockPos behind = p.offset(-1, 1, 3);
                        BlockState st = level.getBlockState(behind);
                        if (st.is(Blocks.REDSTONE_WALL_TORCH)) {
                            level.setBlock(behind, st.setValue(RedstoneWallTorchBlock.LIT, true), 3);
                            SoundDirector.playSfxAt(player, behind, ModSounds.SFX_LIGHT_SWITCH.get(), 0.7f, 0.85f);
                            StillHereNetworking.sendFakeSubtitle(player, "Torch flickers behind you", 0, 0, -1, 45);
                        }
                    }
                }
                case "one_street_town", "empty_classroom" -> {
                    if (level.getGameTime() % 600 == 0) {
                        SoundDirector.playTrack(player, "empty_street");
                    }
                }
                case "overgrown_greenhouse" -> {
                    if (level.getGameTime() % 600 == 0) {
                        SoundDirector.playTrack(player, "cobble_rain");
                    }
                }
                case "flooded_cellar_well" -> {
                    long now = level.getGameTime();
                    long cdUntil = WELL_TELEPORT_COOLDOWN.getOrDefault(player.getUUID(), 0L);
                    if (now >= cdUntil && p.getY() <= z.origin.getY() + 3 && isAtFloodedWellPortalEnd(level, p)) {
                        triggerFloodedWellPortal(player, data, now);
                        return;
                    }
                    if (p.getY() <= z.origin.getY() + 3 && now % 240 == 0) {
                        StillHereNetworking.sendFakeSubtitle(player, "old_friend whispers down the tunnel", 0, 0, 1, 70);
                        SoundDirector.playSfx(player, ModSounds.SFX_MUFFLED_CRYING.get(), 0.5f, 0.95f);
                    }
                }
                case "abandoned_player_base" -> {
                    // Rare dusk/night watcher near the farm fence (SEEN/UNSEEN weighted 4x rarer than OUTLINE!)
                    long tod = level.getDayTime() % 24000L;
                    if (tod >= 12000L && level.getGameTime() % 480 == 0 && level.getRandom().nextInt(3) == 0) {
                        BlockPos fenceWatch = SafePlacementHelper.findSafeGround(level, z.origin.offset(12, 0, -6), 4);
                        if (SafePlacementHelper.enforceEntityCap(level, player) && fenceWatch.distSqr(p) > 36.0) {
                            int pick = level.getRandom().nextInt(12);
                            var watcher = switch (pick) {
                                case 0 -> ModEntities.SEEN.get().create(level);
                                case 1 -> ModEntities.UNSEEN.get().create(level);
                                default -> ModEntities.OUTLINE.get().create(level);
                            };
                            if (watcher != null) {
                                watcher.moveTo(fenceWatch.getX() + 0.5, fenceWatch.getY(), fenceWatch.getZ() + 0.5, 0.0F, 0.0F);
                                level.addFreshEntity(watcher);
                                StillHereNetworking.sendFakeSubtitle(player, "Someone stands beside the farm fence", 0.5, 0, 0.5, 60);
                            }
                        }
                    }
                }
                default -> {}
            }
        }
    }

    private static boolean isAtFloodedWellPortalEnd(ServerLevel level, BlockPos p) {
        // The far end of flooded_cellar_well's submerged tunnel uniquely has LIGHT_BLUE_TERRACOTTA + ORANGE_TERRACOTTA floor markers
        for (int dx = -2; dx <= 2; dx++) {
            for (int dy = -2; dy <= 1; dy++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockState st = level.getBlockState(p.offset(dx, dy, dz));
                    if (st.is(Blocks.LIGHT_BLUE_TERRACOTTA) || st.is(Blocks.ORANGE_TERRACOTTA)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static void triggerFloodedWellPortal(ServerPlayer player, StillHereSavedData data, long now) {
        WELL_TELEPORT_COOLDOWN.put(player.getUUID(), now + 20L * 240L); // 4-minute cooldown so returning never loops!
        data.discoverStructure("flooded_cellar_well");
        DimensionEventController.enterTheBelow(player);
    }

    private LiminalStructureManager() {
    }
}
