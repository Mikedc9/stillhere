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
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Orchestrates all 3 brand-new v1.1.0 isolated teleport setpiece dimensions:
 * - Event #101: The Old House (stillhere:old_house) — nostalgic twilight cabin + sitting dog waiting at door
 * - Event #102: Zero Light (stillhere:zero_light) — pitch-black flooded subterranean hunting maze
 * - Event #103: Before It Loaded (stillhere:before_loaded) — 3x48 Alpha neon-grass bridge dissolving behind your heels
 */
public final class DimensionEventController {
    public static final ResourceKey<Level> OLD_HOUSE_DIM = dimKey("old_house");
    public static final ResourceKey<Level> ZERO_LIGHT_DIM = dimKey("zero_light");
    public static final ResourceKey<Level> BEFORE_LOADED_DIM = dimKey("before_loaded");

    private static final String OLD_HOUSE_DOG_TAG = "stillhere_old_house_dog";

    private static class Session {
        String kind; // old_house | zero_light | before_loaded
        int ticks = 0;
        int peacefulTicks = 0;
        boolean rewardGranted = false;
        int sneakExitTicks = 0;
        boolean shownDogText1 = false;
        boolean shownDogText2 = false;
        boolean shownDogText3 = false;
        boolean provoked = false;
        int provokeTicks = 0;
        int poppedLamps = 0;
        int vanishedZ = -2;
        UUID hunterUuid = null;
        final List<BlockPos> torches = new ArrayList<>();
        final List<BlockPos> lamps = new ArrayList<>();
    }

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private static ResourceKey<Level> dimKey(String path) {
        return ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, path));
    }

    public static boolean isStillHereDimension(ResourceKey<Level> dim) {
        return dim.location().getNamespace().equals(StillHereMod.MOD_ID);
    }

    static void saveReturnAnchorIfNeeded(ServerPlayer player, StillHereSavedData data) {
        if (!isStillHereDimension(player.serverLevel().dimension())) {
            String dimStr = player.serverLevel().dimension().location().toString();
            var prof = data.getProfile(player);
            prof.setTeleportReturn(dimStr, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            data.setWhiteoutReturn(dimStr, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            data.setDirty();
        }
    }

    /**
     * Clean Mid-Teleport Persistence: if the player logs out or crashes inside ANY stillhere:* dimension,
     * safely restore them to their saved origin coordinates (solid-ground checked) with zero permanent stranding!
     */
    public static void handleRelogInStillHereDimension(ServerPlayer player, StillHereSavedData data) {
        SESSIONS.remove(player.getUUID());
        ExtendedRealmsController.clearSession(player.getUUID());
        StillHereNetworking.sendClientUi(player, "CLEAR_TRANSIENT", "", 0);
        boolean ok = returnToOrigin(player, false);
        if (ok) {
            StillHereNetworking.sendFakeSubtitle(player, "You drifted back while the screen was dark", 0, 0, 0, 85);
        }
    }

    // Delegation for all 9 new v1.2.0 teleport realms (#119-#127)
    public static boolean enterNarrowHall(ServerPlayer player) { return ExtendedRealmsController.enterNarrowHall(player); }
    public static boolean enterEndlessBasement(ServerPlayer player) { return ExtendedRealmsController.enterEndlessBasement(player); }
    public static boolean enterAttic(ServerPlayer player) { return ExtendedRealmsController.enterAttic(player); }
    public static boolean enterStaticClearing(ServerPlayer player) { return ExtendedRealmsController.enterStaticClearing(player); }
    public static boolean enterTreehouse(ServerPlayer player) { return ExtendedRealmsController.enterTreehouse(player); }
    public static boolean enterLastCampfire(ServerPlayer player) { return ExtendedRealmsController.enterLastCampfire(player); }
    public static boolean enterUnpackedBedroom(ServerPlayer player) { return ExtendedRealmsController.enterUnpackedBedroom(player); }
    public static boolean enterQuietPier(ServerPlayer player) { return ExtendedRealmsController.enterQuietPier(player); }
    public static boolean enterOldSwing(ServerPlayer player) { return ExtendedRealmsController.enterOldSwing(player); }
    public static boolean enterTheBelow(ServerPlayer player) { return ExtendedRealmsController.enterTheBelow(player); }

    public static boolean returnToOrigin(ServerPlayer player, boolean giveBetaGrassProof) {
        SESSIONS.remove(player.getUUID());
        ExtendedRealmsController.clearSession(player.getUUID());
        StillHereSavedData data = StillHereSavedData.get(player.server);
        var prof = data.getProfile(player);
        ServerLevel targetLevel = player.server.getLevel(Level.OVERWORLD);
        double rx = 0.5, ry = 80.0, rz = 0.5;
        float yaw = 0.0F, pitch = 0.0F;

        if (prof.hasTeleportReturn()) {
            ResourceLocation dimRl = ResourceLocation.tryParse(prof.getReturnDim());
            if (dimRl != null) {
                ServerLevel saved = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimRl));
                if (saved != null && !isStillHereDimension(saved.dimension())) targetLevel = saved;
            }
            rx = prof.getReturnX();
            ry = prof.getReturnY();
            rz = prof.getReturnZ();
            yaw = prof.getReturnYaw();
            pitch = prof.getReturnPitch();
            prof.clearTeleportReturn();
            data.setDirty();
        } else if (data.hasWhiteoutReturn()) {
            ResourceLocation dimRl = ResourceLocation.tryParse(data.getWhiteoutReturnDim());
            if (dimRl != null) {
                ServerLevel saved = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimRl));
                if (saved != null && !isStillHereDimension(saved.dimension())) targetLevel = saved;
            }
            rx = data.getWhiteoutReturnX();
            ry = data.getWhiteoutReturnY();
            rz = data.getWhiteoutReturnZ();
            yaw = data.getWhiteoutReturnYaw();
            pitch = data.getWhiteoutReturnPitch();
            data.clearWhiteoutReturn();
        } else if (targetLevel != null) {
            BlockPos sp = prof.getAnchorOr(data.getAnchorOr(targetLevel.getSharedSpawnPos()));
            rx = sp.getX() + 0.5;
            ry = sp.getY();
            rz = sp.getZ() + 0.5;
        }
        if (targetLevel == null) return false;

        // Solid-ground & headroom safety check so returning NEVER drops the player inside stone or void!
        BlockPos safePos = SafePlacementHelper.findSafeGround(targetLevel, BlockPos.containing(rx, ry, rz), 8);
        rx = safePos.getX() + 0.5;
        ry = safePos.getY();
        rz = safePos.getZ() + 0.5;

        DimensionTransition transition = new DimensionTransition(
                targetLevel, new Vec3(rx, ry, rz), Vec3.ZERO, yaw, pitch, DimensionTransition.DO_NOTHING);
        ServerPlayer returned = (ServerPlayer) player.changeDimension(transition);
        if (returned == null) returned = player;

        if (giveBetaGrassProof) {
            BlockPos under = BlockPos.containing(rx, ry - 0.5, rz);
            if (!targetLevel.getBlockState(under).is(Blocks.BEDROCK)) {
                targetLevel.setBlock(under, ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
            }
        }
        StillHereNetworking.sendClientUi(returned, "CLEAR_TRANSIENT", "", 0);
        StillHereNetworking.syncState(returned, data);
        return true;
    }

    // =========================================================================
    // EVENT #101 — THE OLD HOUSE (Old House + Sitting Dog)
    // =========================================================================
    public static boolean enterOldHouse(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(OLD_HOUSE_DIM);
        if (dim == null) return false;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        saveReturnAnchorIfNeeded(player, data);
        data.setActiveTeleportKind("old_house");
        data.visitRealm("old_house");
        data.setEvent101Fired(true);

        // Soft muted tape click (no loud jump)
        SoundDirector.playSfx(player, ModSounds.SFX_TAPE_SKIP.get(), 0.75f, 0.9f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 1, 0.25f, 8, false, 0, 0, 0, false);

        // Build nostalgic oak & cobblestone island house around (0, 1, 0)
        int y0 = 1;
        Session s = new Session();
        s.kind = "old_house";

        // Clear any old wolves/entities in the arena
        for (var e : dim.getEntitiesOfClass(Wolf.class, new AABB(-24, -4, -24, 24, 24, 24))) e.discard();
        for (var e : dim.getEntitiesOfClass(BlankPlayerEntity.class, new AABB(-24, -4, -24, 24, 24, 24))) e.discard();
        for (var e : dim.getEntitiesOfClass(NullChunkEntity.class, new AABB(-24, -4, -24, 24, 24, 24))) e.discard();

        // Flat Alpha grass yard + wooden fence ring
        for (int x = -14; x <= 14; x++) {
            for (int z = -14; z <= 14; z++) {
                dim.setBlock(new BlockPos(x, y0 - 1, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                for (int y = y0; y <= y0 + 7; y++) dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                if (Math.abs(x) == 13 || Math.abs(z) == 13) {
                    dim.setBlock(new BlockPos(x, y0, z), Blocks.OAK_FENCE.defaultBlockState(), 3);
                }
            }
        }
        // Cobblestone path to front door
        for (int z = -9; z <= -3; z++) {
            dim.setBlock(new BlockPos(0, y0 - 1, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        SafePlacementHelper.refreshBlockConnections(dim, new BlockPos(-14, y0, -14), new BlockPos(14, y0 + 2, 14));

        // Nostalgic 9x5x9 oak & cobble house (x=-4..4, z=-3..5)
        for (int x = -4; x <= 4; x++) {
            for (int y = y0; y <= y0 + 5; y++) {
                for (int z = -3; z <= 5; z++) {
                    boolean shell = x == -4 || x == 4 || z == -3 || z == 5 || y == y0 + 5;
                    if (y == y0 && (x == -4 || x == 4 || z == -3 || z == 5)) {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.COBBLESTONE.defaultBlockState(), 3);
                    } else if (shell) {
                        dim.setBlock(new BlockPos(x, y, z), (y == y0 + 5 ? Blocks.COBBLESTONE : Blocks.OAK_PLANKS).defaultBlockState(), 3);
                    } else {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
            for (int z = -2; z <= 4; z++) {
                dim.setBlock(new BlockPos(x, y0 - 1, z), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
        }
        // Closed oak front door at (0, y0, -3)
        dim.setBlock(new BlockPos(0, y0, -3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        dim.setBlock(new BlockPos(0, y0 + 1, -3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        // Glass windows
        dim.setBlock(new BlockPos(-2, y0 + 1, -3), Blocks.GLASS.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(2, y0 + 1, -3), Blocks.GLASS.defaultBlockState(), 3);

        // Interior: dusty crafting table, empty furnace, crooked oak staircase, pale poster squares, warm torches
        dim.setBlock(new BlockPos(-3, y0, 3), Blocks.CRAFTING_TABLE.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(-3, y0, 4), Blocks.FURNACE.defaultBlockState(), 3);
        // Crooked staircase along east wall
        dim.setBlock(new BlockPos(3, y0, 2), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 3);
        dim.setBlock(new BlockPos(3, y0 + 1, 3), Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH), 3);
        dim.setBlock(new BlockPos(3, y0 + 2, 4), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        // Pale poster-mark squares on plank wall
        dim.setBlock(new BlockPos(-1, y0 + 2, 5), Blocks.WHITE_TERRACOTTA.defaultBlockState(), 3);
        dim.setBlock(new BlockPos(1, y0 + 2, 5), Blocks.LIGHT_GRAY_TERRACOTTA.defaultBlockState(), 3);
        // Warm flickering wall torches properly attached to solid walls (zero floating torches!)
        BlockPos[] tPos = {
                new BlockPos(-3, y0 + 2, -2), new BlockPos(3, y0 + 2, -2),
                new BlockPos(-3, y0 + 2, 4), new BlockPos(2, y0 + 2, 4),
                new BlockPos(-1, y0 + 1, -4), new BlockPos(1, y0 + 1, -4)
        };
        Direction[] tFacings = {
                Direction.EAST, Direction.WEST,
                Direction.EAST, Direction.NORTH,
                Direction.NORTH, Direction.NORTH
        };
        for (int i = 0; i < tPos.length; i++) {
            dim.setBlock(tPos[i], Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, tFacings[i]), 3);
            s.torches.add(tPos[i]);
        }
        // Hanging ceiling lantern inside the living room (attached to y0+5 roof)
        dim.setBlock(new BlockPos(0, y0 + 4, 1), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 3);
        // Empty bowl on floor beside the dog
        ItemEntity bowl = new ItemEntity(dim, -1.2, y0 + 0.1, 0.8, new ItemStack(Items.BOWL));
        bowl.setPickUpDelay(32767);
        bowl.setUnlimitedLifetime();
        dim.addFreshEntity(bowl);

        // Classic tamed wolf sitting silently on wooden floor staring straight at the closed front door!
        Wolf dog = EntityType.WOLF.create(dim);
        if (dog != null) {
            dog.moveTo(0.5, y0, 1.0, 180.0F, 0.0F);
            dog.setTame(true, false);
            dog.setOwnerUUID(player.getUUID());
            dog.setOrderedToSit(true);
            dog.setInSittingPose(true);
            dog.setPersistenceRequired();
            dog.addTag(OLD_HOUSE_DOG_TAG);
            dim.addFreshEntity(dog);
        }

        // Teleport player onto front path looking toward the house
        DimensionTransition tr = new DimensionTransition(dim, new Vec3(0.5, y0, -8.5), Vec3.ZERO, 0.0F, 0.0F, DimensionTransition.DO_NOTHING);
        ServerPlayer moved = (ServerPlayer) player.changeDimension(tr);
        if (moved == null) moved = player;

        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "porch_dog");
        StillHereNetworking.sendFakeSubtitle(moved, "Warm air from an old oak house", 0, 0, 1, 80);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // EVENT #102 — ZERO LIGHT (v1.7.0 Repeating, Turning Labyrinth from zero_light_corridor.nbt!)
    // =========================================================================
    public static boolean enterZeroLight(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(ZERO_LIGHT_DIM);
        if (dim == null) return false;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        saveReturnAnchorIfNeeded(player, data);
        data.setActiveTeleportKind("zero_light");
        data.visitRealm("zero_light");
        data.setEvent102Fired(true);

        SoundDirector.playSfx(player, ModSounds.SFX_FUSE_POP.get(), 1.25f, 0.85f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 2, 0.95f, 10, false, 0, 0, 0, false);

        int y0 = 1;
        Session s = new Session();
        s.kind = "zero_light";

        for (var e : dim.getEntitiesOfClass(NullChunkEntity.class, new AABB(-40, -4, -20, 90, 20, 80))) e.discard();

        // Build a disorienting 3x3 hub repeating labyrinth stamped directly from `stillhere:zero_light_corridor`
        // (each corridor segment is 4x5x27 with 2x3 interior walkway + redstone wall torches; hub stride = 24 blocks)
        var templateOpt = dim.getStructureManager().get(
                ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "zero_light_corridor"));

        boolean[][] connSouth = new boolean[3][3];
        boolean[][] connEast = new boolean[3][3];
        // Twisting, looping maze with multiple turns & branches so players genuinely get lost!
        connSouth[0][0] = true; connSouth[0][1] = true;
        connSouth[1][0] = true; connSouth[1][1] = true;
        connSouth[2][0] = true; connSouth[2][1] = true;
        // Intentionally wall off (0,0)->(1,0) so you must navigate deeper turns & loops!
        connEast[0][1] = true; connEast[1][1] = true;
        connEast[1][0] = true;
        connEast[0][2] = true; connEast[1][2] = true;

        if (templateOpt.isPresent()) {
            var tpl = templateOpt.get();
            StructurePlaceSettings nsSettings = new StructurePlaceSettings()
                    .setRotation(Rotation.NONE).setIgnoreEntities(true)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            StructurePlaceSettings ewSettings = new StructurePlaceSettings()
                    .setRotation(Rotation.COUNTERCLOCKWISE_90).setIgnoreEntities(true)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);
            StructurePlaceSettings westSpurSettings = new StructurePlaceSettings()
                    .setRotation(Rotation.CLOCKWISE_90).setIgnoreEntities(true)
                    .setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING);

            for (int gx = 0; gx < 3; gx++) {
                for (int gz = 0; gz < 3; gz++) {
                    if (gz < 2 && connSouth[gx][gz]) {
                        BlockPos p = new BlockPos(gx * 24, y0, gz * 24 + 1);
                        tpl.placeInWorld(dim, p, p, nsSettings, dim.getRandom(), 2);
                    }
                    if (gx < 2 && connEast[gx][gz]) {
                        BlockPos p = new BlockPos(gx * 24 + 1, y0, gz * 24 + 3);
                        tpl.placeInWorld(dim, p, p, ewSettings, dim.getRandom(), 2);
                    }
                }
            }
            // Two deceptive dead-end corridor spurs so players turn down them and have to turn back!
            BlockPos westSpur = new BlockPos(2, y0, 24);
            tpl.placeInWorld(dim, westSpur, westSpur, westSpurSettings, dim.getRandom(), 2);
            BlockPos eastSpur = new BlockPos(2 * 24 + 1, y0, 3);
            tpl.placeInWorld(dim, eastSpur, eastSpur, ewSettings, dim.getRandom(), 2);

            // Seal the dead-end tips cleanly with stone bricks & a fake WRONG_DOOR trap on the west spur
            for (int dy = 1; dy <= 3; dy++) {
                for (int dz = 24; dz <= 27; dz++) {
                    dim.setBlock(new BlockPos(-24, y0 + dy, dz), Blocks.CRACKED_STONE_BRICKS.defaultBlockState(), 2);
                }
                for (int dz = 0; dz <= 3; dz++) {
                    dim.setBlock(new BlockPos(74, y0 + dy, dz), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 2);
                }
            }
            dim.setBlock(new BlockPos(-23, y0 + 1, 25), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                    .setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 2);
            dim.setBlock(new BlockPos(-23, y0 + 2, 25), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                    .setValue(DoorBlock.FACING, Direction.EAST).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
            WorldSignHelper.placeSign(dim, new BlockPos(72, y0 + 1, 1), 4, "", "WRONG WAY", "TURN AROUND", "");
        } else {
            // Safe fallback if template missing
            buildCorridorBox(dim, 0, y0 + 1, 0, 51, y0 + 4, 51);
        }

        // Build clean matching weathered stone-brick 4x5x4 junction hubs at all 9 grid corners
        // (eliminates any bedrock end-caps from the template and opens clean 2x3 doorways along connected edges!)
        for (int gx = 0; gx < 3; gx++) {
            for (int gz = 0; gz < 3; gz++) {
                boolean openN = gz > 0 && connSouth[gx][gz - 1];
                boolean openS = gz < 2 && connSouth[gx][gz];
                boolean openW = (gx > 0 && connEast[gx - 1][gz]) || (gx == 0 && gz == 1); // west dead-end spur at (0,1)
                boolean openE = (gx < 2 && connEast[gx][gz]) || (gx == 2 && gz == 0);     // east dead-end spur at (2,0)
                buildZeroLightHub(dim, gx * 24, y0, gz * 24, openN, openS, openW, openE);
            }
        }

        // Single dimly glowing wooden exit door tucked deep at Hub (2, 2) South wall (49, y0+1, 51)
        int ex = 2 * 24;
        int ez = 2 * 24;
        dim.setBlock(new BlockPos(ex + 1, y0 + 1, ez + 3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        dim.setBlock(new BlockPos(ex + 1, y0 + 2, ez + 3), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.NORTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
        dim.setBlock(new BlockPos(ex + 2, y0 + 1, ez + 2), Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);

        // Collect corridor redstone torches so a few can pop out dramatically behind the player!
        for (int x = -22; x <= 72; x += 2) {
            for (int z = 0; z <= 52; z += 2) {
                BlockPos tp = new BlockPos(x, y0 + 2, z);
                if (dim.getBlockState(tp).is(Blocks.REDSTONE_WALL_TORCH)) {
                    s.lamps.add(tp);
                }
            }
        }

        // Spawn NULL_CHUNK in the heart of the maze at Hub (1, 1) — uses real navigation (NEVER clips through walls!)
        NullChunkEntity hunter = ModEntities.NULL_CHUNK.get().create(dim);
        if (hunter != null) {
            hunter.moveTo(26.0, y0 + 1.0, 26.0, 180.0F, 0.0F);
            hunter.setZeroLightHunter(true);
            hunter.setAnimState(NullChunkEntity.STATE_UNFOLD);
            dim.addFreshEntity(hunter);
            s.hunterUuid = hunter.getUUID();
        }

        DimensionTransition tr = new DimensionTransition(dim, new Vec3(2.0, y0 + 1.0, 2.0), Vec3.ZERO, 0.0F, 0.0F, DimensionTransition.DO_NOTHING);
        ServerPlayer moved = (ServerPlayer) player.changeDimension(tr);
        if (moved == null) moved = player;

        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "under_the_floor");
        StillHereNetworking.sendViewport(moved, "FIND THE WOODEN DOOR.", 0xFFBBBB, 0, 60, 3.0f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    private static void buildZeroLightHub(ServerLevel dim, int hx, int y0, int hz,
                                          boolean openN, boolean openS, boolean openW, boolean openE) {
        for (int dx = 0; dx < 4; dx++) {
            for (int dz = 0; dz < 4; dz++) {
                // Weathered cobbled floor (y0) & spruce ceiling (y0+4) matching zero-light.nbt
                BlockState floor = ((dx + dz) % 5 == 0) ? ModBlocks.STATIC_STONE.get().defaultBlockState()
                        : ((dx + dz) % 2 == 0 ? Blocks.COBBLESTONE.defaultBlockState() : Blocks.MOSSY_COBBLESTONE.defaultBlockState());
                dim.setBlock(new BlockPos(hx + dx, y0, hz + dz), floor, 2);
                dim.setBlock(new BlockPos(hx + dx, y0 + 4, hz + dz), Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);

                for (int dy = 1; dy <= 3; dy++) {
                    boolean isWall = dx == 0 || dx == 3 || dz == 0 || dz == 3;
                    boolean open = (dz == 0 && openN && (dx == 1 || dx == 2))
                            || (dz == 3 && openS && (dx == 1 || dx == 2))
                            || (dx == 0 && openW && (dz == 1 || dz == 2))
                            || (dx == 3 && openE && (dz == 1 || dz == 2));
                    if (!isWall || open) {
                        dim.setBlock(new BlockPos(hx + dx, y0 + dy, hz + dz), Blocks.AIR.defaultBlockState(), 2);
                    } else {
                        BlockState wall = ((dx + dy + dz) % 3 == 0) ? Blocks.CRACKED_STONE_BRICKS.defaultBlockState()
                                : ((dx + dy + dz) % 3 == 1 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState());
                        dim.setBlock(new BlockPos(hx + dx, y0 + dy, hz + dz), wall, 2);
                    }
                }
            }
        }
    }

    private static void buildCorridorBox(ServerLevel dim, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1 - 1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) {
                    boolean shell = x == x1 || x == x2 || y == y1 - 1 || y == y2 || z == z1 || z == z2;
                    BlockState cur = dim.getBlockState(new BlockPos(x, y, z));
                    if (!shell) {
                        dim.setBlock(new BlockPos(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                    } else if (!cur.isAir() || y == y1 - 1 || y == y2) {
                        dim.setBlock(new BlockPos(x, y, z), (y == y1 - 1 ? Blocks.MOSSY_COBBLESTONE : Blocks.STONE_BRICKS).defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    // =========================================================================
    // EVENT #103 — BEFORE IT LOADED (Floating Alpha Edge)
    // =========================================================================
    public static boolean enterBeforeLoaded(ServerPlayer player) {
        ServerLevel dim = player.server.getLevel(BEFORE_LOADED_DIM);
        if (dim == null) return false;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        saveReturnAnchorIfNeeded(player, data);
        data.setActiveTeleportKind("before_loaded");
        data.visitRealm("before_loaded");
        data.setEvent103Fired(true);

        SoundDirector.playSfx(player, ModSounds.SFX_GLASS_SHATTER_SCARE.get(), 1.0f, 0.85f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 3, 0.9f, 12, false, 0, 0, 0, false);

        int y0 = 64;
        Session s = new Session();
        s.kind = "before_loaded";

        for (var e : dim.getEntitiesOfClass(BlankPlayerEntity.class, new AABB(-35, 50, -10, 35, 85, 100))) e.discard();

        // Build lonely razor-flat 3x84 strip of classic Alpha neon-green grass at Y=64 (~90-150s tense crossing)
        for (int z = 0; z < 84; z++) {
            for (int x = -1; x <= 1; x++) {
                dim.setBlock(new BlockPos(x, y0 - 1, z), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                dim.setBlock(new BlockPos(x, y0, z), Blocks.AIR.defaultBlockState(), 3);
                dim.setBlock(new BlockPos(x, y0 + 1, z), Blocks.AIR.defaultBlockState(), 3);
            }
        }
        // Subtle warm lantern posts solidly mounted on oak fences along bridge edges (cleared cleanly as bridge collapses)
        int[][] lanternPosts = {{-1, 16}, {1, 34}, {-1, 52}, {1, 70}};
        for (int[] lp : lanternPosts) {
            dim.setBlock(new BlockPos(lp[0], y0, lp[1]), Blocks.OAK_FENCE.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(lp[0], y0 + 1, lp[1]), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false), 3);
        }
        // Lone freestanding oak door at the far end (0, y0, 82)
        dim.setBlock(new BlockPos(0, y0, 82), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
        dim.setBlock(new BlockPos(0, y0 + 1, 82), Blocks.OAK_DOOR.defaultBlockState()
                .setValue(DoorBlock.FACING, Direction.SOUTH).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);

        // 6 motionless Steve-skinned BLANK_PLAYER silhouettes on isolated 1x1 dirt pillars staring across the void
        int[][] pillars = {{-7, 12}, {8, 24}, {-9, 37}, {7, 50}, {-8, 63}, {8, 74}};
        for (int[] pl : pillars) {
            dim.setBlock(new BlockPos(pl[0], y0 - 1, pl[1]), Blocks.DIRT.defaultBlockState(), 3);
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(dim);
            if (bp != null) {
                bp.moveTo(pl[0] + 0.5, y0, pl[1] + 0.5, pl[0] < 0 ? -90.0F : 90.0F, 0.0F);
                bp.setWhiteoutChaser(false);
                dim.addFreshEntity(bp);
            }
        }

        // Half-cut starter houses hanging disconnected across the gap
        for (int dx = 0; dx <= 4; dx++) for (int dy = 0; dy <= 3; dy++) {
            dim.setBlock(new BlockPos(-14 + dx, y0 + dy, 22), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(11 + dx, y0 + 2 + dy, 44), Blocks.COBBLESTONE.defaultBlockState(), 3);
            dim.setBlock(new BlockPos(-13 + dx, y0 + 1 + dy, 66), Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }

        DimensionTransition tr = new DimensionTransition(dim, new Vec3(0.5, y0, 1.5), Vec3.ZERO, 0.0F, 0.0F, DimensionTransition.DO_NOTHING);
        ServerPlayer moved = (ServerPlayer) player.changeDimension(tr);
        if (moved == null) moved = player;

        SESSIONS.put(moved.getUUID(), s);
        SoundDirector.playTrack(moved, "flat_sky");
        StillHereNetworking.sendViewport(moved, "KEEP WALKING FORWARD.", 0xE6F2FF, 0, 80, 1.0f);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    // =========================================================================
    // PER-TICK SETPIECE CHOREOGRAPHY
    // =========================================================================
    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (ExtendedRealmsController.hasActiveSession(player.getUUID())) {
            ExtendedRealmsController.tick(level, player, data);
            return;
        }
        Session s = SESSIONS.get(player.getUUID());
        if (s == null) return;

        if (!isStillHereDimension(level.dimension())) {
            SESSIONS.remove(player.getUUID());
            return;
        }
        s.ticks++;

        switch (s.kind) {
            case "old_house" -> tickOldHouse(level, player, data, s);
            case "zero_light" -> tickZeroLight(level, player, data, s);
            case "before_loaded" -> tickBeforeLoaded(level, player, data, s);
            default -> {}
        }
    }

    private static void tickOldHouse(ServerLevel level, ServerPlayer player, StillHereSavedData data, Session s) {
        if (s.provoked) {
            s.provokeTicks++;
            if (s.provokeTicks == 35) {
                boolean killed = LethalityEngine.resolveCatch(
                        player, LethalityEngine.BROKE_PROMISE, true, false,
                        "YOU SHOULDN'T HAVE HURT HIM.");
                if (!killed) {
                    SoundDirector.playTrack(player, "did_you_mean_to");
                    returnToOrigin(player, false);
                } else {
                    SESSIONS.remove(player.getUUID());
                }
            }
            return;
        }

        // Fog loop outside if player tries to leave before saying goodbye; once rewarded, stepping out past gate gently returns home!
        double distFromCenter = Math.hypot(player.getX() - 0.5, player.getZ() - 1.0);
        if (distFromCenter > 12.8) {
            if (s.rewardGranted) {
                SoundDirector.playSfx(player, ModSounds.SFX_DOG_WHIMPER.get(), 0.7f, 0.94f);
                StillHereNetworking.sendViewport(player, "you'll come back... right?", 0xF5EFE6, 0, 115, 0.0f);
                returnToOrigin(player, false);
                return;
            }
            player.teleportTo(0.5, 1.0, -7.5);
            StillHereNetworking.sendViewport(player, "the fog won't let you leave without saying goodbye.", 0xDDD6CC, 0, 75, 0.5f);
            return;
        }

        // Check proximity to the sitting dog at (0.5, 1, 1.0)
        double distDog = player.position().distanceTo(new Vec3(0.5, 1.0, 1.0));
        if (distDog < 5.5) {
            if (!s.shownDogText1) {
                s.shownDogText1 = true;
                SoundDirector.playSfx(player, ModSounds.SFX_DOG_WHIMPER.get(), 0.9f, 1.0f);
                StillHereNetworking.sendViewport(player, "HE NEVER MOVED.", 0xF5EDE2, 0, 95, 0.2f);
            }
            if (s.peacefulTicks == 150 && !s.shownDogText2) {
                s.shownDogText2 = true;
                StillHereNetworking.sendViewport(player, "YOU LEFT HIM SITTING HERE.", 0xFFE0D0, 0, 100, 0.3f);
            }
            if (s.peacefulTicks == 320 && !s.shownDogText3) {
                s.shownDogText3 = true;
                StillHereNetworking.sendViewport(player, "he still listens for footsteps on the porch.", 0xF5E6D8, 0, 105, 0.0f);
            }
            s.peacefulTicks++;

            // Dropping food/bone near the dog gently accelerates the keepsake moment
            boolean droppedFood = !level.getEntitiesOfClass(ItemEntity.class, new AABB(-2, 0, -1, 3, 3, 3),
                    ie -> ie.getItem().is(Items.BONE) || ie.getItem().is(Items.BEEF) || ie.getItem().is(Items.COOKED_BEEF)
                            || ie.getItem().is(Items.PORKCHOP) || ie.getItem().is(Items.COOKED_PORKCHOP) || ie.getItem().is(Items.BREAD)).isEmpty();
            if (droppedFood && s.peacefulTicks < 400) {
                s.peacefulTicks = 410;
            }

            // Reward peaceful stillness (~14s = 280 ticks) with quick 2s sneak exit or ~48s gentle return
            if (!s.rewardGranted && s.peacefulTicks >= 280) {
                s.rewardGranted = true;
                data.addGuilt(-8.0, null);
                data.addAche(10.0);
                ItemStack gift = new ItemStack(com.stillhere.core.ModItems.KEEPSAKE_STILL_WAITING.get());
                if (!player.getInventory().add(gift)) {
                    player.drop(gift, false);
                }
                com.stillhere.core.AdvancementHelper.checkRealmMilestones(player, data);
                SoundDirector.playSfx(player, ModSounds.SFX_WARM_CHIME.get(), 0.75f, 0.96f);
                StillHereNetworking.sendViewport(player, "walk to the fence or sneak 2s to head home.", 0xF5EFE6, 3, 95, 0.0f);
            }
        }

        if (s.rewardGranted) {
            if (player.isShiftKeyDown()) {
                s.sneakExitTicks++;
                if (s.sneakExitTicks >= 40) {
                    SoundDirector.playSfx(player, ModSounds.SFX_DOG_WHIMPER.get(), 0.75f, 0.92f);
                    StillHereNetworking.sendViewport(player, "you'll come back... right?", 0xF5EFE6, 0, 95, 0.0f);
                    returnToOrigin(player, false);
                    return;
                }
            } else {
                s.sneakExitTicks = 0;
            }
        }
        if (s.ticks >= 960) {
            if (!s.rewardGranted) {
                data.addGuilt(-5.0, null);
                data.addAche(8.0);
            }
            SoundDirector.playSfx(player, ModSounds.SFX_DOG_WHIMPER.get(), 0.8f, 0.92f);
            StillHereNetworking.sendViewport(player, "you'll come back... right?", 0xF5EFE6, 0, 115, 0.0f);
            returnToOrigin(player, false);
        }
    }

    private static void triggerOldHouseProvocation(ServerLevel level, ServerPlayer player, StillHereSavedData data, Session s) {
        if (s.provoked) return;
        s.provoked = true;
        s.provokeTicks = 0;

        // Extinguish every torch instantaneously & seal doorway into pitch-black wall
        for (BlockPos tp : s.torches) {
            level.setBlock(tp, Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(new BlockPos(0, 1, -3), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);
        level.setBlock(new BlockPos(0, 2, -3), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);

        SoundDirector.playSfx(player, ModSounds.SFX_FUSE_POP.get(), 1.2f, 0.8f);
        SoundDirector.playSfx(player, ModSounds.SFX_NECK_SNAP.get(), 1.2f, 0.85f);
        StillHereNetworking.syncStateWithTransient(player, data, 35, 2, 1.0f, 38, false, 0, 0, 0, false);
        StillHereNetworking.sendViewport(player, "YOU NEVER CARED.", 0xFF3333, 0, 65, 6.0f);
        data.addGuilt(25.0, "broke the promise inside the old house");
        data.addTerror(25.0);

        // Lunge full-black NULL_CHUNK from behind staircase
        NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(level);
        if (nc != null) {
            nc.moveTo(2.5, 1.0, 2.5, 90.0F, 0.0F);
            nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
            level.addFreshEntity(nc);
        }
    }

    private static void tickZeroLight(ServerLevel level, ServerPlayer player, StillHereSavedData data, Session s) {
        // Escape check: reached the dimly glowing wooden exit door at Hub (2, 2) (x=48..51, z=48..52)
        if (player.getX() >= 47.0 && player.getX() <= 52.0 && player.getZ() >= 48.5) {
            SoundDirector.playSfx(player, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.3f, 0.95f);
            StillHereNetworking.sendViewport(player, "YOU MADE IT OUT.", 0xE8F0E8, 0, 65, 0.5f);
            returnToOrigin(player, false);
            return;
        }

        // Tighter, scarier ~65s (1300-tick) corridor hunt with zero dead time!
        if (s.ticks == 60) {
            SoundDirector.playBinauralBehind(player, ModSounds.SFX_SPRINT_STEPS.get(), 1.15f, 0.85f, -1.1, 1.5);
            StillHereNetworking.sendViewport(player, "HEAR THAT?", 0xFFDDDD, 0, 55, 2.6f);
        } else if (s.ticks == 220 || s.ticks == 540 || s.ticks == 880) {
            SoundDirector.playBinauralBehind(player, ModSounds.SFX_BREATH_IN_EAR_LOUD.get(), 1.65f, 0.92f, (s.ticks % 440 == 0) ? -1.1 : 1.1, 0.8);
            StillHereNetworking.sendClientUi(player, "PERIPHERAL_DART", (s.ticks % 440 == 0) ? "left" : "right", 16);
            StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 8);
        } else if (s.ticks == 340) {
            SoundDirector.playSfx(player, ModSounds.SFX_WHISPER_CHOIR_BURST.get(), 1.5f, 0.92f);
            StillHereNetworking.sendViewport(player, "DON'T TURN THE WRONG CORNER.", 0xFFFFFF, 0, 60, 3.4f);
        } else if (s.ticks == 660) {
            SoundDirector.playSfx(player, ModSounds.SFX_DOOR_BANG_VIOLENT.get(), 1.55f, 0.88f);
            StillHereNetworking.sendClientUi(player, "EDGE_HANDS", "", 90);
            StillHereNetworking.sendViewport(player, "IT KNOWS THESE HALLWAYS.", 0xFF5555, 0, 65, 4.2f);
        } else if (s.ticks == 980) {
            SoundDirector.playBinauralBehind(player, ModSounds.SFX_CORRIDOR_ROAR_STINGER.get(), 1.7f, 0.86f, 0.0, 1.0);
            StillHereNetworking.sendViewport(player, "IT'S RIGHT BEHIND YOU.", 0xFF3333, 0, 65, 4.8f);
        }

        // Pop out corridor redstone torches periodically behind the player so the maze grows darker
        if (s.ticks >= 120 && (s.ticks - 120) % 140 == 0 && s.poppedLamps < s.lamps.size()) {
            BlockPos lp = s.lamps.get(s.poppedLamps++);
            if (level.getBlockState(lp).is(Blocks.REDSTONE_WALL_TORCH)) {
                level.setBlock(lp, Blocks.AIR.defaultBlockState(), 3);
                SoundDirector.playSfx(player, ModSounds.SFX_BREAKER_POP.get(), 1.15f, 0.80f);
                StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "", 5);
            }
        }

        // NULL_CHUNK hunts through corridors via real PathfinderMob navigation (NEVER walks through walls!)
        boolean caught = s.ticks >= 1300;
        if (!caught && s.hunterUuid != null) {
            var ent = level.getEntity(s.hunterUuid);
            if (ent instanceof NullChunkEntity nc && nc.isAlive()) {
                if (nc.distanceTo(player) < 2.25) caught = true;
            }
        }

        if (caught) {
            SoundDirector.playJumpscareSignature(player, "null_chunk");
            StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", "null_chunk", 22);
            StillHereNetworking.sendClientUi(player, "CAMERA_PUNCH", "null_chunk", 12);
            boolean killed = LethalityEngine.resolveCatch(
                    player, LethalityEngine.LEFT_IN_DARK, false, false,
                    "SOMETHING CAUGHT YOU IN THE DARK.");
            if (!killed) {
                returnToOrigin(player, false);
            } else {
                SESSIONS.remove(player.getUUID());
            }
        }
    }

    private static void tickBeforeLoaded(ServerLevel level, ServerPlayer player, StillHereSavedData data, Session s) {
        // Reached freestanding oak door at Z >= 80.5 -> bright white glare & clean return!
        if (player.getZ() >= 80.5) {
            StillHereNetworking.syncStateWithTransient(player, data, 0, 3, 1.0f, 18, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(player, "YOU WEREN'T SUPPOSED TO SEE HOW LITTLE WAS LEFT.", 0xFFFFFF, 0, 90, 1.8f);
            SoundDirector.playSfx(player, ModSounds.SFX_SNAP_BOOM.get(), 1.1f, 1.1f);
            returnToOrigin(player, true);
            return;
        }

        // Punchier ~45s bridge collapse behind heels (1 row every 14 ticks after 3s grace!)
        if (s.ticks > 60 && s.ticks % 14 == 0 && s.vanishedZ < 81) {
            s.vanishedZ++;
            for (int x = -1; x <= 1; x++) {
                level.setBlock(new BlockPos(x, 65, s.vanishedZ), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(new BlockPos(x, 64, s.vanishedZ), Blocks.AIR.defaultBlockState(), 3);
                level.setBlock(new BlockPos(x, 63, s.vanishedZ), Blocks.AIR.defaultBlockState(), 3);
            }
            if (s.vanishedZ % 8 == 0) {
                SoundDirector.playSfx(player, ModSounds.SFX_TAPE_SKIP.get(), 0.75f, 0.8f);
            }
        }
        if (s.ticks == 260) {
            StillHereNetworking.sendViewport(player, "DON'T LOOK DOWN.", 0xDCEEFF, 0, 65, 1.5f);
        } else if (s.ticks == 620) {
            StillHereNetworking.sendViewport(player, "THE CHUNKS BEHIND YOU ARE GONE.", 0xFFE2E2, 0, 65, 2.5f);
        }

        // Fell into the void or 55s (1100 ticks) cap
        if (player.getY() < 52.0 || s.ticks >= 1100) {
            boolean killed = LethalityEngine.resolveCatch(
                    player, LethalityEngine.FORGOT_WAY_BACK, false, true,
                    "YOU FELL BEFORE THE WORLD FINISHED LOADING.");
            if (!killed) {
                returnToOrigin(player, true);
            } else {
                SESSIONS.remove(player.getUUID());
            }
        }
    }

    // Event #101 provocation hooks: breaking blocks inside Old House OR attacking the sitting dog!
    @SubscribeEvent
    public static void onBlockBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer sp)) return;
        if (sp.serverLevel().dimension().equals(OLD_HOUSE_DIM)) {
            Session s = SESSIONS.get(sp.getUUID());
            if (s != null && "old_house".equals(s.kind)) {
                triggerOldHouseProvocation(sp.serverLevel(), sp, StillHereSavedData.get(sp.server), s);
            }
        } else if (isStillHereDimension(sp.serverLevel().dimension())) {
            ExtendedRealmsController.onMemoryRealmBlockBreak(sp);
        }
    }

    @SubscribeEvent
    public static void onEntityHurt(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Wolf wolf)) return;
        if (!wolf.getTags().contains(OLD_HOUSE_DOG_TAG)) return;
        event.setCanceled(true); // Dog cannot die — triggers terrifying provocation sequence!
        if (event.getSource().getEntity() instanceof ServerPlayer sp) {
            Session s = SESSIONS.get(sp.getUUID());
            if (s != null && "old_house".equals(s.kind)) {
                triggerOldHouseProvocation(sp.serverLevel(), sp, StillHereSavedData.get(sp.server), s);
            }
        }
    }

    private DimensionEventController() {
    }
}
