package com.stillhere.world;

import com.stillhere.core.ModBlocks;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.List;

/**
 * Drives physical World Corruption across Stages 0-4 safely around the player:
 *  - Stage 0 (0-15%): isolated stray torch or single Beta-grass tile.
 *  - Stage 1 (16-35%): stripped bark patches, overnight signs, subtle 1-block wall notches.
 *  - Stage 2 (36-60%): razor-straight 16x16 neon Beta-grass chunk seam strips, unison passive-mob stares.
 *  - Stage 3 (61-84%): void monolith pillars, inverted-root oak trees, bedrock bleed spots.
 *  - Stage 4 (85-100%): border chunks stripped/void-walled, permanent twilight rain.
 */
public final class CorruptionEngine {
    private static int ticker = 0;

    public static void tick(ServerLevel level, ServerPlayer player, StillHereSavedData data) {
        if (data.getPhase() >= 5 || data.isCorruptionPausedByWitness()) return;
        if (DimensionEventController.isStillHereDimension(level.dimension())) return;

        ticker++;
        int stage = data.getCorruptionStage();

        // Stage 2+: Periodic unison passive-mob freeze staring at the player
        if (stage >= 2 && ticker % 140 == 0) {
            List<Animal> animals = level.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(24.0));
            for (Animal a : animals) {
                a.getLookControl().setLookAt(player, 90.0F, 90.0F);
                a.getNavigation().stop();
            }
        }

        // Physical terrain mutation cadence scales with stage
        int interval = switch (stage) {
            case 0 -> 20 * 55;
            case 1 -> 20 * 35;
            case 2 -> 20 * 24;
            case 3 -> 20 * 16;
            default -> 20 * 10;
        };
        if (ticker % interval != 0) return;

        RandomSource rng = level.getRandom();
        int dist = 14 + rng.nextInt(18);
        double angle = rng.nextDouble() * Math.PI * 2.0;
        int tx = player.getBlockX() + (int) (Math.cos(angle) * dist);
        int tz = player.getBlockZ() + (int) (Math.sin(angle) * dist);
        int ty = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
        BlockPos surface = new BlockPos(tx, ty - 1, tz);

        // Safety: never corrupt right inside player's bed/chest anchor radius (6 blocks)
        BlockPos anchor = data.getAnchorOr(player.blockPosition());
        if (surface.closerThan(anchor, 6.0)) return;

        switch (stage) {
            case 0 -> {
                if (level.getBlockState(surface).is(Blocks.GRASS_BLOCK)) {
                    level.setBlock(surface, ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                } else if (level.isEmptyBlock(surface.above())) {
                    level.setBlock(surface.above(), Blocks.TORCH.defaultBlockState(), 3);
                }
            }
            case 1 -> {
                // Missing bark strip or overnight sign
                BlockState st = level.getBlockState(surface);
                if (st.is(BlockTags.LOGS)) {
                    level.setBlock(surface, Blocks.STRIPPED_OAK_LOG.defaultBlockState(), 3);
                } else if (level.isEmptyBlock(surface.above()) && st.isSolid()) {
                    String[] notes = {"still awake", "don't go far", "left the door open", "you forgot this"};
                    WorldSignHelper.placeSign(level, surface.above(), rng.nextInt(16), "", notes[rng.nextInt(notes.length)], "", "");
                }
            }
            case 2 -> {
                // Razor-straight 16-block neon Beta-grass chunk seam strip
                int chunkX = (tx >> 4) << 4;
                for (int dz = 0; dz < 16; dz++) {
                    int sy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, chunkX, ((tz >> 4) << 4) + dz) - 1;
                    BlockPos p = new BlockPos(chunkX, sy, ((tz >> 4) << 4) + dz);
                    if (level.getBlockState(p).is(Blocks.GRASS_BLOCK)) {
                        level.setBlock(p, ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                    }
                }
            }
            case 3 -> {
                // Void seam monolith or bedrock bleed spot
                if (rng.nextBoolean()) {
                    for (int h = 1; h <= 4; h++) {
                        level.setBlock(surface.above(h), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);
                    }
                } else if (level.getBlockState(surface).isSolid()) {
                    level.setBlock(surface, Blocks.BEDROCK.defaultBlockState(), 3);
                }
            }
            default -> {
                // Stage 4: sheer white/void horizon pillars + overcast rain
                for (int h = 1; h <= 7; h++) {
                    BlockState wall = (h % 2 == 0) ? ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState() : Blocks.WHITE_CONCRETE.defaultBlockState();
                    level.setBlock(surface.above(h), wall, 3);
                }
                if (!level.isRaining()) {
                    level.setWeatherParameters(0, 20 * 180, true, false);
                }
            }
        }
    }

    private CorruptionEngine() {
    }
}
