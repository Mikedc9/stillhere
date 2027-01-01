package com.stillhere.world;

import com.stillhere.StillHereMod;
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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates all 9 brand-new v1.2.0 isolated teleport dimensions (#119-#127):
 *  - 4 Terrifying Jumpscare Realms: narrow_hall (#119), endless_basement (#120), attic (#121), static_clearing (#122)
 *  - 5 Nostalgic Memory Realms: treehouse (#123), last_campfire (#124), unpacked_bedroom (#125), quiet_pier (#126), old_swing (#127)
 */
public final class ExtendedRealmsController {
    public static final ResourceKey<Level> NARROW_HALL_DIM = key("narrow_hall");
    public static final ResourceKey<Level> ENDLESS_BASEMENT_DIM = key("endless_basement");
    public static final ResourceKey<Level> ATTIC_DIM = key("attic");
    public static final ResourceKey<Level> STATIC_CLEARING_DIM = key("static_clearing");
    public static final ResourceKey<Level> THE_BELOW_DIM = key("the_below");

    public static final ResourceKey<Level> TREEHOUSE_DIM = key("treehouse");
    public static final ResourceKey<Level> LAST_CAMPFIRE_DIM = key("last_campfire");
    public static final ResourceKey<Level> UNPACKED_BEDROOM_DIM = key("unpacked_bedroom");
    public static final ResourceKey<Level> QUIET_PIER_DIM = key("quiet_pier");
    public static final ResourceKey<Level> OLD_SWING_DIM = key("old_swing");

    private static class RealmSession {
        final String kind;
        int ticks = 0;
        int stage = 0;
        int peacefulTicks = 0;
        boolean rewardGranted = false;
        int sneakExitTicks = 0;
        boolean jumpscareArmed = false;
        int jumpscareCountdown = 0;
        boolean provoked = false;
        int provokeTicks = 0;
        int poppedCount = 0;
        final List<BlockPos> lamps = new ArrayList<>();
        final List<UUID> figures = new ArrayList<>();
        UUID friendUuid = null;

        RealmSession(String kind) {
            this.kind = kind;
        }
    }

    private static final Map<UUID, RealmSession> SESSIONS = new ConcurrentHashMap<>();

    private static ResourceKey<Level> key(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, path));
    }

    public static void clearSession(UUID playerId) {
        SESSIONS.remove(playerId);
    }

    public static boolean hasActiveSession(UUID playerId) {
        return SESSIONS.containsKey(playerId);
    }

    private static ServerPlayer warpTo(ServerPlayer player, ServerLevel dim, double x, double y, double z, float yaw, float pitch, String kind) {
        StillHereSavedData data = StillHereSavedData.get(player.server);
        DimensionEventController.saveReturnAnchorIfNeeded(player, data);
        data.setActiveTeleportKind(kind);
        data.visitRealm(kind);
        com.stillhere.core.AdvancementHelper.checkRealmMilestones(player, data);
        DimensionTransition tr = new DimensionTransition(dim, new Vec3(x, y, z), Vec3.ZERO, yaw, pitch, DimensionTransition.DO_NOTHING);
        ServerPlayer moved = (ServerPlayer) player.changeDimension(tr);
        return moved != null ? moved : player;
    }

    // =========================================================================
    // #119 — THE NARROW HALL (Claustrophobic Trap)
    // =========================================================================
    public static boolean enterNarrowHall(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(NARROW_HALL_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_LAMP_POP.get(), 1.1f, 0.85f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 2, 0.9f, 8, false, 0, 0, 0, false);

        int y0 = 1;
        RealmSession s = new RealmSession("narrow_hall");
        clearAreaEntities(dim, new AABB(-10, -2, -4, 12, 12, 84));

        // Build cramped 2-wide (x=0..1), 2.5-block-high concrete/smooth-stone corridor from z=0..76 (~75-120s dread walk!)
        for (int z = -1; z <= 77; z++) {
            for (int x = -1; x <= 2; x++) {
                for (int y = y0 - 1; y <= y0 + 3; y++) {
                    boolean shell = x == -1 || x == 2 || y == y0 - 1 || y == y0 + 3 || z == -1 || z == 77;
                    if (shell) {
                        BlockState st = (y == y0 - 1) ? Blocks.SMOOTH_STONE.defaultBlockState() : Blocks.GRAY_CONCRETE.defaultBlockState();
                        dim.setBlock(new BlockPos(x, y, z), st, 3);
                    } else {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            // Low top slab ceiling along edges for 2.5-block claustrophobia
            if (z >= 0 && z <= 75) {
                dim.setBlock(new BlockPos(0, y0 + 2, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
                dim.setBlock(new BlockPos(1, y0 + 2, z), Blocks.SMOOTH_STONE_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
            }
            // Subtle recessed floor night-guide glow under glass every 12 blocks so corridor never goes #000000 blind
            if (z >= 6 && z <= 72 && z % 12 == 6) {
                dim.setBlock(new BlockPos(0, y0 - 2, z), Blocks.SEA_LANTERN.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(0, y0 - 1, z), Blocks.GRAY_STAINED_GLASS.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(1, y0 - 2, z), Blocks.GLOWSTONE.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(1, y0 - 1, z), Blocks.GRAY_STAINED_GLASS.defaultBlockState(), 3);
            }
            // Repeating flicker_lamp ceiling blocks (12 lamps popping over ~85s)
            if (z >= 4 && z <= 72 && z % 6 == 4) {
                BlockPos lp = new BlockPos(0, y0 + 3, z);
                dim.setBlock(lp, ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
                dim.setBlock(new BlockPos(0, y0 + 2, z), Blocks.AIR.defaultBlockState(), 3);
                s.lamps.add(lp);
            }
            // Fake side doors opening into solid brick/null_glass
            if (z >= 8 && z <= 68 && z % 10 == 8) {
                int sx = (z % 20 == 8) ? -1 : 2;
                int backX = (sx == -1) ? -2 : 3;
                Direction face = (sx == -1) ? Direction.EAST : Direction.WEST;
                dim.setBlock(new BlockPos(sx, y0, z), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                        .setValue(DoorBlock.FACING, face).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
                dim.setBlock(new BlockPos(sx, y0 + 1, z), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                        .setValue(DoorBlock.FACING, face).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
                dim.setBlock(new BlockPos(backX, y0, z), ModBlocks.NULL_GLASS.get().defaultBlockState(), 3);
                dim.setBlock(new BlockPos(backX, y0 + 1, z), Blocks.BRICKS.defaultBlockState(), 3);
            }
        }
        // Farthest faintly glowing oak door at z=76
        dim.setBlock(new BlockPos(0, y0, 76), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        dim.setBlock(new BlockPos(0, y0 + 1, 76), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        dim.setBlock(new BlockPos(1, y0 + 2, 75), Blocks.GLOWSTONE.defaultBlockState(), 3);

        ServerPlayer moved = warpTo(player, dim, 1.0, y0, 1.5, 0.0F, 0.0F, "narrow_hall");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "narrow_buzz");
        StillHereNetworking.sendViewport(moved, "KEEP WALKING", 0xFFFFFF, 0, 65, 2.5f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #120 — THE ENDLESS BASEMENT (Black-Water Sump)
    // =========================================================================
    public static boolean enterEndlessBasement(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(ENDLESS_BASEMENT_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_VOID_SLOSH.get(), 1.1f, 0.7f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 2, 0.9f, 8, false, 0, 0, 0, false);

        int y0 = 1;
        RealmSession s = new RealmSession("endless_basement");
        clearAreaEntities(dim, new AABB(-22, -2, -22, 22, 12, 22));

        // Vast low-ceiling stone basement flooded with void_liquid (x=-15..15, z=-15..15)
        for (int x = -15; x <= 15; x++) {
            for (int z = -15; z <= 15; z++) {
                dim.setBlock(new BlockPos(x, y0 - 1, z), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
                dim.setBlock(new BlockPos(x, y0 + 4, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                boolean wall = Math.abs(x) == 15 || Math.abs(z) == 15;
                for (int y = y0; y <= y0 + 3; y++) {
                    if (wall) {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
                    } else if (y == y0) {
                        dim.setBlock(new BlockPos(x, y, z), ModBlocks.VOID_LIQUID.get().defaultBlockState(), 3);
                    } else {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        // Solid stone-brick support pillars carrying properly attached wall torches (zero floating!) + ceiling soul lanterns
        int[][] pillars = {{-6, -6}, {6, -6}, {-6, 6}, {6, 6}, {0, -9}, {0, 9}};
        for (int[] pl : pillars) {
            for (int y = y0; y <= y0 + 3; y++) {
                dim.setBlock(new BlockPos(pl[0], y, pl[1]), Blocks.STONE_BRICKS.defaultBlockState(), 3);
            }
            int dz = pl[1] < 0 ? 1 : -1;
            Direction facing = dz > 0 ? Direction.SOUTH : Direction.NORTH;
            BlockPos tp = new BlockPos(pl[0], y0 + 2, pl[1] + dz);
            dim.setBlock(tp, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, facing), 3);
            s.lamps.add(tp);
        }
        // Subtle hanging soul lanterns attached solidly to ceiling (y0+4) so walls & black-water stay legible after torches fade
        BlockPos[] ceilingLanterns = {
                new BlockPos(-10, y0 + 3, 0), new BlockPos(10, y0 + 3, 0),
                new BlockPos(0, y0 + 3, -4), new BlockPos(0, y0 + 3, 4)
        };
        for (BlockPos cl : ceilingLanterns) {
            dim.setBlock(cl, Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);
        }
        dim.setBlock(new BlockPos(-4, y0, 3), Blocks.BARREL.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(-4, y0 + 1, 3), Blocks.BARREL.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(4, y0, -4), Blocks.FURNACE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(5, y0, -4), Blocks.OAK_PLANKS.defaultBlockState(), 3);

        ServerPlayer moved = warpTo(player, dim, 0.5, y0 + 0.1, 0.5, 0.0F, 0.0F, "endless_basement");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "black_water");
        StillHereNetworking.sendViewport(moved, "IT'S UNDER THE WATER", 0xDDE8F0, 0, 75, 3.0f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #121 — THE ATTIC BETWEEN WALLS (Low Crawlspace)
    // =========================================================================
    public static boolean enterAttic(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(ATTIC_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WOOD_KNOCK.get(), 1.1f, 0.65f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 2, 0.85f, 8, false, 0, 0, 0, false);

        int y0 = 1;
        RealmSession s = new RealmSession("attic");
        clearAreaEntities(dim, new AABB(-10, -2, -4, 10, 12, 56));

        // Cramped 1.5-block-high dark oak attic crawlspace (x=-2..2, z=0..48) forcing crouch/crawl (~75-110s tension!)
        for (int x = -3; x <= 3; x++) {
            for (int z = -1; z <= 49; z++) {
                boolean wall = Math.abs(x) == 3 || z == -1 || z == 49;
                dim.setBlock(new BlockPos(x, y0 - 1, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(x, y0 + 2, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
                if (wall) {
                    dim.setBlock(new BlockPos(x, y0, z), Blocks.DARK_OAK_LOG.defaultBlockState(), 3);
                    dim.setBlock(new BlockPos(x, y0 + 1, z), Blocks.DARK_OAK_PLANKS.defaultBlockState(), 3);
                } else {
                    dim.setBlock(new BlockPos(x, y0, z), Blocks.AIR.defaultBlockState(), 3);
                    // 1.5-block ceiling via top dark oak slabs + evenly spaced moonlight glass slits!
                    if (z % 6 == 3 && x == 0) {
                        dim.setBlock(new BlockPos(x, y0 + 1, z), Blocks.AIR.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(x, y0 + 2, z), Blocks.GLASS.defaultBlockState(), 3);
                    } else {
                        dim.setBlock(new BlockPos(x, y0 + 1, z), Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
                    }
                }
            }
        }
        // Dusty storage chests, cobwebs, and solid floor lanterns every 10 blocks for readable low-light horror
        for (int z = 5; z <= 42; z += 5) {
            dim.setBlock(new BlockPos(-2, y0, z), Blocks.BARREL.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(2, y0, z + 2), Blocks.COBWEB.defaultBlockState(), 3);
        }
        int[][] floorLanterns = {{-2, 8}, {2, 18}, {-2, 28}, {2, 38}};
        for (int[] fl : floorLanterns) {
            dim.setBlock(new BlockPos(fl[0], y0, fl[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        }
        // Glowing floor trapdoor exit at (0, y0-1, 46)
        dim.setBlock(new BlockPos(0, y0 - 2, 46), Blocks.GLOWSTONE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(0, y0 - 1, 46), Blocks.OAK_TRAPDOOR.defaultBlockState()
                .setValue(TrapDoorBlock.OPEN, false), 3);
        dim.setBlock(new BlockPos(0, y0, 47), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);

        ServerPlayer moved = warpTo(player, dim, 0.5, y0, 1.5, 0.0F, 0.0F, "attic");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "rafters_creak");
        StillHereNetworking.sendViewport(moved, "DON'T LOOK UP", 0xE8E0D4, 0, 70, 2.8f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #122 — THE STATIC CLEARING (Night Forest Ring)
    // =========================================================================
    public static boolean enterStaticClearing(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(STATIC_CLEARING_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_STATIC_SNAP.get(), 1.2f, 0.9f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 1, 0.95f, 10, false, 0, 0, 0, false);

        int y0 = 1;
        RealmSession s = new RealmSession("static_clearing");
        clearAreaEntities(dim, new AABB(-26, -2, -26, 26, 18, 26));

        // Dead stripped spruce forest surrounding a lifeless memory_ash pit
        for (int x = -18; x <= 18; x++) {
            for (int z = -18; z <= 18; z++) {
                double dist = Math.hypot(x, z);
                BlockState floor = dist < 4.5
                        ? ModBlocks.MEMORY_ASH.get().defaultBlockState()
                        : (dist < 10.5 ? Blocks.COARSE_DIRT.defaultBlockState() : Blocks.PODZOL.defaultBlockState());
                dim.setBlock(new BlockPos(x, y0 - 1, z), floor, 3);
                for (int y = y0; y <= y0 + 10; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Dead stripped spruce trunks ringing the clearing
        for (int i = 0; i < 18; i++) {
            double ang = (Math.PI * 2.0 * i) / 18.0;
            int tx = (int) Math.round(Math.cos(ang) * 14.0);
            int tz = (int) Math.round(Math.sin(ang) * 14.0);
            int h = 6 + (i % 4);
            for (int y = 0; y < h; y++) {
                dim.setBlock(new BlockPos(tx, y0 + y, tz),
                        (i % 3 == 0 ? ModBlocks.INVERTED_LOG.get() : Blocks.STRIPPED_SPRUCE_LOG).defaultBlockState(), 3);
            }
        }
        // Extinguished ash pit center + 6 subtle ground lanterns on solid stone stumps ringing the clearing for readable silhouettes
        dim.setBlock(new BlockPos(0, y0, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 3);
        for (int i = 0; i < 6; i++) {
            double ang = (Math.PI * 2.0 * i) / 6.0 + 0.3;
            int lx = (int) Math.round(Math.cos(ang) * 11.5);
            int lz = (int) Math.round(Math.sin(ang) * 11.5);
            dim.setBlock(new BlockPos(lx, y0, lz), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(lx, y0 + 1, lz), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        }

        // 5 BLANK_PLAYER figures standing rigidly spaced in a circle facing AWAY from center!
        for (int i = 0; i < 5; i++) {
            double ang = (Math.PI * 2.0 * i) / 5.0;
            double fx = Math.cos(ang) * 8.5 + 0.5;
            double fz = Math.sin(ang) * 8.5 + 0.5;
            float awayYaw = (float) Math.toDegrees(Math.atan2(fz - 0.5, fx - 0.5)) - 90.0F;
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(dim);
            if (bp != null) {
                bp.moveTo(fx, y0, fz, awayYaw, 0.0F);
                bp.setYHeadRot(awayYaw);
                bp.setYBodyRot(awayYaw);
                bp.setWhiteoutChaser(false);
                bp.setNoAi(true);
                dim.addFreshEntity(bp);
                s.figures.add(bp.getUUID());
            }
        }

        ServerPlayer moved = warpTo(player, dim, 0.5, y0, 2.5, 180.0F, 0.0F, "static_clearing");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "static_ring");
        StillHereNetworking.sendViewport(moved, "COUNT THEM", 0xFFFFFF, 0, 70, 3.0f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #123 — THE HALF-BUILT TREEHOUSE (Summer Afternoon — Nostalgic)
    // =========================================================================
    public static boolean enterTreehouse(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(TREEHOUSE_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.7f, 0.95f);
        int y0 = 1;
        RealmSession s = new RealmSession("treehouse");
        clearAreaEntities(dim, new AABB(-22, -2, -22, 22, 22, 22));

        // Warm golden afternoon clearing with Alpha grass
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                dim.setBlock(new BlockPos(x, y0 - 1, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                for (int y = y0; y <= y0 + 14; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                if ((x * x + z * z) % 19 == 0 && Math.abs(x) > 4) {
                    dim.setBlock(new BlockPos(x, y0, z), Blocks.DANDELION.defaultBlockState(), 3);
                }
            }
        }
        // Massive old-style oak trunk (2x2) + canopy + crude 4x4 plank treehouse platform at y0+6
        for (int y = 0; y <= 9; y++) {
            for (int dx = 0; dx <= 1; dx++) for (int dz = 0; dz <= 1; dz++) {
                dim.setBlock(new BlockPos(dx, y0 + y, dz), Blocks.OAK_LOG.defaultBlockState(), 3);
            }
        }
        for (int dx = -4; dx <= 5; dx++) for (int dz = -4; dz <= 5; dz++) for (int dy = 9; dy <= 11; dy++) {
            if (Math.abs(dx) + Math.abs(dz) < 8) {
                dim.setBlock(new BlockPos(dx, y0 + dy, dz), Blocks.OAK_LEAVES.defaultBlockState(), 3);
            }
        }
        // Crooked ladder climbing south trunk face
        for (int y = 0; y <= 6; y++) {
            dim.setBlock(new BlockPos(0, y0 + y, -1), Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.NORTH), 3);
        }
        // 4x4 oak plank platform at y0+6 (x=-2..2, z=-2..2)
        for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
            dim.setBlock(new BlockPos(x, y0 + 6, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        // Unfinished guardrail (north/east fenced, west open railing overlooking clearing!)
        for (int x = -2; x <= 2; x++) dim.setBlock(new BlockPos(x, y0 + 7, 2), Blocks.OAK_FENCE.defaultBlockState(), 3);
        for (int z = -2; z <= 2; z++) dim.setBlock(new BlockPos(2, y0 + 7, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
        SafePlacementHelper.refreshBlockConnections(dim, new BlockPos(-3, y0 + 7, -3), new BlockPos(3, y0 + 8, 3));
        // Two oak stair stools, hanging lantern, wooden bowl, 4 wheat seeds, sign
        dim.setBlock(new BlockPos(-1, y0 + 7, 1), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 3);
        dim.setBlock(new BlockPos(1, y0 + 7, 1), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 3);
        dim.setBlock(new BlockPos(2, y0 + 8, 2), Blocks.LANTERN.defaultBlockState(), 3);
        WorldSignHelper.placeSign(dim, new BlockPos(0, y0 + 7, 1), 8, "we'll finish", "the roof", "tomorrow", "");
        spawnDisplayItem(dim, -0.5, y0 + 7.2, 0.0, new ItemStack(Items.BOWL));
        spawnDisplayItem(dim, 0.5, y0 + 7.2, -0.5, new ItemStack(Items.WHEAT_SEEDS, 4));

        // Faint old_friend standing far below in the clearing waiting to wave once!
        OldFriendEntity friend = ModEntities.OLD_FRIEND.get().create(dim);
        if (friend != null) {
            friend.moveTo(-7.5, y0, 3.5, -90.0F, 0.0F);
            friend.setAnimState(OldFriendEntity.STATE_WAVE);
            dim.addFreshEntity(friend);
            s.friendUuid = friend.getUUID();
        }

        ServerPlayer moved = warpTo(player, dim, 0.5, y0 + 7.0, -1.2, 90.0F, 12.0F, "treehouse");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "summer_ladder");
        StillHereNetworking.sendFakeSubtitle(moved, "Warm breeze through oak leaves", 0, 1, 0, 80);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #124 — THE LAST CAMPFIRE (Final Evening — Nostalgic)
    // =========================================================================
    public static boolean enterLastCampfire(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(LAST_CAMPFIRE_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.65f, 0.9f);
        int y0 = 1;
        RealmSession s = new RealmSession("last_campfire");
        clearAreaEntities(dim, new AABB(-20, -2, -20, 20, 16, 20));

        for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
            dim.setBlock(new BlockPos(x, y0 - 1, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            for (int y = y0; y <= y0 + 9; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        // Pale birch ring around twilight clearing
        for (int i = 0; i < 12; i++) {
            double ang = (Math.PI * 2.0 * i) / 12.0;
            int bx = (int) Math.round(Math.cos(ang) * 10.5);
            int bz = (int) Math.round(Math.sin(ang) * 10.5);
            for (int y = 0; y < 6; y++) dim.setBlock(new BlockPos(bx, y0 + y, bz), Blocks.BIRCH_LOG.defaultBlockState(), 3);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                dim.setBlock(new BlockPos(bx + dx, y0 + 5, bz + dz), Blocks.BIRCH_LEAVES.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(bx + dx, y0 + 6, bz + dz), Blocks.BIRCH_LEAVES.defaultBlockState(), 3);
            }
        }
        // Barely alive dying campfire + 4 oak log benches + 2 cooked potatoes
        dim.setBlock(new BlockPos(0, y0, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true), 3);
        for (int dx = -1; dx <= 1; dx++) {
            dim.setBlock(new BlockPos(dx, y0, 3), Blocks.OAK_LOG.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(dx, y0, -3), Blocks.OAK_LOG.defaultBlockState(), 3);
        }
        for (int dz = -1; dz <= 1; dz++) {
            dim.setBlock(new BlockPos(3, y0, dz), Blocks.OAK_LOG.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(-3, y0, dz), Blocks.OAK_LOG.defaultBlockState(), 3);
        }
        spawnDisplayItem(dim, 2.5, y0 + 1.1, 0.5, new ItemStack(Items.BAKED_POTATO, 2));
        // Subtle warm lanterns resting solidly on east/west log benches
        dim.setBlock(new BlockPos(3, y0 + 1, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        dim.setBlock(new BlockPos(-3, y0 + 1, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);

        ServerPlayer moved = warpTo(player, dim, 0.5, y0, -4.5, 0.0F, 5.0F, "last_campfire");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "last_embers");
        SoundDirector.playSfx(moved, ModSounds.SFX_MUFFLED_LAUGHTER.get(), 0.45f, 0.96f);
        StillHereNetworking.sendFakeSubtitle(moved, "Faint distant laughter fades on the breeze", -0.5, 0, 1, 90);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #125 — THE UNPACKED BEDROOM (Moving Day — Nostalgic)
    // =========================================================================
    public static boolean enterUnpackedBedroom(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(UNPACKED_BEDROOM_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.65f, 0.92f);
        int y0 = 1;
        RealmSession s = new RealmSession("unpacked_bedroom");
        clearAreaEntities(dim, new AABB(-14, -2, -14, 14, 12, 20));

        // Quiet foggy street outside window
        for (int x = -12; x <= 12; x++) for (int z = -12; z <= 18; z++) {
            dim.setBlock(new BlockPos(x, y0 - 1, z), (z > 6 ? Blocks.COBBLESTONE : Blocks.GRASS_BLOCK).defaultBlockState(), 3);
            for (int y = y0; y <= y0 + 6; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        // Almost-empty bare oak bedroom (x=-4..4, z=-4..5)
        for (int x = -4; x <= 4; x++) for (int y = y0; y <= y0 + 5; y++) for (int z = -4; z <= 5; z++) {
            boolean wall = x == -4 || x == 4 || z == -4 || z == 5 || y == y0 + 5;
            if (wall) dim.setBlock(new BlockPos(x, y, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            else dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(x, y0 - 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        // Front window overlooking foggy street (z=5) + windowsill flower pot + sign
        for (int x = -2; x <= 2; x++) {
            dim.setBlock(new BlockPos(x, y0 + 2, 5), Blocks.GLASS.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(x, y0 + 3, 5), Blocks.GLASS.defaultBlockState(), 3);
        }
        dim.setBlock(new BlockPos(0, y0 + 1, 4), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP), 3);
        dim.setBlock(new BlockPos(0, y0 + 2, 4), Blocks.POTTED_POPPY.defaultBlockState(), 3);
        // Solid oak bedside crate beneath standing sign (zero floating!)
        dim.setBlock(new BlockPos(-1, y0, 4), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        WorldSignHelper.placeSign(dim, new BlockPos(-1, y0 + 1, 4), 8, "don't forget", "the small", "stuff", "");

        // Pale rectangular poster marks on west wall (x=-4)
        for (int z = -1; z <= 2; z++) {
            dim.setBlock(new BlockPos(-4, y0 + 2, z), Blocks.WHITE_TERRACOTTA.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(-4, y0 + 3, z), Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState(), 3);
        }
        // Stacked moving boxes (barrels & chests) by doorway
        dim.setBlock(new BlockPos(3, y0, -3), Blocks.BARREL.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(3, y0 + 1, -3), Blocks.BARREL.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(2, y0, -3), Blocks.CHEST.defaultBlockState(), 3);
        // Hanging ceiling lantern attached cleanly to y0+5 oak plank ceiling!
        dim.setBlock(new BlockPos(0, y0 + 4, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);

        // Crooked oak boat lying sideways in the corner
        Boat boat = new Boat(EntityType.BOAT, dim);
        boat.moveTo(-2.3, y0 + 0.1, -2.0, 35.0F, 0.0F);
        dim.addFreshEntity(boat);

        ServerPlayer moved = warpTo(player, dim, 0.5, y0, -1.5, 0.0F, 0.0F, "unpacked_bedroom");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "last_embers");
        StillHereNetworking.sendFakeSubtitle(moved, "Afternoon sunbeams drift across empty boards", 0, 0.5, 1, 85);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #126 — THE QUIET PIER (Skipping Stones at Dusk — Nostalgic)
    // =========================================================================
    public static boolean enterQuietPier(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(QUIET_PIER_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.65f, 1.0f);
        int y0 = 1;
        RealmSession s = new RealmSession("quiet_pier");
        clearAreaEntities(dim, new AABB(-20, -2, -6, 20, 14, 28));

        // Glass-flat tranquil water basin
        for (int x = -18; x <= 18; x++) for (int z = -4; z <= 24; z++) {
            dim.setBlock(new BlockPos(x, y0 - 2, z), Blocks.SAND.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(x, y0 - 1, z), Blocks.WATER.defaultBlockState(), 3);
            for (int y = y0; y <= y0 + 6; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
        }
        // Short weathered oak pier (x=-1..1, z=0..12)
        for (int z = 0; z <= 12; z++) {
            for (int x = -1; x <= 1; x++) {
                dim.setBlock(new BlockPos(x, y0, z), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);
            }
            if (z % 4 == 0) {
                dim.setBlock(new BlockPos(-1, y0 - 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(1, y0 - 1, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
            }
        }
        // Two warm lanterns + leaning fishing rod + empty bucket
        dim.setBlock(new BlockPos(-1, y0 + 1, 2), Blocks.OAK_FENCE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(-1, y0 + 2, 2), Blocks.LANTERN.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(1, y0 + 1, 11), Blocks.OAK_FENCE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(1, y0 + 2, 11), Blocks.LANTERN.defaultBlockState(), 3);
        spawnDisplayItem(dim, 1.2, y0 + 0.6, 10.5, new ItemStack(Items.FISHING_ROD));
        spawnDisplayItem(dim, -0.8, y0 + 0.6, 11.2, new ItemStack(Items.BUCKET));

        ServerPlayer moved = warpTo(player, dim, 0.5, y0 + 0.5, 2.5, 0.0F, 6.0F, "quiet_pier");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "last_embers");
        StillHereNetworking.sendFakeSubtitle(moved, "Still water reflects a peach-lavender dusk", 0, 0, 1, 85);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // #127 — THE OLD SWING (Golden Overlook Hill — Nostalgic)
    // =========================================================================
    public static boolean enterOldSwing(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(OLD_SWING_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.7f, 1.05f);
        int y0 = 66;
        RealmSession s = new RealmSession("old_swing");
        clearAreaEntities(dim, new AABB(-18, 56, -18, 18, 86, 18));

        // Lone hilltop island of bright Alpha-lime grass drifting above soft clouds
        for (int x = -11; x <= 11; x++) for (int z = -11; z <= 11; z++) {
            double r = Math.hypot(x, z);
            if (r <= 10.5) {
                int dy = r < 5.5 ? 1 : (r < 8.5 ? 0 : -1);
                dim.setBlock(new BlockPos(x, y0 + dy - 1, z), Blocks.DIRT.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(x, y0 + dy, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                for (int cy = 1; cy <= 10; cy++) dim.setBlock(new BlockPos(x, y0 + dy + cy, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Leaning oak tree with sturdy overhanging limb holding a chain-and-plank swing
        for (int y = 1; y <= 6; y++) dim.setBlock(new BlockPos(-2, y0 + y, 2), Blocks.OAK_LOG.defaultBlockState(), 3);
        for (int x = -1; x <= 2; x++) dim.setBlock(new BlockPos(x, y0 + 6, 2), Blocks.OAK_LOG.defaultBlockState(), 3);
        for (int dx = -4; dx <= 3; dx++) for (int dz = -1; dz <= 5; dz++) for (int dy = 6; dy <= 8; dy++) {
            if (Math.abs(dx + 1) + Math.abs(dz - 2) <= 5) {
                BlockPos lp = new BlockPos(dx, y0 + dy, dz);
                if (dim.isEmptyBlock(lp)) dim.setBlock(lp, Blocks.OAK_LEAVES.defaultBlockState(), 3);
            }
        }
        // Chains + wooden plank swing seat
        for (int y = 3; y <= 5; y++) {
            dim.setBlock(new BlockPos(0, y0 + y, 2), Blocks.CHAIN.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(2, y0 + y, 2), Blocks.CHAIN.defaultBlockState(), 3);
        }
        dim.setBlock(new BlockPos(0, y0 + 2, 2), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);
        dim.setBlock(new BlockPos(1, y0 + 2, 2), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);
        dim.setBlock(new BlockPos(2, y0 + 2, 2), Blocks.OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM), 3);

        // Tiny stack of smooth stones + blank fluttering white banner + warm hanging limb lantern
        dim.setBlock(new BlockPos(-4, y0 + 2, 0), Blocks.SMOOTH_STONE_SLAB.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(4, y0 + 2, 1), Blocks.WHITE_BANNER.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(-1, y0 + 5, 2), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);

        ServerPlayer moved = warpTo(player, dim, 0.5, y0 + 2.0, -4.5, 0.0F, 0.0F, "old_swing");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "summer_ladder");
        StillHereNetworking.sendFakeSubtitle(moved, "Gentle wind chimes across a golden hilltop", 0, 1, 0, 85);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // PER-TICK CHOREOGRAPHY FOR ALL 9 NEW REALMS
    // =========================================================================
    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        RealmSession s = SESSIONS.get(player.getUUID());
        if (s == null) return;
        if (!DimensionEventController.isStillHereDimension(level.dimension())) {
            SESSIONS.remove(player.getUUID());
            return;
        }
        s.ticks++;

        switch (s.kind) {
            case "narrow_hall" -> tickNarrowHall(level, player, data, s);
            case "endless_basement" -> tickEndlessBasement(level, player, data, s);
            case "attic" -> tickAttic(level, player, data, s);
            case "static_clearing" -> tickStaticClearing(level, player, data, s);
            case "the_below" -> tickTheBelow(level, player, data, s);
            case "treehouse" -> tickTreehouse(level, player, data, s);
            case "last_campfire" -> tickLastCampfire(level, player, data, s);
            case "unpacked_bedroom" -> tickUnpackedBedroom(level, player, data, s);
            case "quiet_pier" -> tickQuietPier(level, player, data, s);
            case "old_swing" -> tickOldSwing(level, player, data, s);
            default -> {}
        }
    }

    private static void tickNarrowHall(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (s.jumpscareArmed) {
            s.jumpscareCountdown++;
            if (s.jumpscareCountdown == 8) {
                // Full-black NULL_CHUNK fills 2x2 hallway inches from camera!
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
                if (nc != null) {
                    Vec3 front = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
                    nc.moveTo(front.x, p.getY(), front.z, p.getYRot() + 180f, 0.0F);
                    nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
                    nc.setLifetimeTicks(28);
                    level.addFreshEntity(nc);
                }
                SoundDirector.playJumpscareSignature(p, "null_chunk");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 20);
                StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "null_chunk", 10);
                StillHereNetworking.syncStateWithTransient(p, d, 24, 2, 1.0f, 24, false, 0, 0, 0, false);
                StillHereNetworking.sendViewport(p, "IT WAS RIGHT BEHIND YOU.", 0xFF2222, 0, 50, 7.0f);
            } else if (s.jumpscareCountdown >= 28) {
                finishJumpscareRealm(p, LethalityEngine.OPENED_THE_DOOR, p.getLookAngle().z < -0.5, "THE LIGHTS WENT OUT BEFORE THE DOOR.");
            }
            return;
        }

        if (s.ticks == 140) StillHereNetworking.sendViewport(p, "IT'S IN THE WALLS", 0xFFDCDC, 1, 65, 2.8f);
        if (s.ticks == 320) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_BEHIND_EXHALE.get(), 1.15f, 0.78f, -1.2, 1.0);
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", "left", 16);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 6);
        }
        if (s.ticks == 520) StillHereNetworking.sendViewport(p, "DON'T CHECK BEHIND YOU", 0xFFFFFF, 0, 70, 3.6f);
        if (s.ticks == 760) {
            // Sudden mid-hallway UNSEEN flash ahead down the corridor!
            var u = ModEntities.UNSEEN.get().create(level);
            if (u != null) {
                u.moveTo(0.8, 1.0, Math.min(72.0, p.getZ() + 14.0), 180.0F, 0.0F);
                u.setLifetimeTicks(26);
                level.addFreshEntity(u);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.25f, 0.75f);
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", "right", 16);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 7);
        }
        if (s.ticks == 1040) StillHereNetworking.sendViewport(p, "THE HALLWAY IS GETTING SHORTER.", 0xFFBBBB, 0, 70, 4.0f);
        if (s.ticks == 1280) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.2f, 0.85f, 1.0, 1.4);
            StillHereNetworking.sendClientUi(p, "EDGE_HANDS", "", 110);
        }
        if (s.ticks == 1500) StillHereNetworking.sendViewport(p, "SOMETHING IS BREATHING AT THE DOOR.", 0xFF6666, 0, 70, 4.5f);

        // Pop ceiling lamps slowly behind heels over ~85s (every 135 ticks) with wet dragging steps + fuse snaps
        if (s.ticks >= 100 && (s.ticks - 100) % 135 == 0 && s.poppedCount < s.lamps.size()) {
            BlockPos lp = s.lamps.get(s.poppedCount++);
            level.setBlock(lp, Blocks.GRAY_CONCRETE.defaultBlockState(), 3);
            SoundDirector.playSfx(p, ModSounds.SFX_LAMP_POP.get(), 1.25f, 0.82f);
            SoundDirector.playSfx(p, ModSounds.SFX_FUSE_POP.get(), 1.0f, 0.78f);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.05f, 0.72f, (s.poppedCount % 2 == 0) ? -1.1 : 1.1, 1.6);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 5);
            StillHereNetworking.sendFakeSubtitle(p, "Wet dragging footsteps behind your heels", 0, 0, -1, 45);
        }

        boolean lookedBackLate = s.poppedCount >= 6 && s.ticks >= 900 && p.getLookAngle().z < -0.65;
        if ((p.getZ() >= 72.0 && s.ticks >= 400) || lookedBackLate || s.ticks >= 1900) {
            s.jumpscareArmed = true;
            s.jumpscareCountdown = 0;
            SoundDirector.triggerDeadAir(p, 16); // Pure zero audio for 0.8s before detonation!
        }
    }

    private static void tickEndlessBasement(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (s.jumpscareArmed) {
            s.jumpscareCountdown++;
            if (s.jumpscareCountdown == 44) {
                // Hollow-eyed Steve BLANK_PLAYER erupts violently straight out of black water in front of face!
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
                if (bp != null) {
                    Vec3 front = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.8));
                    bp.moveTo(front.x, p.getY() - 0.4, front.z, p.getYRot() + 180f, 0.0F);
                    bp.setAnimState(BlankPlayerEntity.STATE_GRAB);
                    bp.setLifetimeTicks(30);
                    level.addFreshEntity(bp);
                }
                level.sendParticles(ParticleTypes.SQUID_INK, p.getX(), p.getY() + 0.8, p.getZ(), 28, 1.2, 0.8, 1.2, 0.05);
                SoundDirector.playJumpscareSignature(p, "blank_player");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "blank_player", 20);
                StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "blank_player", 10);
                StillHereNetworking.syncStateWithTransient(p, d, 26, 2, 1.0f, 26, false, 0, 0, 0, false);
                StillHereNetworking.sendViewport(p, "IT PULLED YOU UNDER.", 0xFFFFFF, 0, 50, 7.0f);
            } else if (s.jumpscareCountdown >= 68) {
                finishJumpscareRealm(p, LethalityEngine.LEFT_IN_DARK, p.isSprinting(), "SOMETHING ERUPTED FROM THE BLACK WATER.");
            }
            return;
        }

        // Invisible sprinting splashes circling steadily tighter over ~90s (1800 ticks) + extinguishing wall torches slowly
        if (s.ticks % 55 == 20 && s.ticks < 1800) {
            double radius = Math.max(2.6, 13.5 - s.ticks * 0.006);
            double ang = s.ticks * 0.14;
            BlockPos splash = BlockPos.containing(p.getX() + Math.cos(ang) * radius, p.getY(), p.getZ() + Math.sin(ang) * radius);
            level.sendParticles(ParticleTypes.SPLASH, splash.getX() + 0.5, splash.getY() + 0.6, splash.getZ() + 0.5, 14, 0.4, 0.3, 0.4, 0.04);
            SoundDirector.playSfxAt(p, splash, ModSounds.SFX_VOID_SLOSH.get(), 1.2f, 0.88f);
            SoundDirector.playSfxAt(p, splash, ModSounds.SFX_SPRINT_STEPS.get(), 1.1f, 0.86f);
            StillHereNetworking.sendFakeSubtitle(p, "Fast splashing circles closer", Math.cos(ang), 0, Math.sin(ang), 40);
        }
        if (s.ticks == 220) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_HEAVY_BREATH.get(), 1.15f, 0.70f, -1.1, 1.0);
            StillHereNetworking.sendViewport(p, "STOP MOVING", 0xFFBBBB, 0, 70, 4.0f);
        } else if (s.ticks == 540 || s.ticks == 1100) {
            // Sudden half-submerged silhouette rising across the sump + peripheral shadow dart!
            BlankPlayerEntity ghost = ModEntities.BLANK_PLAYER.get().create(level);
            if (ghost != null) {
                Vec3 ahead = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(8.5));
                ghost.moveTo(ahead.x, 0.7, ahead.z, p.getYRot() + 180.0F, 0.0F);
                ghost.setWhiteoutChaser(false);
                ghost.setLifetimeTicks(24);
                level.addFreshEntity(ghost);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_WATER_ERUPT.get(), 1.2f, 0.78f);
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", s.ticks == 540 ? "left" : "right", 16);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 8);
        } else if (s.ticks == 760) {
            StillHereNetworking.sendViewport(p, "THE RIPPLES ARE GETTING CLOSER.", 0xDDE8F0, 0, 75, 3.5f);
        } else if (s.ticks == 1340) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_BEHIND_EXHALE.get(), 1.2f, 0.68f, 1.1, 1.0);
            StillHereNetworking.sendClientUi(p, "EDGE_HANDS", "", 110);
            StillHereNetworking.sendViewport(p, "DON'T LOOK DOWN AT THE WATER.", 0xFF8888, 0, 75, 4.5f);
        }
        if (s.ticks >= 240 && s.ticks % 240 == 0 && s.poppedCount < s.lamps.size()) {
            level.setBlock(s.lamps.get(s.poppedCount++), Blocks.AIR.defaultBlockState(), 3);
            SoundDirector.playSfx(p, SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.7f);
        }
        if (s.ticks >= 1800) {
            // Splashes stop dead for ~2.2 seconds (44 ticks) before eruption!
            s.jumpscareArmed = true;
            s.jumpscareCountdown = 0;
            SoundDirector.triggerDeadAir(p, 46);
        }
    }

    private static void tickAttic(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (s.jumpscareArmed) {
            s.jumpscareCountdown++;
            if (s.jumpscareCountdown == 6) {
                // Rafters crack open overhead & full-black NULL_CHUNK slams down face-first!
                BlockPos overhead = p.blockPosition().above(2);
                level.setBlock(overhead, Blocks.AIR.defaultBlockState(), 3);
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, p.getX(), p.getY() + 1.5, p.getZ(), 24, 0.8, 0.5, 0.8, 0.04);
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
                if (nc != null) {
                    Vec3 front = p.position().add(p.getLookAngle().multiply(1, 0, 1).normalize().scale(1.6));
                    nc.moveTo(front.x, p.getY(), front.z, p.getYRot() + 180f, 0.0F);
                    nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
                    nc.setLifetimeTicks(28);
                    level.addFreshEntity(nc);
                }
                SoundDirector.playJumpscareSignature(p, "null_chunk");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 20);
                StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "null_chunk", 10);
                StillHereNetworking.syncStateWithTransient(p, d, 24, 2, 1.0f, 24, false, 0, 0, 0, false);
                StillHereNetworking.sendViewport(p, "IT CAME THROUGH THE RAFTERS.", 0xFF3333, 0, 50, 7.0f);
            } else if (s.jumpscareCountdown >= 28) {
                finishJumpscareRealm(p, LethalityEngine.LOOKED_STRAIGHT, p.getXRot() < -25.0F, "THE CEILING BOARDS GAVE WAY.");
            }
            return;
        }

        // Heavy slow thump... drag... thump... directly above head with falling dust (~90s overhead pacing crawl!)
        if (s.ticks % 52 == 0) {
            level.sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 1.45, p.getZ(), 14, 0.6, 0.05, 0.6, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.25f, 0.58f);
            StillHereNetworking.sendFakeSubtitle(p, "Walking (above your head)", 0, 1, 0, 42);
        }
        if (s.ticks == 220) {
            StillHereNetworking.sendViewport(p, "KEEP CRAWLING TOWARD THE LIGHT.", 0xFFE8C8, 3, 75, 2.0f);
        } else if (s.ticks == 480 || s.ticks == 980) {
            // Rapid scuttling behind heels + beam crack + dark silhouette flashing ahead in the rafters!
            SoundDirector.playSfx(p, ModSounds.SFX_CEILING_SPLINTER.get(), 1.2f, 0.72f);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.15f, 0.92f, s.ticks == 480 ? -1.0 : 1.0, 1.2);
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", s.ticks == 480 ? "right" : "left", 16);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 8);
        } else if (s.ticks == 720) {
            StillHereNetworking.sendViewport(p, "IT'S MATCHING YOUR PACE ABOVE YOU.", 0xFFD8D0, 0, 75, 3.2f);
        } else if (s.ticks == 1320) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_BEHIND_EXHALE.get(), 1.2f, 0.70f, 0.0, 1.0);
            SoundDirector.playSfx(p, ModSounds.SFX_CEILING_SPLINTER.get(), 1.15f, 0.72f);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 8);
            StillHereNetworking.sendViewport(p, "THE BOARDS ARE CRACKING.", 0xFF9988, 0, 75, 4.2f);
        }
        if ((p.getZ() >= 43.0 && s.ticks >= 400) || s.ticks >= 1800) {
            s.jumpscareArmed = true;
            s.jumpscareCountdown = 0;
        }
    }

    private static void tickStaticClearing(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (s.jumpscareArmed) {
            s.jumpscareCountdown++;
            if (s.jumpscareCountdown == 8) {
                // All 5 compress around camera from every side with screaming CRT static detonation!
                for (int i = 0; i < 5; i++) {
                    double ang = (Math.PI * 2.0 * i) / 5.0;
                    BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(level);
                    if (bp != null) {
                        double sx = p.getX() + Math.cos(ang) * 1.9;
                        double sz = p.getZ() + Math.sin(ang) * 1.9;
                        float toward = (float) Math.toDegrees(Math.atan2(p.getZ() - sz, p.getX() - sx)) - 90.0F;
                        bp.moveTo(sx, p.getY(), sz, toward, 0.0F);
                        bp.setAnimState(BlankPlayerEntity.STATE_GRAB);
                        bp.setLifetimeTicks(28);
                        level.addFreshEntity(bp);
                    }
                }
                SoundDirector.playJumpscareSignature(p, "blank_player");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "blank_player", 22);
                StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "blank_player", 10);
                StillHereNetworking.syncStateWithTransient(p, d, 28, 3, 1.0f, 28, false, 0, 0, 0, false);
                StillHereNetworking.sendViewport(p, "ALL FIVE WERE RIGHT BEHIND YOU.", 0xFF2222, 0, 55, 7.5f);
            } else if (s.jumpscareCountdown >= 32) {
                finishJumpscareRealm(p, LethalityEngine.WORE_FACE, false, "THE RING CLOSED IN THE STATIC.");
            }
            return;
        }

        // Rhythmic 0.3s static-blink rotation rounds every 9 seconds (180 ticks) -> 10 tense rounds (~95 seconds!)
        if (s.ticks >= 120 && (s.ticks - 120) % 180 == 0) {
            s.stage++;
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_SNAP.get(), 1.3f, 0.96f);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_BEHIND_EXHALE.get(), 1.0f, 0.76f, (s.stage % 2 == 0) ? -1.3 : 1.3, 1.2);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 6);
            StillHereNetworking.syncStateWithTransient(p, d, 6, 2, 1.0f, 7, false, 0, 0, 0, false);
            if (s.stage == 4) {
                // Mid-clearing shock jumpscare flash right as all 5 close in!
                SoundDirector.playJumpscareSignature(p, "unseen");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "unseen", 13);
            }

            // Rounds 1-5: all 5 turn 36° closer toward center & creep slightly inward; Rounds 6-9: vanish one by one!
            if (s.stage >= 6 && !s.figures.isEmpty()) {
                UUID vanishId = s.figures.remove(s.figures.size() - 1);
                var vanished = level.getEntity(vanishId);
                if (vanished != null) vanished.discard();
            }
            for (UUID fid : s.figures) {
                var ent = level.getEntity(fid);
                if (ent instanceof BlankPlayerEntity bp) {
                    float newYaw = bp.getYRot() + 36.0F;
                    bp.setYRot(newYaw);
                    bp.setYHeadRot(newYaw);
                    bp.setYBodyRot(newYaw);
                    Vec3 towardCenter = new Vec3(0.5 - bp.getX(), 0, 0.5 - bp.getZ());
                    if (towardCenter.length() > 3.6) {
                        Vec3 step = towardCenter.normalize().scale(0.55);
                        bp.setPos(bp.getX() + step.x, bp.getY(), bp.getZ() + step.z);
                    }
                }
            }
            if (s.stage == 1) StillHereNetworking.sendViewport(p, "THEY TURNED.", 0xFFFFFF, 0, 65, 2.5f);
            else if (s.stage == 3) StillHereNetworking.sendViewport(p, "DON'T BREAK THE CIRCLE.", 0xFFE5E5, 0, 65, 3.2f);
            else if (s.stage == 5) StillHereNetworking.sendViewport(p, "ALL FIVE ARE LOOKING NOW.", 0xFFBBBB, 0, 65, 4.0f);
            else if (s.stage == 6) StillHereNetworking.sendViewport(p, "WHERE DID HE GO", 0xFFFFFF, 0, 60, 4.2f);
            else if (s.stage == 8) StillHereNetworking.sendViewport(p, "TURN AROUND", 0xFF8888, 0, 60, 5.2f);

            if (s.figures.isEmpty() || s.stage >= 10) {
                s.jumpscareArmed = true;
                s.jumpscareCountdown = 0;
            }
        }
    }

    // =========================================================================
    // #145 — THE BELOW (v1.6.0 14th Dimension — Structure-Triggered Flooded Cistern Catacomb!)
    // Entered naturally by descending into the far flooded tunnel of `flooded_cellar_well`
    // or via /stillhere teleport the_below / /stillhere force 145.
    // =========================================================================
    public static boolean enterTheBelow(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(THE_BELOW_DIM);
        if (dim == null) return false;
        StillHereSavedData data = StillHereSavedData.get(player.server);

        SoundDirector.playSfx(player, ModSounds.SFX_VOID_SLOSH.get(), 1.35f, 0.65f);
        SoundDirector.playSfx(player, ModSounds.SFX_SUB_DROP.get(), 1.3f, 0.72f);
        StillHereNetworking.syncStateWithTransient(player, data, 12, 2, 0.95f, 14, false, 0, 0, 0, false);

        int y0 = 1;
        RealmSession s = new RealmSession("the_below");
        clearAreaEntities(dim, new AABB(-14, -2, -6, 14, 14, 72));

        // 64-block flooded subterranean deepslate cistern corridor flanked by iron-bar cells!
        for (int z = -1; z <= 64; z++) {
            for (int x = -5; x <= 5; x++) {
                for (int y = y0 - 1; y <= y0 + 4; y++) {
                    boolean outerWall = Math.abs(x) == 5 || y == y0 - 1 || y == y0 + 4 || z == -1 || z == 64;
                    if (outerWall) {
                        BlockState st = (y == y0 - 1)
                                ? ((x == 0 || (x + z) % 7 == 0) ? ModBlocks.BLEEDING_COBBLE.get().defaultBlockState() : Blocks.DEEPSLATE_TILES.defaultBlockState())
                                : ((y == y0 + 4) ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : Blocks.MOSSY_STONE_BRICKS.defaultBlockState());
                        dim.setBlock(new BlockPos(x, y, z), st, 3);
                    } else {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            if (z >= 0 && z <= 63) {
                // Central black-water trench (x=0) flanked by narrow mossy-cobble walkways (x=-1, x=1)
                dim.setBlock(new BlockPos(0, y0, z), ModBlocks.VOID_LIQUID.get().defaultBlockState(), 3);
                dim.setBlock(new BlockPos(-1, y0, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(1, y0, z), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);

                // Side iron-bar alcoves at x=-2 and x=2, divided into prison cells every 8 blocks
                boolean divider = (z % 8 == 0);
                for (int y = y0; y <= y0 + 3; y++) {
                    if (divider) {
                        dim.setBlock(new BlockPos(-4, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(-3, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(-2, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(2, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(3, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(4, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                    } else if (y <= y0 + 2) {
                        dim.setBlock(new BlockPos(-2, y, z), Blocks.IRON_BARS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(2, y, z), Blocks.IRON_BARS.defaultBlockState(), 3);
                    } else {
                        dim.setBlock(new BlockPos(-2, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                        dim.setBlock(new BlockPos(2, y, z), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
                    }
                }
                // Ceiling flicker lamps + subtle walkway soul lanterns for readable horror lighting
                if (z >= 4 && z <= 60 && z % 8 == 4) {
                    BlockPos lp = new BlockPos(0, y0 + 4, z);
                    dim.setBlock(lp, ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
                    s.lamps.add(lp);
                    dim.setBlock(new BlockPos((z % 16 == 4) ? -1 : 1, y0 + 1, z),
                            Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
                }
            }
        }

        // Connect all iron bars cleanly to their deepslate pillars!
        SafePlacementHelper.refreshBlockConnections(dim, new BlockPos(-5, y0, -1), new BlockPos(5, y0 + 4, 64));

        // Glowing exit door at the far end (z=63)
        dim.setBlock(new BlockPos(0, y0, 62), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(0, y0 + 1, 63), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        dim.setBlock(new BlockPos(0, y0 + 2, 63), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        dim.setBlock(new BlockPos(0, y0 + 3, 62), Blocks.GLOWSTONE.defaultBlockState(), 3);

        // Motionless silhouettes standing inside the iron-bar cells watching you pass!
        int[][] watchers = {{-3, 12}, {3, 20}, {-3, 36}, {3, 44}};
        for (int i = 0; i < watchers.length; i++) {
            int wx = watchers[i][0];
            int wz = watchers[i][1];
            float faceYaw = wx < 0 ? -90.0F : 90.0F;
            if (i % 2 == 0) {
                var o = ModEntities.OUTLINE.get().create(dim);
                if (o != null) {
                    o.moveTo(wx + 0.5, y0, wz + 0.5, faceYaw, 0.0F);
                    o.setLifetimeTicks(2200);
                    dim.addFreshEntity(o);
                    s.figures.add(o.getUUID());
                }
            } else {
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(dim);
                if (bp != null) {
                    bp.moveTo(wx + 0.5, y0, wz + 0.5, faceYaw, 0.0F);
                    bp.setWhiteoutChaser(false);
                    bp.setNoAi(true);
                    dim.addFreshEntity(bp);
                    s.figures.add(bp.getUUID());
                }
            }
        }

        ServerPlayer moved = warpTo(player, dim, 1.5, y0 + 1.0, 2.0, 0.0F, 0.0F, "the_below");
        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "black_water");
        StillHereNetworking.sendViewport(moved, "YOU SHOULDN'T HAVE CLIMBED DOWN.", 0xFFD8D8, 0, 85, 3.2f);
        StillHereNetworking.sendFakeSubtitle(moved, "Something watches from behind the iron bars", 0, 0, 1, 80);
        data.addJournalNote("The flooded cellar well dropped straight into an endless iron-barred cistern below the world.");
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    private static void tickTheBelow(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (s.jumpscareArmed) {
            s.jumpscareCountdown++;
            if (s.jumpscareCountdown == 8) {
                SoundDirector.playJumpscareSignature(p, "seen");
                StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "seen", 20);
                StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "seen", 10);
                StillHereNetworking.syncStateWithTransient(p, d, 26, 2, 1.0f, 26, false, 0, 0, 0, false);
                StillHereNetworking.sendViewport(p, "THE CELLS ARE EMPTY NOW.", 0xFF2222, 0, 55, 7.5f);
            } else if (s.jumpscareCountdown >= 28) {
                finishJumpscareRealm(p, LethalityEngine.LEFT_IN_DARK, false, "THE CISTERN KEPT YOU DOWN BELOW.");
            }
            return;
        }

        // Reached the glowing exit door at z >= 60.5 -> climactic lunge flash & escape back to Overworld!
        if (p.getZ() >= 60.5) {
            SESSIONS.remove(p.getUUID());
            SoundDirector.playJumpscareSignature(p, "unseen");
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "unseen", 14);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 8);
            StillHereNetworking.sendViewport(p, "DON'T GO BACK DOWN THAT WELL.", 0xFFE6E6, 0, 95, 3.0f);
            d.addTerror(16.0);
            DimensionEventController.returnToOrigin(p, false);
            return;
        }

        // Timed dread beats & mid-cistern scares!
        if (s.ticks == 140) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_BEHIND_EXHALE.get(), 1.15f, 0.72f, -1.2, 1.1);
            StillHereNetworking.sendViewport(p, "DON'T STOP BESIDE THE BARS.", 0xE6E0EA, 0, 75, 2.6f);
        } else if (s.ticks == 340 || s.ticks == 780) {
            // Sudden cell watcher disappears + peripheral shadow dart + iron clang
            if (!s.figures.isEmpty()) {
                UUID fid = s.figures.remove(0);
                var ent = level.getEntity(fid);
                if (ent != null) {
                    level.sendParticles(ParticleTypes.ASH, ent.getX(), ent.getY() + 1.1, ent.getZ(), 18, 0.3, 0.7, 0.3, 0.02);
                    ent.discard();
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.25f, 0.72f);
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", s.ticks == 340 ? "left" : "right", 16);
            StillHereNetworking.sendClientUi(p, "CAMERA_PUNCH", "", 7);
            StillHereNetworking.sendFakeSubtitle(p, "Iron bars rattle violently behind you", 0, 0, -1, 55);
        } else if (s.ticks == 560) {
            // Mid-cistern UNSEEN flash right down the walkway!
            var u = ModEntities.UNSEEN.get().create(level);
            if (u != null) {
                u.moveTo(0.5, 2.0, Math.min(58.0, p.getZ() + 13.0), 180.0F, 0.0F);
                u.setLifetimeTicks(26);
                level.addFreshEntity(u);
            }
            SoundDirector.playJumpscareSignature(p, "unseen");
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "unseen", 12);
            StillHereNetworking.sendViewport(p, "ONE OF THE CELLS IS OPEN.", 0xFF8888, 0, 70, 4.2f);
        } else if (s.ticks == 1040) {
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.25f, 0.88f, 1.0, 1.3);
            StillHereNetworking.sendClientUi(p, "EDGE_HANDS", "", 120);
            StillHereNetworking.sendViewport(p, "RUN TO THE DOOR.", 0xFF4444, 0, 75, 5.0f);
        }

        // Pop ceiling flicker lamps behind player every 155 ticks
        if (s.ticks >= 120 && (s.ticks - 120) % 155 == 0 && s.poppedCount < s.lamps.size()) {
            BlockPos lp = s.lamps.get(s.poppedCount++);
            level.setBlock(lp, Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            SoundDirector.playSfx(p, ModSounds.SFX_LAMP_POP.get(), 1.25f, 0.78f);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_VOID_SLOSH.get(), 1.1f, 0.80f, 0.0, 1.5);
        }

        if (s.ticks >= 1700) {
            s.jumpscareArmed = true;
            s.jumpscareCountdown = 0;
            SoundDirector.triggerDeadAir(p, 16);
        }
    }

    private static void finishJumpscareRealm(ServerPlayer p, ResourceKey<net.minecraft.world.damagesource.DamageType> dmgType, boolean ignoredWarn, String msg) {
        SESSIONS.remove(p.getUUID());
        boolean killed = LethalityEngine.resolveCatch(p, dmgType, false, ignoredWarn, msg);
        if (!killed) {
            DimensionEventController.returnToOrigin(p, false);
        }
    }

    // --- 5 Nostalgic Memory Realms Tick Logic (v1.4.0: rewards 15-25s stillness, then lets player linger ~60-110s freely!) ---
    private static void tickTreehouse(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (handleMemoryProvocationTick(level, p, d, s)) return;
        s.peacefulTicks++;
        if (s.peacefulTicks == 140) {
            StillHereNetworking.sendViewport(p, "\"you swore there was plenty of daylight left.\"", 0xFFEAC2, 0, 110, 0.0f);
        } else if (s.peacefulTicks == 300) {
            if (s.friendUuid != null && level.getEntity(s.friendUuid) instanceof OldFriendEntity f) {
                level.sendParticles(ParticleTypes.END_ROD, f.getX(), f.getY() + 1.2, f.getZ(), 24, 0.5, 0.8, 0.5, 0.02);
                f.discard();
            }
            StillHereNetworking.sendViewport(p, "\"we'll finish the roof tomorrow.\"", 0xFFE4B8, 0, 105, 0.0f);
        }
        if (!s.rewardGranted && s.peacefulTicks >= 420) {
            ItemStack plank = new ItemStack(com.stillhere.core.ModItems.KEEPSAKE_UNFINISHED_PLANK.get());
            grantMemoryReward(p, d, s, -8.0, -4.0, 20L * 60L * 5L, plank,
                    "stay as long as you like. sneak 3s whenever you're ready to head back.");
        }
        checkMemoryLingerExit(p, s, 1900, "you kept the afternoon warm a little longer.");
    }

    private static void tickLastCampfire(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (handleMemoryProvocationTick(level, p, d, s)) return;
        if (s.ticks % 12 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, 0.5, 2.0, 0.5, 3, 2.5, 1.0, 2.5, 0.008);
        }
        if (p.position().distanceTo(new Vec3(0.5, 1.0, 0.5)) < 8.0) {
            s.peacefulTicks += p.isShiftKeyDown() ? 2 : 1;
        }
        if (s.peacefulTicks == 130) {
            StillHereNetworking.sendViewport(p, "\"nobody knew that night was the last one.\"", 0xF5DFC4, 0, 105, 0.0f);
        } else if (s.peacefulTicks == 300) {
            StillHereNetworking.sendViewport(p, "\"everyone just had to go home.\"", 0xE6D8CC, 0, 105, 0.0f);
        }
        if (!s.rewardGranted && s.peacefulTicks >= 420) {
            grantMemoryReward(p, d, s, -8.0, -6.0, 20L * 60L * 5L, null,
                    "rest by the fire as long as you want. sneak 3s whenever you're ready to leave.");
        }
        if (s.ticks == 1720) {
            level.setBlock(new BlockPos(0, 1, 0), Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false), 3);
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, 0.5, 1.5, 0.5, 16, 0.25, 0.4, 0.25, 0.02);
        }
        checkMemoryLingerExit(p, s, 1900, "the embers cooled gently.");
    }

    private static void tickUnpackedBedroom(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (handleMemoryProvocationTick(level, p, d, s)) return;
        if (s.ticks % 15 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, 0.5, 2.6, 2.0, 4, 1.8, 0.9, 1.8, 0.005);
        }
        s.peacefulTicks++;
        if (s.peacefulTicks == 150) {
            StillHereNetworking.sendViewport(p, "\"it always felt bigger before everything got packed.\"", 0xFFEAD0, 0, 110, 0.0f);
        } else if (s.peacefulTicks == 320) {
            StillHereNetworking.sendViewport(p, "\"the tape marks on the wall never really faded.\"", 0xF5DEC4, 0, 105, 0.0f);
        }
        if (!s.rewardGranted && s.peacefulTicks >= 420) {
            ItemStack keepsake = new ItemStack(com.stillhere.core.ModItems.KEEPSAKE_LEFT_BEHIND.get());
            grantMemoryReward(p, d, s, -8.0, -4.0, 20L * 60L * 5L, keepsake,
                    "linger in the sunbeams as long as you like. sneak 3s to return.");
        }
        checkMemoryLingerExit(p, s, 1900, "sunlight still warms the empty floorboards.");
    }

    private static void tickQuietPier(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (handleMemoryProvocationTick(level, p, d, s)) return;
        // Gentle skipping-stone ripple beside the pier every ~4s!
        if (s.ticks % 80 == 20) {
            double rx = 3.5 + (s.ticks % 160 == 20 ? 1.5 : -0.5);
            double rz = 11.0 + (s.ticks % 240) * 0.02;
            for (int i = 0; i < 12; i++) {
                double a = (Math.PI * 2.0 * i) / 12.0;
                level.sendParticles(ParticleTypes.SPLASH, rx + Math.cos(a) * 0.9, 1.05, rz + Math.sin(a) * 0.9, 1, 0, 0, 0, 0);
            }
            SoundDirector.playSfx(p, SoundEvents.FISHING_BOBBER_SPLASH, 0.45f, 1.35f);
            StillHereNetworking.sendFakeSubtitle(p, "A stone skips across the still water", 0.8, 0, 1, 55);
        }
        if (p.getZ() >= 5.0) {
            s.peacefulTicks++;
        }
        if (s.peacefulTicks == 130) {
            StillHereNetworking.sendViewport(p, "\"we stayed until the sky turned dark.\"", 0xF5DCE4, 0, 105, 0.0f);
        } else if (s.peacefulTicks == 300) {
            StillHereNetworking.sendViewport(p, "\"you don't have to hurry back.\"", 0xFFE8D8, 0, 105, 0.0f);
        }
        // ~23s quiet stillness (460 ticks) -> 10-minute Corruption pause + free lingering up to ~105s!
        if (!s.rewardGranted && s.peacefulTicks >= 460) {
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.75f, 0.95f);
            grantMemoryReward(p, d, s, -10.0, -7.0, 20L * 60L * 10L, null,
                    "Corruption hushed for 10 minutes. sneak 3s whenever you're ready to head home.");
        }
        checkMemoryLingerExit(p, s, 2100, "the dusk water still holds the sky.");
    }

    private static void tickOldSwing(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (handleMemoryProvocationTick(level, p, d, s)) return;
        if (p.getY() < 55.0) {
            p.teleportTo(0.5, 68.0, -4.5);
            return;
        }
        if (s.ticks % 20 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, 1.0, 69.0, 2.0, 4, 2.2, 0.9, 2.2, 0.008);
        }
        s.peacefulTicks++;
        if (s.peacefulTicks == 140) {
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.7f, 1.08f);
            StillHereNetworking.sendViewport(p, "\"i kept your spot saved.\"", 0xFFF2CC, 0, 105, 0.0f);
        } else if (s.peacefulTicks == 310) {
            StillHereNetworking.sendViewport(p, "\"whenever you feel tired, it's still here.\"", 0xFFEED2, 0, 105, 0.0f);
        }
        if (!s.rewardGranted && s.peacefulTicks >= 440) {
            grantMemoryReward(p, d, s, -10.0, -6.0, 20L * 60L * 8L, null,
                    "take a breather as long as you need. sneak 3s whenever you're ready to go back.");
        }
        checkMemoryLingerExit(p, s, 2100, "the swing still sways gently in the wind.");
    }

    private static void grantMemoryReward(ServerPlayer p, StillHereSavedData d, RealmSession s,
                                          double guiltDelta, double acheDelta,
                                          long pauseTicks, ItemStack keepsake, String prompt) {
        s.rewardGranted = true;
        d.addGuilt(guiltDelta, null);
        d.addAche(acheDelta);
        d.addTerror(-10.0);
        d.incrementEmpathyCount();
        d.pauseCorruptionFor(p.server.overworld().getGameTime(), pauseTicks);
        if (keepsake != null && !p.getInventory().add(keepsake)) {
            p.drop(keepsake, false);
        }
        SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.85f, 1.0f);
        StillHereNetworking.sendViewport(p, prompt, 0xFFF4DC, 3, 125, 0.0f);
    }

    private static void checkMemoryLingerExit(ServerPlayer p, RealmSession s, int maxTicks, String farewell) {
        if (s.rewardGranted) {
            if (p.isShiftKeyDown()) {
                s.sneakExitTicks++;
                if (s.sneakExitTicks >= 60) {
                    SESSIONS.remove(p.getUUID());
                    SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.75f, 0.96f);
                    StillHereNetworking.sendViewport(p, farewell, 0xFFF4DC, 3, 105, 0.0f);
                    DimensionEventController.returnToOrigin(p, false);
                    return;
                }
            } else {
                s.sneakExitTicks = 0;
            }
        }
        if (s.ticks >= maxTicks) {
            SESSIONS.remove(p.getUUID());
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.75f, 0.96f);
            StillHereNetworking.sendViewport(p, farewell, 0xFFF4DC, 3, 105, 0.0f);
            DimensionEventController.returnToOrigin(p, false);
        }
    }

    private static boolean handleMemoryProvocationTick(ServerLevel level, ServerPlayer p, StillHereSavedData d, RealmSession s) {
        if (!s.provoked) return false;
        s.provokeTicks++;
        if (s.provokeTicks >= 34) {
            SESSIONS.remove(p.getUUID());
            boolean killed = LethalityEngine.resolveCatch(p, LethalityEngine.BROKE_PROMISE, true, false, "YOU BROKE IT TOO.");
            if (!killed) {
                SoundDirector.playTrack(p, "did_you_mean_to");
                DimensionEventController.returnToOrigin(p, false);
            }
        }
        return true;
    }

    public static void onMemoryRealmBlockBreak(ServerPlayer sp) {
        RealmSession s = SESSIONS.get(sp.getUUID());
        if (s == null || s.provoked) return;
        boolean isMemory = switch (s.kind) {
            case "treehouse", "last_campfire", "unpacked_bedroom", "quiet_pier", "old_swing" -> true;
            default -> false;
        };
        if (!isMemory) return;

        s.provoked = true;
        s.provokeTicks = 0;
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        sp.serverLevel().setWeatherParameters(0, 20 * 120, true, false);
        SoundDirector.triggerDeadAir(sp, 30);
        SoundDirector.playSfx(sp, ModSounds.SFX_CEILING_SPLINTER.get(), 1.15f, 0.72f);
        StillHereNetworking.syncStateWithTransient(sp, data, 28, 2, 1.0f, 34, false, 0, 0, 0, false);
        StillHereNetworking.sendViewport(sp, "YOU BROKE IT TOO.", 0xFF3333, 0, 70, 6.5f);
        data.addGuilt("old_swing".equals(s.kind) ? 30.0 : 25.0, "destroyed a memory in " + s.kind);
        data.addTerror(25.0);
        StillHereNetworking.syncState(sp, data);
    }

    private static void spawnDisplayItem(ServerLevel dim, double x, double y, double z, ItemStack stack) {
        ItemEntity ie = new ItemEntity(dim, x, y, z, stack);
        ie.setPickUpDelay(32767);
        ie.setUnlimitedLifetime();
        dim.addFreshEntity(ie);
    }

    private static void clearAreaEntities(ServerLevel dim, AABB box) {
        for (var e : dim.getEntities((net.minecraft.world.entity.Entity) null, box, ent -> !(ent instanceof ServerPlayer))) {
            e.discard();
        }
    }

    private ExtendedRealmsController() {
    }
}
