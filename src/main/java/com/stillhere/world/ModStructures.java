package com.stillhere.world;

import com.stillhere.StillHereMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers custom worldgen StructureTypes for stillhere (v1.4.0 dry-land-enforced Jigsaw structures).
 */
public final class ModStructures {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_TYPE, StillHereMod.MOD_ID);

    public static final DeferredHolder<StructureType<?>, StructureType<DryLandJigsawStructure>> DRY_JIGSAW =
            STRUCTURE_TYPES.register("dry_jigsaw", () -> () -> DryLandJigsawStructure.CODEC);

    public static void register(IEventBus modEventBus) {
        STRUCTURE_TYPES.register(modEventBus);
    }

    private ModStructures() {
    }
}
