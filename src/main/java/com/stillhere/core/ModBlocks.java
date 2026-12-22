package com.stillhere.core;

import com.stillhere.StillHereMod;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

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

    /** Matte-black non-emitting void seam monolith block (Event #88, NULL_CHUNK daylight state). */
    public static final DeferredBlock<Block> VOID_SEAM_BLOCK = BLOCKS.registerSimpleBlock(
            "void_seam_block",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(-1.0F, 3600000.0F)
                    .noLootTable()
                    .sound(SoundType.GLASS)
    );

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }

    private ModBlocks() {
    }
}
