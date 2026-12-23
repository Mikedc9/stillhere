package com.stillhere.core;

import com.stillhere.StillHereMod;
import com.stillhere.blocks.GlitchedBlocks;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.LinkedHashMap;
import java.util.Map;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(StillHereMod.MOD_ID);

    /** Neon Beta/Alpha-era grass block appearing in Stage 2+ chunk seams and Event #87 Whiteout. */
    public static final DeferredBlock<Block> BETA_GRASS_BLOCK = BLOCKS.registerSimpleBlock(
            "beta_grass_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.GRASS)
                    .strength(0.6F)
                    .sound(SoundType.GRASS)
    );

    /** Matte-black non-emitting void seam monolith block (strictly Event #88 rare landmark). */
    public static final DeferredBlock<Block> VOID_SEAM_BLOCK = BLOCKS.registerSimpleBlock(
            "void_seam_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.GLASS)
    );

    // =========================================================================
    // v1.2.0 — 12 CUSTOM GLITCHED / CORRUPTED BLOCKS
    // =========================================================================

    public static final DeferredBlock<Block> GLITCH_MISSING_BLOCK = BLOCKS.registerBlock(
            "glitch_missing_block",
            GlitchedBlocks.GlitchMissingBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_MAGENTA)
                    .strength(1.8F, 6.0F)
                    .lightLevel(s -> 2)
                    .sound(SoundType.GLASS)
    );

    public static final DeferredBlock<Block> STATIC_STONE = BLOCKS.registerBlock(
            "static_stone",
            GlitchedBlocks.StaticStoneBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.STONE)
                    .strength(2.0F, 6.0F)
                    .requiresCorrectToolForDrops()
                    .sound(SoundType.STONE)
    );

    public static final DeferredBlock<Block> BLEEDING_COBBLE = BLOCKS.registerBlock(
            "bleeding_cobble",
            GlitchedBlocks.BleedingCobbleBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(2.2F, 6.0F)
                    .sound(SoundType.STONE)
    );

    public static final DeferredBlock<Block> UNLOADED_GRASS = BLOCKS.registerBlock(
            "unloaded_grass",
            GlitchedBlocks.UnloadedGrassBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GREEN)
                    .strength(0.6F)
                    .sound(SoundType.GRASS)
    );

    public static final DeferredBlock<Block> PHANTOM_PLANK = BLOCKS.registerBlock(
            "phantom_plank",
            GlitchedBlocks.PhantomPlankBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(1.5F, 3.0F)
                    .sound(SoundType.WOOD)
    );

    public static final DeferredBlock<Block> NULL_GLASS = BLOCKS.registerBlock(
            "null_glass",
            GlitchedBlocks.NullGlassBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(1.2F)
                    .sound(SoundType.GLASS)
    );

    public static final DeferredBlock<Block> INVERTED_LOG = BLOCKS.registerBlock(
            "inverted_log",
            GlitchedBlocks.InvertedLogBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
    );

    public static final DeferredBlock<Block> FLICKER_LAMP = BLOCKS.registerBlock(
            "flicker_lamp",
            GlitchedBlocks.FlickerLampBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.SAND)
                    .strength(0.6F)
                    .lightLevel(s -> s.getValue(GlitchedBlocks.FlickerLampBlock.LIT) ? 11 : 0)
                    .sound(SoundType.GLASS)
    );

    public static final DeferredBlock<Block> CORRUPT_BARRIER_SEAM = BLOCKS.registerBlock(
            "corrupt_barrier_seam",
            GlitchedBlocks.CorruptBarrierSeamBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(3.0F, 12.0F)
                    .noOcclusion()
                    .sound(SoundType.METAL)
    );

    public static final DeferredBlock<Block> MEMORY_ASH = BLOCKS.registerBlock(
            "memory_ash",
            GlitchedBlocks.MemoryAshBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_LIGHT_GRAY)
                    .strength(0.5F)
                    .sound(SoundType.SAND)
    );

    public static final DeferredBlock<Block> WRONG_DOOR = BLOCKS.registerBlock(
            "wrong_door",
            GlitchedBlocks.WrongDoorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.5F)
                    .noOcclusion()
                    .sound(SoundType.WOOD)
    );

    public static final DeferredBlock<Block> VOID_LIQUID = BLOCKS.registerBlock(
            "void_liquid",
            GlitchedBlocks.VoidLiquidBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noCollission()
                    .noOcclusion()
                    .replaceable()
                    .sound(SoundType.MUD)
    );

    public static Map<String, DeferredBlock<Block>> allGlitchBlocks() {
        Map<String, DeferredBlock<Block>> map = new LinkedHashMap<>();
        map.put("glitch_missing_block", GLITCH_MISSING_BLOCK);
        map.put("static_stone", STATIC_STONE);
        map.put("bleeding_cobble", BLEEDING_COBBLE);
        map.put("unloaded_grass", UNLOADED_GRASS);
        map.put("phantom_plank", PHANTOM_PLANK);
        map.put("null_glass", NULL_GLASS);
        map.put("inverted_log", INVERTED_LOG);
        map.put("flicker_lamp", FLICKER_LAMP);
        map.put("corrupt_barrier_seam", CORRUPT_BARRIER_SEAM);
        map.put("memory_ash", MEMORY_ASH);
        map.put("wrong_door", WRONG_DOOR);
        map.put("void_liquid", VOID_LIQUID);
        return map;
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }

    private ModBlocks() {
    }
}
