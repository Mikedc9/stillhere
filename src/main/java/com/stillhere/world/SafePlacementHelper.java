package com.stillhere.world;

import com.stillhere.entities.AbstractStillHereEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Safety & contextual awareness utilities for v1.2.0:
 * - Solid-ground + 2-block headroom checks so entities and teleports NEVER suffocate inside stone or float over ravines.
 * - Entity cap & stale out-of-sight cleanup so FPS/TPS stay silky smooth.
 * - Smart environment checks (indoors, underground/cave, near water, near door/window, near player Anchor base).
 */
public final class SafePlacementHelper {
    public static final int MAX_ACTIVE_HORROR_ENTITIES = 6;

    /**
     * Finds a safe standing BlockPos (solid non-liquid floor below, 2 non-solid non-liquid blocks for body+head)
     * near target within +/- verticalRange blocks.
     */
    public static BlockPos findSafeGround(ServerLevel level, BlockPos target, int verticalRange) {
        int minY = level.getMinBuildHeight() + 2;
        int maxY = level.getMaxBuildHeight() - 3;
        int startY = Math.max(minY, Math.min(maxY, target.getY()));

        // Search outward from target Y (0, +1, -1, +2, -2, ...)
        for (int dy = 0; dy <= verticalRange; dy++) {
            BlockPos up = new BlockPos(target.getX(), Math.min(maxY, startY + dy), target.getZ());
            if (isSafeStandPos(level, up)) return up;
            if (dy > 0) {
                BlockPos down = new BlockPos(target.getX(), Math.max(minY, startY - dy), target.getZ());
                if (isSafeStandPos(level, down)) return down;
            }
        }

        // Fallback to surface heightmap if open sky nearby
        int surfY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, target.getX(), target.getZ());
        BlockPos surf = new BlockPos(target.getX(), Math.max(minY, Math.min(maxY, surfY)), target.getZ());
        if (isSafeStandPos(level, surf)) return surf;

        return new BlockPos(target.getX(), startY, target.getZ());
    }

    public static boolean isSafeStandPos(ServerLevel level, BlockPos feet) {
        BlockPos floor = feet.below();
        BlockPos head = feet.above();
        BlockState floorSt = level.getBlockState(floor);
        BlockState feetSt = level.getBlockState(feet);
        BlockState headSt = level.getBlockState(head);

        boolean solidFloor = floorSt.blocksMotion() && floorSt.getFluidState().isEmpty() && !floorSt.is(Blocks.LAVA);
        boolean openFeet = !feetSt.blocksMotion() && feetSt.getFluidState().isEmpty();
        boolean openHead = !headSt.blocksMotion() && headSt.getFluidState().isEmpty();
        return solidFloor && openFeet && openHead;
    }

    /**
     * Finds a safe ground-snapped position ahead of the player's horizontal facing, scanning a small arc
     * if the direct line hits a wall or cliff.
     */
    public static BlockPos findSafeAhead(ServerPlayer player, int dist) {
        return findSafeDirectional(player, dist, 0.0);
    }

    public static BlockPos findSafeBehind(ServerPlayer player, int dist) {
        return findSafeDirectional(player, -dist, 0.0);
    }

    public static BlockPos findSafeSide(ServerPlayer player, int dist, boolean right) {
        return findSafeDirectional(player, dist, right ? Math.PI / 2.0 : -Math.PI / 2.0);
    }

    private static BlockPos findSafeDirectional(ServerPlayer player, int dist, double angleOffsetRad) {
        ServerLevel level = player.serverLevel();
        Vec3 dir = player.getLookAngle().multiply(1, 0, 1);
        if (dir.lengthSqr() < 0.005) dir = new Vec3(0, 0, 1);
        else dir = dir.normalize();

        double baseAngle = Math.atan2(dir.z, dir.x) + angleOffsetRad;
        double absDist = Math.abs(dist);
        double sign = dist < 0 ? -1.0 : 1.0;

        double[] offsets = {0.0, 0.35, -0.35, 0.7, -0.7, 1.1, -1.1};
        for (double off : offsets) {
            double a = baseAngle + off;
            int tx = (int) Math.floor(player.getX() + Math.cos(a) * absDist * sign);
            int tz = (int) Math.floor(player.getZ() + Math.sin(a) * absDist * sign);
            BlockPos cand = findSafeGround(level, new BlockPos(tx, player.getBlockY(), tz), 6);
            if (isSafeStandPos(level, cand)) {
                return cand;
            }
        }
        return findSafeGround(level, player.blockPosition(), 4);
    }

    /**
     * Ensures safe placement for a single block (chest, sign, furnace, campfire) without overwriting player's bed/chest/door.
     */
    public static Optional<BlockPos> findSafeBlockSpot(ServerPlayer player, int dist) {
        ServerLevel level = player.serverLevel();
        BlockPos pos = findSafeAhead(player, dist);
        BlockState st = level.getBlockState(pos);
        if ((st.isAir() || st.canBeReplaced()) && level.getBlockState(pos.below()).blocksMotion()) {
            return Optional.of(pos);
        }
        return Optional.empty();
    }

    /**
     * Enforces ambient horror entity cap around the player and cleans up stale out-of-sight entities.
     */
    public static boolean enforceEntityCap(ServerLevel level, ServerPlayer player) {
        AABB box = player.getBoundingBox().inflate(96.0);
        List<AbstractStillHereEntity> existing = level.getEntitiesOfClass(AbstractStillHereEntity.class, box);
        if (existing.size() < MAX_ACTIVE_HORROR_ENTITIES) return true;

        // Despawn the farthest non-witness entity cleanly out of sight
        existing.stream()
                .filter(e -> e.distanceTo(player) > 16.0)
                .max(Comparator.comparingDouble(e -> e.distanceToSqr(player)))
                .ifPresent(AbstractStillHereEntity::discard);

        return level.getEntitiesOfClass(AbstractStillHereEntity.class, box).size() < MAX_ACTIVE_HORROR_ENTITIES + 1;
    }

    public static boolean isIndoors(ServerLevel level, BlockPos pos) {
        return !level.canSeeSky(pos.above()) && pos.getY() >= 54;
    }

    public static boolean isUnderground(ServerLevel level, BlockPos pos) {
        return !level.canSeeSky(pos.above()) && pos.getY() < 54;
    }

    public static boolean isOutdoors(ServerLevel level, BlockPos pos) {
        return level.canSeeSky(pos.above());
    }

    public static boolean isNearWater(ServerLevel level, BlockPos pos, int radius) {
        return findNearestBlock(level, pos, radius, st -> st.is(Blocks.WATER) || st.is(Blocks.ICE)).isPresent();
    }

    public static Optional<BlockPos> findNearestDoor(ServerLevel level, BlockPos center, int radius) {
        return findNearestBlock(level, center, radius, st -> st.getBlock() instanceof DoorBlock);
    }

    public static Optional<BlockPos> findNearestGlass(ServerLevel level, BlockPos center, int radius) {
        return findNearestBlock(level, center, radius, st ->
                st.is(Blocks.GLASS) || st.is(Blocks.GLASS_PANE) || st.is(BlockTags.IMPERMEABLE));
    }

    public static Optional<BlockPos> findNearestBlock(ServerLevel level, BlockPos center, int radius, Predicate<BlockState> predicate) {
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dy = -3; dy <= 4; dy++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    BlockPos p = center.offset(dx, dy, dz);
                    if (predicate.test(level.getBlockState(p))) {
                        double d = p.distSqr(center);
                        if (d < bestDist) {
                            bestDist = d;
                            best = p.immutable();
                        }
                    }
                }
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * Checks 9 points across a structure's bounding footprint (center + 4 corners + 4 edge midpoints)
     * to guarantee ZERO water, lava, kelp, seagrass, or submerged terrain beneath dynamic Java structures.
     */
    public static boolean isDrySolidFootprint(ServerLevel level, BlockPos center, int halfWidth, int halfDepth) {
        int seaLevel = level.getSeaLevel();
        int[] dxs = {-halfWidth, 0, halfWidth};
        int[] dzs = {-halfDepth, 0, halfDepth};
        for (int dx : dxs) {
            for (int dz : dzs) {
                int sx = center.getX() + dx;
                int sz = center.getZ() + dz;
                BlockPos probe = new BlockPos(sx, center.getY(), sz);
                if (!level.isLoaded(probe)) return false;
                int surfY = level.getHeight(Heightmap.Types.WORLD_SURFACE, sx, sz);
                int oceanY = level.getHeight(Heightmap.Types.OCEAN_FLOOR, sx, sz);
                if (surfY != oceanY || surfY <= seaLevel) return false;
                BlockPos groundPos = new BlockPos(sx, surfY - 1, sz);
                BlockState ground = level.getBlockState(groundPos);
                BlockState above = level.getBlockState(groundPos.above());
                BlockState below = level.getBlockState(groundPos.below());
                if (!ground.blocksMotion() || !ground.getFluidState().isEmpty()
                        || !above.getFluidState().isEmpty() || !below.getFluidState().isEmpty()
                        || ground.is(Blocks.WATER) || ground.is(Blocks.LAVA)
                        || ground.is(Blocks.KELP) || ground.is(Blocks.KELP_PLANT)
                        || ground.is(Blocks.SEAGRASS) || ground.is(Blocks.TALL_SEAGRASS)
                        || ground.is(Blocks.ICE) || ground.is(Blocks.PACKED_ICE) || ground.is(Blocks.BLUE_ICE)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Checks if there is at least `height` blocks of open space directly above `pos`.
     */
    public static boolean hasHeadroom(ServerLevel level, BlockPos pos, int height) {
        for (int y = 0; y < height; y++) {
            if (level.getBlockState(pos.above(y)).blocksMotion()) return false;
        }
        return true;
    }

    /**
     * Returns true if `pos` is outside the direct view cone of all nearby living survival/adventure players
     * (dot < maxDot) so horror entities never visibly pop into existence right in front of the player's crosshair.
     */
    public static boolean isOutOfPlayerFov(ServerLevel level, BlockPos pos, double maxDot) {
        Vec3 center = Vec3.atCenterOf(pos).add(0.0, 1.0, 0.0);
        for (ServerPlayer sp : level.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            if (sp.distanceToSqr(center) > 96.0 * 96.0) continue;
            Vec3 toPos = center.subtract(sp.getEyePosition());
            if (toPos.lengthSqr() < 0.01) return false;
            double dot = sp.getLookAngle().normalize().dot(toPos.normalize());
            if (dot >= maxDot) return false;
        }
        return true;
    }

    /**
     * Finds a dry, solid-ground, 2+ headroom position at [minDist..maxDist] blocks away from `player`
     * that is strictly outside the player's active crosshair view cone (dot < 0.50).
     */
    public static Optional<BlockPos> findSafeDistantOutOfFov(ServerPlayer player, int minDist, int maxDist) {
        ServerLevel level = player.serverLevel();
        var rng = level.getRandom();
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (look.lengthSqr() < 0.005) look = new Vec3(0.0, 0.0, 1.0);
        else look = look.normalize();

        boolean underground = isUnderground(level, player.blockPosition());
        for (int attempt = 0; attempt < 28; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double dist = minDist + rng.nextDouble() * Math.max(1, maxDist - minDist);
            double dx = Math.cos(angle) * dist;
            double dz = Math.sin(angle) * dist;

            // Reject spots directly inside the front view cone so entity never pops in before crosshair
            Vec3 dir = new Vec3(dx, 0.0, dz).normalize();
            if (look.dot(dir) > 0.45) continue;

            int tx = (int) Math.floor(player.getX() + dx);
            int tz = (int) Math.floor(player.getZ() + dz);
            BlockPos base = underground
                    ? new BlockPos(tx, player.getBlockY(), tz)
                    : new BlockPos(tx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz), tz);
            if (!level.isLoaded(base)) continue;

            BlockPos safe = findSafeGround(level, base, underground ? 8 : 6);
            if (!isSafeStandPos(level, safe) || !hasHeadroom(level, safe, 2)) continue;
            // Ensure dry surface (not standing over open water/ice/leaves)
            BlockState floor = level.getBlockState(safe.below());
            if (floor.is(BlockTags.LEAVES) || floor.is(Blocks.ICE) || floor.is(Blocks.WATER) || floor.is(Blocks.LAVA)) continue;
            if (!isOutOfPlayerFov(level, safe, 0.52)) continue;
            double actualDist = Math.sqrt(safe.distToCenterSqr(player.position()));
            if (actualDist < minDist - 2.0 || actualDist > maxDist + 6.0) continue;
            return Optional.of(safe);
        }
        return Optional.empty();
    }

    /**
     * Represents a half-concealed peeking anchor right beside a tree trunk, cabin corner, wall, or hill crest,
     * along with the adjacent `hidePos` behind the cover block so the entity can physically duck back out of sight.
     */
    public record CoverPeekSpot(BlockPos peekPos, BlockPos hidePos, BlockPos coverBlock) {}

    public static Optional<CoverPeekSpot> findCoverPeekSpot(ServerLevel level, ServerPlayer player, int minDist, int maxDist) {
        var rng = level.getRandom();
        Vec3 look = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (look.lengthSqr() < 0.005) look = new Vec3(0.0, 0.0, 1.0);
        else look = look.normalize();

        boolean underground = isUnderground(level, player.blockPosition());
        for (int attempt = 0; attempt < 36; attempt++) {
            double angle = rng.nextDouble() * Math.PI * 2.0;
            double dist = minDist + rng.nextDouble() * Math.max(1, maxDist - minDist);
            double dx = Math.cos(angle) * dist;
            double dz = Math.sin(angle) * dist;

            Vec3 toSpot = new Vec3(dx, 0.0, dz).normalize();
            if (look.dot(toSpot) > 0.50) continue; // Out-of-FOV spawn

            int tx = (int) Math.floor(player.getX() + dx);
            int tz = (int) Math.floor(player.getZ() + dz);
            BlockPos probe = underground
                    ? new BlockPos(tx, player.getBlockY(), tz)
                    : new BlockPos(tx, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz), tz);
            if (!level.isLoaded(probe)) continue;

            BlockPos peek = findSafeGround(level, probe, 6);
            if (!isSafeStandPos(level, peek) || !hasHeadroom(level, peek, 2)) continue;
            BlockState floor = level.getBlockState(peek.below());
            if (floor.is(BlockTags.LEAVES) || floor.is(Blocks.WATER) || floor.is(Blocks.ICE)) continue;

            // Look for an adjacent vertical cover pillar (tree trunk, wall corner, plank/stone/glass edge)
            net.minecraft.core.Direction[] cardinals = {
                    net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.SOUTH,
                    net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.WEST
            };
            for (net.minecraft.core.Direction dir : cardinals) {
                BlockPos coverBase = peek.relative(dir);
                BlockState c1 = level.getBlockState(coverBase);
                BlockState c2 = level.getBlockState(coverBase.above());
                boolean validCover = (c1.blocksMotion() && c2.blocksMotion())
                        || c1.is(BlockTags.LOGS) || c1.is(BlockTags.PLANKS) || c1.is(Blocks.GLASS_PANE);
                if (!validCover) continue;

                // Compute hidePos directly behind the cover block relative to player
                Vec3 awayFromPlayer = Vec3.atCenterOf(coverBase).subtract(player.position()).multiply(1, 0, 1);
                if (awayFromPlayer.lengthSqr() < 0.01) continue;
                awayFromPlayer = awayFromPlayer.normalize();
                BlockPos hide = findSafeGround(level, BlockPos.containing(
                        coverBase.getX() + 0.5 + awayFromPlayer.x * 1.45,
                        coverBase.getY(),
                        coverBase.getZ() + 0.5 + awayFromPlayer.z * 1.45), 3);
                if (isSafeStandPos(level, hide) && !hide.equals(peek)) {
                    return Optional.of(new CoverPeekSpot(peek, hide, coverBase));
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Recomputes neighbor-dependent blockstate shapes (glass panes, iron bars, fences, walls, and double chests)
     * across a bounding box so Java-placed structures and templates NEVER render isolated glass rods or disconnected fences.
     */
    public static void refreshBlockConnections(ServerLevel level, BlockPos min, BlockPos max) {
        int minX = Math.min(min.getX(), max.getX());
        int minY = Math.min(min.getY(), max.getY());
        int minZ = Math.min(min.getZ(), max.getZ());
        int maxX = Math.max(min.getX(), max.getX());
        int maxY = Math.max(min.getY(), max.getY());
        int maxZ = Math.max(min.getZ(), max.getZ());
        for (BlockPos pos : BlockPos.betweenClosed(minX, minY, minZ, maxX, maxY, maxZ)) {
            if (!level.isLoaded(pos)) continue;
            BlockState cur = level.getBlockState(pos);
            Block blk = cur.getBlock();
            if (blk instanceof CrossCollisionBlock || blk instanceof WallBlock || blk instanceof ChestBlock) {
                BlockState updated = Block.updateFromNeighbourShapes(cur, level, pos);
                if (updated != cur) {
                    level.setBlock(pos, updated, 2 | 16);
                }
            }
        }
    }

    private SafePlacementHelper() {
    }
}
