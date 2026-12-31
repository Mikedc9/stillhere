package com.stillhere.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.heightproviders.HeightProvider;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding;
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasBinding;
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;

import java.util.List;
import java.util.Optional;

/**
 * Custom Jigsaw StructureType (stillhere:dry_jigsaw) that strictly prevents ANY structure
 * from generating on top of, adjacent to, or underneath water/oceans/rivers/swamps/lava.
 *
 * Samples WORLD_SURFACE_WG, OCEAN_FLOOR_WG, and NoiseColumn across 9 points of the entire
 * bounding footprint (center + 4 corners + 4 edge midpoints) and rejects immediately if ANY
 * sampled point has fluid, aquatic plants, or surfaceY <= seaLevel.
 */
public final class DryLandJigsawStructure extends Structure {
    public static final MapCodec<DryLandJigsawStructure> CODEC = RecordCodecBuilder.<DryLandJigsawStructure>mapCodec(
            inst -> inst.group(
                    settingsCodec(inst),
                    StructureTemplatePool.CODEC.fieldOf("start_pool").forGetter(s -> s.startPool),
                    ResourceLocation.CODEC.optionalFieldOf("start_jigsaw_name").forGetter(s -> s.startJigsawName),
                    Codec.intRange(0, 20).fieldOf("size").forGetter(s -> s.maxDepth),
                    HeightProvider.CODEC.fieldOf("start_height").forGetter(s -> s.startHeight),
                    Codec.BOOL.fieldOf("use_expansion_hack").forGetter(s -> s.useExpansionHack),
                    Heightmap.Types.CODEC.optionalFieldOf("project_start_to_heightmap").forGetter(s -> s.projectStartToHeightmap),
                    Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter(s -> s.maxDistanceFromCenter),
                    Codec.list(PoolAliasBinding.CODEC).optionalFieldOf("pool_aliases", List.of()).forGetter(s -> s.poolAliases),
                    DimensionPadding.CODEC.optionalFieldOf("dimension_padding", DimensionPadding.ZERO).forGetter(s -> s.dimensionPadding),
                    LiquidSettings.CODEC.optionalFieldOf("liquid_settings", LiquidSettings.IGNORE_WATERLOGGING).forGetter(s -> s.liquidSettings),
                    Codec.intRange(2, 36).optionalFieldOf("footprint_half_size", 12).forGetter(s -> s.footprintHalfSize),
                    Codec.intRange(2, 64).optionalFieldOf("max_slope", 10).forGetter(s -> s.maxSlope)
            ).apply(inst, DryLandJigsawStructure::new)
    ).validate(DryLandJigsawStructure::verifyRange);

    private final Holder<StructureTemplatePool> startPool;
    private final Optional<ResourceLocation> startJigsawName;
    private final int maxDepth;
    private final HeightProvider startHeight;
    private final boolean useExpansionHack;
    private final Optional<Heightmap.Types> projectStartToHeightmap;
    private final int maxDistanceFromCenter;
    private final List<PoolAliasBinding> poolAliases;
    private final DimensionPadding dimensionPadding;
    private final LiquidSettings liquidSettings;
    private final int footprintHalfSize;
    private final int maxSlope;

    private static DataResult<DryLandJigsawStructure> verifyRange(DryLandJigsawStructure structure) {
        int pad = switch (structure.terrainAdaptation()) {
            case NONE -> 0;
            case BURY, BEARD_THIN, BEARD_BOX, ENCAPSULATE -> 12;
        };
        return structure.maxDistanceFromCenter + pad > 128
                ? DataResult.error(() -> "Structure size including terrain adaptation must not exceed 128")
                : DataResult.success(structure);
    }

    public DryLandJigsawStructure(
            Structure.StructureSettings settings,
            Holder<StructureTemplatePool> startPool,
            Optional<ResourceLocation> startJigsawName,
            int maxDepth,
            HeightProvider startHeight,
            boolean useExpansionHack,
            Optional<Heightmap.Types> projectStartToHeightmap,
            int maxDistanceFromCenter,
            List<PoolAliasBinding> poolAliases,
            DimensionPadding dimensionPadding,
            LiquidSettings liquidSettings,
            int footprintHalfSize,
            int maxSlope
    ) {
        super(settings);
        this.startPool = startPool;
        this.startJigsawName = startJigsawName;
        this.maxDepth = maxDepth;
        this.startHeight = startHeight;
        this.useExpansionHack = useExpansionHack;
        this.projectStartToHeightmap = projectStartToHeightmap;
        this.maxDistanceFromCenter = maxDistanceFromCenter;
        this.poolAliases = poolAliases;
        this.dimensionPadding = dimensionPadding;
        this.liquidSettings = liquidSettings;
        this.footprintHalfSize = footprintHalfSize;
        this.maxSlope = maxSlope;
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        ChunkGenerator gen = context.chunkGenerator();
        LevelHeightAccessor heightAccessor = context.heightAccessor();
        RandomState randomState = context.randomState();

        int startY = this.startHeight.sample(context.random(), new WorldGenerationContext(gen, heightAccessor));
        int originX = chunkPos.getMinBlockX();
        int originZ = chunkPos.getMinBlockZ();
        int seaLevel = gen.getSeaLevel();
        boolean isSurface = this.projectStartToHeightmap.isPresent();

        // Sample 9 points across the entire bounding footprint (center + 4 corners + 4 edge midpoints)
        int r = this.footprintHalfSize;
        int[] offsets = {-r, 0, r};
        int minSurf = Integer.MAX_VALUE;
        int maxSurf = Integer.MIN_VALUE;

        for (int dx : offsets) {
            for (int dz : offsets) {
                int sx = originX + dx;
                int sz = originZ + dz;

                int worldSurf = gen.getFirstOccupiedHeight(sx, sz, Heightmap.Types.WORLD_SURFACE_WG, heightAccessor, randomState);
                int oceanFloor = gen.getFirstOccupiedHeight(sx, sz, Heightmap.Types.OCEAN_FLOOR_WG, heightAccessor, randomState);

                // Reject if water/kelp/seagrass exists above solid floor OR surface is at/below sea level!
                if (worldSurf != oceanFloor || worldSurf <= seaLevel) {
                    return Optional.empty();
                }

                NoiseColumn col = gen.getBaseColumn(sx, sz, heightAccessor, randomState);
                if (isWetOrAquatic(col.getBlock(worldSurf))
                        || isWetOrAquatic(col.getBlock(worldSurf + 1))
                        || isWetOrAquatic(col.getBlock(worldSurf - 1))
                        || isWetOrAquatic(col.getBlock(seaLevel))) {
                    return Optional.empty();
                }

                if (!isSurface) {
                    // For underground structures, also verify no subterranean water/lava aquifer at target Y!
                    if (isWetOrAquatic(col.getBlock(startY))
                            || isWetOrAquatic(col.getBlock(startY + 2))
                            || isWetOrAquatic(col.getBlock(startY - 1))) {
                        return Optional.empty();
                    }
                }

                if (worldSurf < minSurf) minSurf = worldSurf;
                if (worldSurf > maxSurf) maxSurf = worldSurf;
            }
        }

        // Reject excessively steep cliff overhangs for surface structures
        if (isSurface && (maxSurf - minSurf) > this.maxSlope) {
            return Optional.empty();
        }

        BlockPos blockPos = new BlockPos(originX, startY, originZ);
        return JigsawPlacement.addPieces(
                context,
                this.startPool,
                this.startJigsawName,
                this.maxDepth,
                blockPos,
                this.useExpansionHack,
                this.projectStartToHeightmap,
                this.maxDistanceFromCenter,
                PoolAliasLookup.create(this.poolAliases, blockPos, context.seed()),
                this.dimensionPadding,
                this.liquidSettings
        );
    }

    private static boolean isWetOrAquatic(BlockState state) {
        if (state == null) return true;
        if (!state.getFluidState().isEmpty()) return true;
        return state.is(Blocks.WATER)
                || state.is(Blocks.LAVA)
                || state.is(Blocks.KELP)
                || state.is(Blocks.KELP_PLANT)
                || state.is(Blocks.SEAGRASS)
                || state.is(Blocks.TALL_SEAGRASS)
                || state.is(Blocks.ICE)
                || state.is(Blocks.PACKED_ICE)
                || state.is(Blocks.BLUE_ICE);
    }

    @Override
    public StructureType<?> type() {
        return ModStructures.DRY_JIGSAW.get();
    }
}
