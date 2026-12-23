package com.stillhere.core;

import com.stillhere.StillHereMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, StillHereMod.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> STILLHERE_TAB = TABS.register(
            "stillhere",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.stillhere"))
                    .icon(() -> new ItemStack(ModItems.FIELD_JOURNAL.get()))
                    .displayItems((params, output) -> {
                        // Core Lore & ARG Items
                        output.accept(ModItems.FIELD_JOURNAL.get());
                        output.accept(ModItems.TAPE_04_SUNDAY_DISC.get());
                        output.accept(ModItems.FORGOTTEN_PAGE.get());
                        // 4 Nostalgic Keepsakes
                        output.accept(ModItems.KEEPSAKE_STILL_WAITING.get());
                        output.accept(ModItems.KEEPSAKE_UNFINISHED_PLANK.get());
                        output.accept(ModItems.KEEPSAKE_LEFT_BEHIND.get());
                        output.accept(ModItems.KEEPSAKE_FOR_YOU.get());
                        // Legacy Terrain & All 12 Glitched Blocks (Testing & Building)
                        output.accept(ModItems.BETA_GRASS_BLOCK_ITEM.get());
                        output.accept(ModItems.VOID_SEAM_BLOCK_ITEM.get());
                        output.accept(ModItems.GLITCH_MISSING_BLOCK_ITEM.get());
                        output.accept(ModItems.STATIC_STONE_ITEM.get());
                        output.accept(ModItems.BLEEDING_COBBLE_ITEM.get());
                        output.accept(ModItems.UNLOADED_GRASS_ITEM.get());
                        output.accept(ModItems.PHANTOM_PLANK_ITEM.get());
                        output.accept(ModItems.NULL_GLASS_ITEM.get());
                        output.accept(ModItems.INVERTED_LOG_ITEM.get());
                        output.accept(ModItems.FLICKER_LAMP_ITEM.get());
                        output.accept(ModItems.CORRUPT_BARRIER_SEAM_ITEM.get());
                        output.accept(ModItems.MEMORY_ASH_ITEM.get());
                        output.accept(ModItems.WRONG_DOOR_ITEM.get());
                        output.accept(ModItems.VOID_LIQUID_ITEM.get());
                    })
                    .build()
    );

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }

    private ModCreativeTabs() {
    }
}
