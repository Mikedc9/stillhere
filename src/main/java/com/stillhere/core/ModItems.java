package com.stillhere.core;

import com.stillhere.StillHereMod;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(StillHereMod.MOD_ID);

    public static final DeferredItem<BlockItem> BETA_GRASS_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "beta_grass_block", ModBlocks.BETA_GRASS_BLOCK
    );

    public static final DeferredItem<BlockItem> VOID_SEAM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(
            "void_seam_block", ModBlocks.VOID_SEAM_BLOCK
    );

    public static final DeferredItem<Item> TAPE_04_SUNDAY_DISC = ITEMS.register(
            "tape_04_sunday",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .rarity(Rarity.RARE)
                    .jukeboxPlayable(ModSounds.TAPE_04_SUNDAY_SONG))
    );

    public static final DeferredItem<Item> FORGOTTEN_PAGE = ITEMS.register(
            "forgotten_page",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.literal("A creased sheet left beside a cold furnace.").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    tooltip.add(Component.literal("Check stillhere_archive/ if you still remember.").withStyle(ChatFormatting.DARK_GRAY));
                }
            }
    );

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    private ModItems() {
    }
}
