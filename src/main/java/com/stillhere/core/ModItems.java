package com.stillhere.core;

import com.stillhere.StillHereMod;
import com.stillhere.items.FieldJournalItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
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

    // v1.2.0 — 12 Glitched Block Items (with localized creative/building note)
    public static final DeferredItem<BlockItem> GLITCH_MISSING_BLOCK_ITEM = glitchBlockItem("glitch_missing_block", ModBlocks.GLITCH_MISSING_BLOCK);
    public static final DeferredItem<BlockItem> STATIC_STONE_ITEM = glitchBlockItem("static_stone", ModBlocks.STATIC_STONE);
    public static final DeferredItem<BlockItem> BLEEDING_COBBLE_ITEM = glitchBlockItem("bleeding_cobble", ModBlocks.BLEEDING_COBBLE);
    public static final DeferredItem<BlockItem> UNLOADED_GRASS_ITEM = glitchBlockItem("unloaded_grass", ModBlocks.UNLOADED_GRASS);
    public static final DeferredItem<BlockItem> PHANTOM_PLANK_ITEM = glitchBlockItem("phantom_plank", ModBlocks.PHANTOM_PLANK);
    public static final DeferredItem<BlockItem> NULL_GLASS_ITEM = glitchBlockItem("null_glass", ModBlocks.NULL_GLASS);
    public static final DeferredItem<BlockItem> INVERTED_LOG_ITEM = glitchBlockItem("inverted_log", ModBlocks.INVERTED_LOG);
    public static final DeferredItem<BlockItem> FLICKER_LAMP_ITEM = glitchBlockItem("flicker_lamp", ModBlocks.FLICKER_LAMP);
    public static final DeferredItem<BlockItem> CORRUPT_BARRIER_SEAM_ITEM = glitchBlockItem("corrupt_barrier_seam", ModBlocks.CORRUPT_BARRIER_SEAM);
    public static final DeferredItem<BlockItem> MEMORY_ASH_ITEM = glitchBlockItem("memory_ash", ModBlocks.MEMORY_ASH);
    public static final DeferredItem<BlockItem> WRONG_DOOR_ITEM = glitchBlockItem("wrong_door", ModBlocks.WRONG_DOOR);
    public static final DeferredItem<BlockItem> VOID_LIQUID_ITEM = glitchBlockItem("void_liquid", ModBlocks.VOID_LIQUID);

    public static final DeferredItem<Item> TAPE_04_SUNDAY_DISC = ITEMS.register(
            "tape_04_sunday",
            () -> new Item(new Item.Properties()
                    .stacksTo(1)
                    .rarity(Rarity.RARE)
                    .jukeboxPlayable(ModSounds.TAPE_04_SUNDAY_SONG)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.stillhere.tape_04_sunday").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                }
            }
    );

    public static final DeferredItem<Item> FORGOTTEN_PAGE = ITEMS.register(
            "forgotten_page",
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    tooltip.add(Component.translatable("tooltip.stillhere.forgotten_page.1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
                    tooltip.add(Component.translatable("tooltip.stillhere.forgotten_page.2").withStyle(ChatFormatting.DARK_GRAY));
                }
            }
    );

    public static final DeferredItem<Item> FIELD_JOURNAL = ITEMS.register(
            "field_journal",
            () -> new FieldJournalItem(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON))
    );

    // v1.3.0 — 4 Dedicated Nostalgic Keepsake Items
    public static final DeferredItem<Item> KEEPSAKE_STILL_WAITING = keepsakeItem("keepsake_still_waiting");
    public static final DeferredItem<Item> KEEPSAKE_UNFINISHED_PLANK = keepsakeItem("keepsake_unfinished_plank");
    public static final DeferredItem<Item> KEEPSAKE_LEFT_BEHIND = keepsakeItem("keepsake_left_behind");
    public static final DeferredItem<Item> KEEPSAKE_FOR_YOU = keepsakeItem("keepsake_for_you");

    private static DeferredItem<BlockItem> glitchBlockItem(String name, DeferredBlock<Block> block) {
        return ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable("tooltip.stillhere.glitch_block").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    private static DeferredItem<Item> keepsakeItem(String name) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON)) {
            @Override
            public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                tooltip.add(Component.translatable("tooltip.stillhere." + name).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            }
        });
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
    }

    private ModItems() {
    }
}
