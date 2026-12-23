package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.AdvancementHelper;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.memory.ArchiveSandbox;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Locale;

/**
 * Layer-4 ARG Verification & Playable Phase 5 Closure Executor.
 * Triggers:
 *  1. Signing/using a Written Book addressed to "the_host" containing "you can rest now".
 *  2. Extinguishing every torch in house_loop + approaching THE_HOST calmly at dock_00.
 *  3. Standing peacefully beside Event #100 The Last Witness.
 */
public final class ClosureManager {
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        ItemStack stack = event.getItemStack();
        if (!stack.is(Items.WRITTEN_BOOK)) return;

        WrittenBookContent content = stack.get(DataComponents.WRITTEN_BOOK_CONTENT);
        if (content == null) return;

        String title = content.title().raw().toLowerCase(Locale.ROOT);
        StringBuilder body = new StringBuilder();
        for (var page : content.pages()) {
            body.append(page.raw().getString().toLowerCase(Locale.ROOT)).append(' ');
        }

        if ((title.contains("the_host") || title.contains("host") || body.toString().contains("the_host"))
                && body.toString().contains(ArchiveSandbox.CLOSURE_PHRASE)) {
            AdvancementHelper.grant(sp, "decoded_final_letter");
            StillHereNetworking.sendViewport(sp, "message received by the_host.", 0xFFF2D6, 0, 100, 0.0f);
            StillHereNetworking.sendClientUi(sp, "CLOSURE_CREDITS", "", 0);
        }
    }

    public static void executeClosure(ServerPlayer player, StillHereSavedData.ClosureMode mode) {
        StillHereSavedData data = StillHereSavedData.get(player.server);
        data.setClosureMode(mode);
        ServerLevel level = player.serverLevel();

        // Un-corrupted peaceful golden morning
        level.setDayTime(23200L);
        level.setWeatherParameters(20 * 600, 0, false, false);
        SoundDirector.playTrack(player, "turn_off_the_lights");
        AdvancementHelper.grant(player, "phase_five_closure");

        if (mode == StillHereSavedData.ClosureMode.LEAVE_LIGHTS_ON) {
            StillHereNetworking.sendViewport(player, "Thank you for leaving the lights on.", 0xFFF4DC, 0, 140, 0.0f);
            player.sendSystemMessage(Component.translatable("stillhere.closure.chat.lights_on"));
        } else {
            // Archive & Stop — peaceful read-only Museum Mode & golden meadow clearing!
            for (Monster m : level.getEntitiesOfClass(Monster.class, player.getBoundingBox().inflate(64.0))) {
                m.discard();
            }
            BlockPos o = player.blockPosition();
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    BlockPos g = o.offset(dx, -1, dz);
                    if (level.isLoaded(g) && !level.getBlockState(g).is(Blocks.BEDROCK)) {
                        level.setBlock(g, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
                        if ((dx + dz) % 5 == 0 && Math.abs(dx) > 1 && level.isEmptyBlock(g.above())) {
                            level.setBlock(g.above(), Blocks.POPPY.defaultBlockState(), 3);
                        }
                    }
                }
            }
            WorldSignHelper.placeSign(level, o.offset(0, 0, 3), 8, "stillhere", "archived.", "thank you", "for visiting.");
            StillHereNetworking.sendClientUi(player, "SET_TITLE_MOOD", "ARCHIVED", 0);
            StillHereNetworking.sendViewport(player, "It's morning. You can close the window whenever you're ready.", 0xFFF6E2, 0, 180, 0.0f);
            player.sendSystemMessage(Component.translatable("stillhere.closure.chat.archive_stop"));
            ArchiveSandbox.writeTextFile("closure_morning.txt",
                    "ARCHIVE COMPLETE\n----------------------------------\nThe wrapper powered down peacefully at dawn.\nThank you for remembering.\n");
        }
        StillHereNetworking.syncState(player, data);
    }

    private ClosureManager() {
    }
}
