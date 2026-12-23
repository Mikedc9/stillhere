package com.stillhere.blocks;

import com.stillhere.core.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * All 12 custom glitched / corrupted blocks for stillhere v1.2.0.
 */
public final class GlitchedBlocks {

    // 1. glitch_missing_block: animated magenta/black error tile emitting soft low static hum
    public static class GlitchMissingBlock extends Block {
        public GlitchMissingBlock(Properties props) {
            super(props);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (rng.nextInt(10) == 0) {
                level.addParticle(ParticleTypes.PORTAL,
                        pos.getX() + rng.nextDouble(), pos.getY() + 0.5 + rng.nextDouble() * 0.6, pos.getZ() + rng.nextDouble(),
                        (rng.nextDouble() - 0.5) * 0.12, 0.04, (rng.nextDouble() - 0.5) * 0.12);
            }
            if (rng.nextInt(38) == 0) {
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        ModSounds.SFX_STATIC_CRACKLE.get(), SoundSource.BLOCKS, 0.22f, 0.72f + rng.nextFloat() * 0.25f, false);
            }
        }
    }

    // 2. static_stone: gray TV-snow rock that crackles faintly when looked at up close or mined
    public static class StaticStoneBlock extends Block {
        public StaticStoneBlock(Properties props) {
            super(props);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            Player nearest = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6.0, false);
            if (nearest != null && rng.nextInt(14) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + rng.nextDouble(), pos.getY() + 1.05, pos.getZ() + rng.nextDouble(),
                        0, 0.02, 0);
                level.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        ModSounds.SFX_STATIC_CRACKLE.get(), SoundSource.BLOCKS, 0.30f, 1.05f + rng.nextFloat() * 0.3f, false);
            }
        }

        @Override
        public void attack(BlockState state, Level level, BlockPos pos, Player player) {
            super.attack(state, level, pos, player);
            if (!level.isClientSide()) {
                level.playSound(null, pos, ModSounds.SFX_STATIC_CRACKLE.get(), SoundSource.BLOCKS, 0.65f, 1.15f);
            }
        }
    }

    // 3. bleeding_cobble: old cobble streaked with dark void tears dripping black dust particles
    public static class BleedingCobbleBlock extends Block {
        public BleedingCobbleBlock(Properties props) {
            super(props);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (rng.nextInt(5) == 0) {
                level.addParticle(ParticleTypes.ASH,
                        pos.getX() + rng.nextDouble(), pos.getY() - 0.05, pos.getZ() + rng.nextDouble(),
                        0.0, -0.04, 0.0);
            }
            if (rng.nextInt(12) == 0) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + rng.nextDouble(), pos.getY() + rng.nextDouble(), pos.getZ() + rng.nextDouble(),
                        0.0, -0.02, 0.0);
            }
        }
    }

    // 4. unloaded_grass: flat neon Alpha-lime grass tile with zero soft shadows (ambientocclusion=false in model)
    public static class UnloadedGrassBlock extends Block {
        public UnloadedGrassBlock(Properties props) {
            super(props);
        }
    }

    // 5. phantom_plank: identical-looking oak plank that briefly loses collision when stepped on
    public static class PhantomPlankBlock extends Block {
        public static final BooleanProperty PHASED = BooleanProperty.create("phased");

        public PhantomPlankBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(PHASED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(PHASED);
        }

        @Override
        public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return state.getValue(PHASED) ? Shapes.empty() : Shapes.block();
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            super.stepOn(level, pos, state, entity);
            if (!level.isClientSide() && !state.getValue(PHASED) && entity instanceof LivingEntity) {
                level.scheduleTick(pos, this, 6);
                level.playSound(null, pos, ModSounds.SFX_PHANTOM_SNAP.get(), SoundSource.BLOCKS, 0.75f, 0.95f);
            }
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
            if (!state.getValue(PHASED)) {
                level.setBlock(pos, state.setValue(PHASED, true), 3);
                level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 10, 0.35, 0.2, 0.35, 0.02);
                level.scheduleTick(pos, this, 38);
            } else {
                level.setBlock(pos, state.setValue(PHASED, false), 3);
            }
        }
    }

    // 6. null_glass: matte pitch-black solid block absorbing torchlight with tiny floating white pixel specks
    public static class NullGlassBlock extends Block {
        public NullGlassBlock(Properties props) {
            super(props);
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (rng.nextInt(8) == 0) {
                level.addParticle(ParticleTypes.WHITE_ASH,
                        pos.getX() + 0.15 + rng.nextDouble() * 0.7,
                        pos.getY() + 0.15 + rng.nextDouble() * 0.7,
                        pos.getZ() + 0.15 + rng.nextDouble() * 0.7,
                        0.0, 0.015, 0.0);
            }
        }
    }

    // 7. inverted_log: inside-out oak log (bark on cut ends, wood rings along sides)
    public static class InvertedLogBlock extends RotatedPillarBlock {
        public InvertedLogBlock(Properties props) {
            super(props);
        }
    }

    // 8. flicker_lamp: corrupted ceiling lamp irregularly sputtering off/on with fluorescent ballast click
    public static class FlickerLampBlock extends Block {
        public static final BooleanProperty LIT = BooleanProperty.create("lit");

        public FlickerLampBlock(Properties props) {
            super(props);
            this.registerDefaultState(this.stateDefinition.any().setValue(LIT, true));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(LIT);
        }

        @Override
        public boolean isRandomlyTicking(BlockState state) {
            return true;
        }

        @Override
        public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
            boolean currentlyLit = state.getValue(LIT);
            level.setBlock(pos, state.setValue(LIT, !currentlyLit), 3);
            level.playSound(null, pos, ModSounds.SFX_BALLAST_CLICK.get(), SoundSource.BLOCKS, 0.65f, currentlyLit ? 0.85f : 1.1f);
            // Quick sputter recovery
            level.scheduleTick(pos, this, 4 + rng.nextInt(14));
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
            if (!state.getValue(LIT)) {
                level.setBlock(pos, state.setValue(LIT, true), 3);
                level.playSound(null, pos, ModSounds.SFX_BALLAST_CLICK.get(), SoundSource.BLOCKS, 0.55f, 1.05f);
            }
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (state.getValue(LIT) && rng.nextInt(26) == 0) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK,
                        pos.getX() + 0.5, pos.getY() - 0.05, pos.getZ() + 0.5,
                        (rng.nextDouble() - 0.5) * 0.08, -0.05, (rng.nextDouble() - 0.5) * 0.08);
            }
        }
    }

    // 9. corrupt_barrier_seam: thin horizontal black-and-white tearing plane along broken chunk seams
    public static class CorruptBarrierSeamBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(0.0, 6.0, 0.0, 16.0, 10.0, 16.0);

        public CorruptBarrierSeamBlock(Properties props) {
            super(props);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (rng.nextInt(10) == 0) {
                level.addParticle(ParticleTypes.SMOKE,
                        pos.getX() + rng.nextDouble(), pos.getY() + 0.5, pos.getZ() + rng.nextDouble(),
                        (rng.nextDouble() - 0.5) * 0.1, 0.0, (rng.nextDouble() - 0.5) * 0.1);
            }
        }
    }

    // 10. memory_ash: pale desaturated dry soil/ash trailing behind corrupted entities & rot zones
    public static class MemoryAshBlock extends Block {
        public MemoryAshBlock(Properties props) {
            super(props);
        }

        @Override
        public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
            super.stepOn(level, pos, state, entity);
            if (level.isClientSide() && level.random.nextInt(3) == 0) {
                level.addParticle(ParticleTypes.WHITE_ASH,
                        entity.getX() + (level.random.nextDouble() - 0.5) * 0.5,
                        pos.getY() + 1.05,
                        entity.getZ() + (level.random.nextDouble() - 0.5) * 0.5,
                        0.0, 0.04, 0.0);
            }
        }
    }

    // 11. wrong_door: crooked oak door that briefly shows hollow darkness or shuts itself out of view
    public static class WrongDoorBlock extends DoorBlock {
        public WrongDoorBlock(Properties props) {
            super(BlockSetType.OAK, props);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            InteractionResult res = super.useWithoutItem(state, level, pos, player, hit);
            if (!level.isClientSide()) {
                boolean nowOpen = !state.getValue(OPEN);
                if (nowOpen) {
                    level.playSound(null, pos, ModSounds.SFX_VOID_HUM.get(), SoundSource.BLOCKS, 0.55f, 0.72f);
                    if (level instanceof ServerLevel sl) {
                        BlockPos behind = pos.relative(state.getValue(FACING));
                        sl.sendParticles(ParticleTypes.SQUID_INK,
                                behind.getX() + 0.5, behind.getY() + 1.0, behind.getZ() + 0.5,
                                16, 0.35, 0.6, 0.35, 0.01);
                    }
                    // Schedule eerie self-slam 50 ticks later
                    level.scheduleTick(pos, this, 50);
                }
            }
            return res;
        }

        @Override
        public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rng) {
            if (state.getValue(OPEN)) {
                this.setOpen(null, level, state, pos, false);
                level.playSound(null, pos, ModSounds.SFX_DOOR_SLAM.get(), SoundSource.BLOCKS, 0.85f, 0.82f);
            }
        }
    }

    // 12. void_liquid: glass-flat pitch-black shallow fluid pooling inside craters/basements with zero foam & silent drag
    public static class VoidLiquidBlock extends Block {
        private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0);

        public VoidLiquidBlock(Properties props) {
            super(props);
        }

        @Override
        public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return SHAPE;
        }

        @Override
        public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
            return Shapes.empty();
        }

        @Override
        public void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
            // Silent viscous sinking slowdown (zero foam)
            entity.makeStuckInBlock(state, new Vec3(0.58, 0.72, 0.58));
            if (level.isClientSide() && entity.getDeltaMovement().horizontalDistanceSqr() > 0.002 && level.random.nextInt(12) == 0) {
                level.addParticle(ParticleTypes.SQUID_INK,
                        entity.getX(), pos.getY() + 0.68, entity.getZ(),
                        0.0, 0.01, 0.0);
                level.playLocalSound(entity.getX(), entity.getY(), entity.getZ(),
                        ModSounds.SFX_VOID_SLOSH.get(), SoundSource.BLOCKS, 0.32f, 0.78f + level.random.nextFloat() * 0.16f, false);
            }
        }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource rng) {
            if (rng.nextInt(24) == 0) {
                level.addParticle(ParticleTypes.ASH,
                        pos.getX() + rng.nextDouble(), pos.getY() + 0.70, pos.getZ() + rng.nextDouble(),
                        0.0, 0.015, 0.0);
            }
        }
    }

    private GlitchedBlocks() {
    }
}
