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
                    .icon(() -> new ItemStack(ModItems.TAPE_04_SUNDAY_DISC.get()))
                    .displayItems((params, output) -> {
                        output.accept(ModItems.TAPE_04_SUNDAY_DISC.get());
                        output.accept(ModItems.FORGOTTEN_PAGE.get());
                        output.accept(ModItems.BETA_GRASS_BLOCK_ITEM.get());
                        output.accept(ModItems.VOID_SEAM_BLOCK_ITEM.get());
                    })
                    .build()
    );

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }

    private ModCreativeTabs() {
    }
}
