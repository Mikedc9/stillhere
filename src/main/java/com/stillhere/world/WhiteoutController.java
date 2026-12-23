package com.stillhere.world;

import com.stillhere.StillHereMod;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;

/**
 * Event #87 ("Whiteout") Beta White-Fog Glitch Chase Controller.
 * Instant 2-frame white snap teleport into stillhere:whiteout -> BLANK_PLAYER fog-edge chase ->
 * movement lock -> non-lethal snap-back to exact prior Overworld coordinates with 1 Beta-grass block under boots.
 */
public final class WhiteoutController {
    public static final ResourceKey<Level> WHITEOUT_DIMENSION = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "whiteout")
    );

    public static boolean enterWhiteout(ServerPlayer player) {
        if (!StillHereConfig.COMMON.enableBetaWhiteout.get()) return false;
        ServerLevel whiteout = player.server.getLevel(WHITEOUT_DIMENSION);
        if (whiteout == null) return false;

        StillHereSavedData data = StillHereSavedData.get(player.server);
        if (!player.serverLevel().dimension().equals(WHITEOUT_DIMENSION)) {
            String dimStr = player.serverLevel().dimension().location().toString();
            var prof = data.getProfile(player);
            prof.setTeleportReturn(dimStr, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
            prof.setActiveTeleportKind("whiteout");
            data.setWhiteoutReturn(dimStr, player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot());
        }
        data.incrementWhiteoutCount();
        data.setActiveTeleportKind("whiteout");
        data.visitRealm("whiteout");

        // 2-frame white flash snap
        StillHereNetworking.syncStateWithTransient(player, data, 0, 2, 1.0f, 6, false, 0, 0, 0, false);

        // Stamp flat Beta scenery (sparse oak trees + small cobalt water pond) around (0, 1, 0)
        int surfaceY = 1; // min_y=-64, layers: 1 bedrock (-64) + 63 dirt (-63..-1) + 1 beta_grass (0) -> stand at Y=1
        BlockPos origin = new BlockPos(0, surfaceY, 0);
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                whiteout.setBlock(new BlockPos(dx, surfaceY - 1, dz), ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
            }
        }
        // Sparse Beta oak trees around fog ring
        WorldSignHelper.placeSimpleBetaTree(whiteout, origin.offset(11, 0, 9));
        WorldSignHelper.placeSimpleBetaTree(whiteout, origin.offset(-12, 0, 7));
        WorldSignHelper.placeSimpleBetaTree(whiteout, origin.offset(8, 0, -14));
        WorldSignHelper.placeSimpleBetaTree(whiteout, origin.offset(-10, 0, -11));
        // Small cobalt water pond
        for (int dx = 4; dx <= 7; dx++) {
            for (int dz = -3; dz <= 0; dz++) {
                whiteout.setBlock(new BlockPos(dx, surfaceY - 1, dz), Blocks.WATER.defaultBlockState(), 3);
            }
        }

        // Instant seamless teleport
        DimensionTransition transition = new DimensionTransition(
                whiteout,
                new Vec3(0.5, surfaceY, 0.5),
                Vec3.ZERO,
                0.0F,
                0.0F,
                DimensionTransition.DO_NOTHING
        );
        ServerPlayer moved = (ServerPlayer) player.changeDimension(transition);
        if (moved == null) moved = player;

        // Spawn BLANK_PLAYER standing motionless at the 15-block white fog edge ahead (+Z)
        BlankPlayerEntity chaser = ModEntities.BLANK_PLAYER.get().create(whiteout);
        if (chaser != null) {
            chaser.moveTo(0.5, surfaceY, 15.5, 180.0F, 0.0F);
            chaser.setWhiteoutChaser(true);
            whiteout.addFreshEntity(chaser);
        }

        StillHereNetworking.sendClientUi(moved, "PLAY_TRACK", "static_window", 0);
        StillHereNetworking.sendFakeSubtitle(moved, "Static hum", 0, 0, 1, 80);
        StillHereNetworking.syncState(moved, data);
        return true;
    }

    public static boolean exitWhiteout(ServerPlayer player) {
        StillHereSavedData data = StillHereSavedData.get(player.server);
        var prof = data.getProfile(player);
        ServerLevel targetLevel = player.server.getLevel(Level.OVERWORLD);
        double rx = 0.5, ry = 80.0, rz = 0.5;
        float yaw = 0.0F, pitch = 0.0F;

        if (prof.hasTeleportReturn()) {
            ResourceLocation dimRl = ResourceLocation.tryParse(prof.getReturnDim());
            if (dimRl != null) {
                ServerLevel saved = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, dimRl));
                if (saved != null && !DimensionEventController.isStillHereDimension(saved.dimension())) targetLevel = saved;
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
                if (saved != null && !DimensionEventController.isStillHereDimension(saved.dimension())) targetLevel = saved;
            }
            rx = data.getWhiteoutReturnX();
            ry = data.getWhiteoutReturnY();
            rz = data.getWhiteoutReturnZ();
            yaw = data.getWhiteoutReturnYaw();
            pitch = data.getWhiteoutReturnPitch();
            data.clearWhiteoutReturn();
        }

        if (targetLevel == null) return false;

        BlockPos safePos = SafePlacementHelper.findSafeGround(targetLevel, BlockPos.containing(rx, ry, rz), 8);
        rx = safePos.getX() + 0.5;
        ry = safePos.getY();
        rz = safePos.getZ() + 0.5;

        DimensionTransition transition = new DimensionTransition(
                targetLevel,
                new Vec3(rx, ry, rz),
                Vec3.ZERO,
                yaw,
                pitch,
                DimensionTransition.DO_NOTHING
        );
        ServerPlayer returned = (ServerPlayer) player.changeDimension(transition);
        if (returned == null) returned = player;

        // Place 1 bright Beta-grass block directly beneath player's boots as proof it happened
        BlockPos underBoots = BlockPos.containing(rx, ry - 0.5, rz);
        if (!targetLevel.getBlockState(underBoots).is(Blocks.BEDROCK)) {
            targetLevel.setBlock(underBoots, ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
        }

        // Release movement lock + 4s heavy breathing behind shoulder
        com.stillhere.core.AdvancementHelper.grant(returned, "returned_from_whiteout");
        StillHereNetworking.syncStateWithTransient(returned, data, 0, 1, 0.45f, 12, false, 0, 0, 0, false);
        returned.level().playSound(null, returned.blockPosition(), ModSounds.SFX_HEAVY_BREATH.get(), SoundSource.HOSTILE, 0.9f, 0.92f);
        StillHereNetworking.sendFakeSubtitle(returned, "Heavy breathing (behind your shoulder)", -0.5, 0, -1, 80);
        return true;
    }

    private WhiteoutController() {
    }
}
