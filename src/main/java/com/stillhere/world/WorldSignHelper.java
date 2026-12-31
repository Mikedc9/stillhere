package com.stillhere.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Utility helpers for placing readable ARG signs and chests inside liminal structures & events.
 */
public final class WorldSignHelper {
    public static void placeSign(ServerLevel level, BlockPos pos, int rotation, String l1, String l2, String l3, String l4) {
        // Guarantee a solid supporting block directly beneath every standing sign (zero floating signs!)
        BlockPos belowPos = pos.below();
        BlockState below = level.getBlockState(belowPos);
        if (!below.isFaceSturdy(level, belowPos, Direction.UP) || !below.getFluidState().isEmpty()) {
            level.setBlock(belowPos, Blocks.OAK_PLANKS.defaultBlockState(), 3);
        }
        level.setBlock(pos, Blocks.OAK_SIGN.defaultBlockState().setValue(StandingSignBlock.ROTATION, rotation & 15), 3);
        writeSignLines(level, pos, l1, l2, l3, l4);
    }

    public static void placeWallSign(ServerLevel level, BlockPos pos, Direction facing, String l1, String l2, String l3, String l4) {
        // Guarantee solid wall support at pos.relative(facing.getOpposite())
        BlockPos wallPos = pos.relative(facing.getOpposite());
        BlockState wall = level.getBlockState(wallPos);
        if (!wall.isFaceSturdy(level, wallPos, facing)) {
            level.setBlock(wallPos, Blocks.COBBLESTONE.defaultBlockState(), 3);
        }
        level.setBlock(pos, Blocks.OAK_WALL_SIGN.defaultBlockState().setValue(WallSignBlock.FACING, facing), 3);
        writeSignLines(level, pos, l1, l2, l3, l4);
    }

    private static void writeSignLines(ServerLevel level, BlockPos pos, String l1, String l2, String l3, String l4) {
        if (level.getBlockEntity(pos) instanceof SignBlockEntity sign) {
            sign.updateText(text -> text
                    .setMessage(0, Component.literal(l1 != null ? l1 : ""))
                    .setMessage(1, Component.literal(l2 != null ? l2 : ""))
                    .setMessage(2, Component.literal(l3 != null ? l3 : ""))
                    .setMessage(3, Component.literal(l4 != null ? l4 : "")), true);
            sign.setChanged();
        }
    }

    public static void placeChest(ServerLevel level, BlockPos pos, List<ItemStack> items) {
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
            for (int i = 0; i < Math.min(items.size(), chest.getContainerSize()); i++) {
                chest.setItem(i, items.get(i));
            }
            chest.setChanged();
        }
    }

    public static void placeSimpleBetaTree(ServerLevel level, BlockPos base) {
        for (int y = 0; y < 5; y++) {
            level.setBlock(base.above(y), Blocks.OAK_LOG.defaultBlockState(), 3);
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = 3; dy <= 5; dy++) {
                    if (dy == 5 && (Math.abs(dx) == 2 || Math.abs(dz) == 2)) continue;
                    BlockPos lp = base.offset(dx, dy, dz);
                    if (level.isEmptyBlock(lp)) {
                        level.setBlock(lp, Blocks.OAK_LEAVES.defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    public static int facingToSignRot(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0;
            case WEST -> 4;
            case NORTH -> 8;
            case EAST -> 12;
            default -> 0;
        };
    }

    private WorldSignHelper() {
    }
}
