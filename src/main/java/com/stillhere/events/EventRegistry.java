package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModItems;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.entities.BlankPlayerEntity;
import com.stillhere.entities.ModEntities;
import com.stillhere.entities.NullChunkEntity;
import com.stillhere.entities.OldFriendEntity;
import com.stillhere.entities.OutlineEntity;
import com.stillhere.entities.RememberEntity;
import com.stillhere.memory.ArchiveSandbox;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.LiminalStructureManager;
import com.stillhere.world.WhiteoutController;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.time.LocalTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete 100-Event Registry (#1-#100 across Pools A-L + Signature Early Hooks #53, #54, #87).
 * Every single event is individually registered, runnable organically via EventDirector or manually via /stillhere event <1-100>.
 */
public final class EventRegistry {
    private static final Map<Integer, EventPool.Entry> EVENTS = new LinkedHashMap<>();

    // Layer-1 ARG Acrostic ("NO ONE IS COMING BACK") signs
    public static final String[] ARG_ACROSTIC_SIGNS = {
            "Never forgot / how warm / this oak / room felt.",
            "Only quiet / hills left / beyond the / fog line.",
            "On the / last night / nobody said / goodbye.",
            "Nothing moved / after the / door clicked / shut.",
            "Even the / furnace stayed / warm until / dawn.",
            "In the / deep stone / a tape / still spins.",
            "Still waiting / beside the / unfinished / roof corner.",
            "Come back / before the / chunks go / cold.",
            "Over here / +412, +1024 / beneath the / grey stone."
    };

    static {
        registerAll100();
    }

    public static EventPool.Entry get(int id) {
        return EVENTS.get(id);
    }

    public static Collection<EventPool.Entry> all() {
        return EVENTS.values();
    }

    public static boolean trigger(ServerPlayer player, int id) {
        EventPool.Entry entry = EVENTS.get(id);
        if (entry == null) return false;
        if (entry.isAcuteSnap() && !StillHereConfig.pace().allowAcuteSnaps) {
            // Museum/Peaceful mode converts acute snaps into gentle eerie atmosphere
            StillHereNetworking.sendFakeSubtitle(player, "Something shifts quietly nearby", 0, 0, -1, 60);
            return true;
        }
        StillHereSavedData data = StillHereSavedData.get(player.server);
        entry.action().accept(player, data);
        data.markEventTriggered(id, player.serverLevel().getGameTime(), entry.cooldownTicks());
        StillHereNetworking.syncState(player, data);
        return true;
    }

    private static void reg(int id, String name, EventPool pool, int minP, int maxP, boolean snap, long cd,
                            java.util.function.BiConsumer<ServerPlayer, StillHereSavedData> fn) {
        EVENTS.put(id, new EventPool.Entry(id, name, pool, minP, maxP, snap, cd, fn));
    }

    private static BlockPos aheadPos(ServerPlayer p, int dist) {
        Vec3 dir = p.getLookAngle().multiply(1, 0, 1).normalize();
        if (dir.lengthSqr() < 0.01) dir = new Vec3(0, 0, 1);
        return BlockPos.containing(p.getX() + dir.x * dist, p.getY(), p.getZ() + dir.z * dist);
    }

    private static BlockPos behindPos(ServerPlayer p, int dist) {
        return aheadPos(p, -dist);
    }

    private static ItemStack makeBook(String title, String author, List<String> pages) {
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> compPages = pages.stream()
                .map(s -> Filterable.passThrough((Component) Component.literal(s)))
                .toList();
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(title), author, 0, compPages, true));
        return stack;
    }

    private static void registerAll100() {
        // =========================================================================
        // POOL A: Micro-Anomalies & Gaslighting (#1 - #10)
        // =========================================================================
        reg(1, "Pre-1.8 Echo", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            SoundDirector.playSfx(p, SoundEvents.WOODEN_DOOR_OPEN, 0.85f, 0.78f);
            StillHereNetworking.sendFakeSubtitle(p, "Old wooden door creaks", 1, 0, 0, 60);
            d.addAche(1.5);
        });
        reg(2, "Warm Furnace", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            BlockPos pos = aheadPos(p, 4);
            p.serverLevel().setBlock(pos, Blocks.FURNACE.defaultBlockState(), 3);
            SoundDirector.playSfxAt(p, pos, ModSounds.TRACK_08_STILL_SMELTING.get(), 0.7f, 1.0f);
            StillHereNetworking.sendFakeSubtitle(p, "Furnace crackles (nothing inside)", 0, 0, 1, 70);
        });
        reg(3, "One Block Left", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2000, (p, d) -> {
            BlockPos pos = aheadPos(p, 5);
            p.serverLevel().setBlock(pos, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), 3);
            p.serverLevel().setBlock(pos.above(), Blocks.TORCH.defaultBlockState(), 3);
            StillHereNetworking.sendFakeSubtitle(p, "Block placed", 0, 0, 1, 50);
        });
        reg(4, "Phantom Step", EventPool.A_MICRO_ANOMALY, 0, 4, false, 1800, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 0.9f, 0.95f);
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps (directly behind you)", -0.8, 0, -1, 65);
            d.addTerror(4.0);
        });
        reg(5, "Inverted Painting", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2600, (p, d) -> {
            StillHereNetworking.sendViewport(p, "something on the wall is facing backward.", 0xD8DCE0, 3, 75, 0.4f);
            SoundDirector.playSfx(p, SoundEvents.PAINTING_PLACE, 0.8f, 0.7f);
        });
        reg(6, "Missing Sunbeam", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.25f, 20, false, 0, 0, 0, false);
            StillHereNetworking.sendFakeSubtitle(p, "Cloud stalls overhead", 0, 1, 0, 60);
        });
        reg(7, "Unwanted Hospitality", EventPool.A_MICRO_ANOMALY, 0, 3, false, 3000, (p, d) -> {
            BlockPos pos = aheadPos(p, 3);
            WorldSignHelper.placeChest(p.serverLevel(), pos, List.of(
                    new ItemStack(Items.BREAD, 2),
                    new ItemStack(Items.TORCH, 3),
                    new ItemStack(Items.POPPY, 1)
            ));
            WorldSignHelper.placeSign(p.serverLevel(), pos.above(), 0, "in case you", "got hungry", "", "");
            d.addAche(2.5);
        });
        reg(8, "Breathing Cave", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.75f, 0.82f);
            StillHereNetworking.sendFakeSubtitle(p, "Breathing (same room)", 0.5, 0, -0.5, 80);
            d.addTerror(5.0);
        });
        reg(9, "Wrong Moon", EventPool.A_MICRO_ANOMALY, 0, 4, false, 3000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, true, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "a corner of the moon is missing.", 0xCFD8E6, 2, 85, 0.3f);
        });
        reg(10, "Ajar Again", EventPool.A_MICRO_ANOMALY, 0, 4, false, 2000, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 0.55f, 1.15f);
            StillHereNetworking.sendFakeSubtitle(p, "Door opens slowly", 0.7, 0, -1, 65);
            d.addTerror(4.0);
        });

        // =========================================================================
        // POOL B: Nostalgic / Melancholic Encounters (#11 - #17)
        // =========================================================================
        reg(11, "Golden Haze", EventPool.B_NOSTALGIC, 1, 4, false, 3600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 45, false);
            SoundDirector.playTrack(p, "july_porch");
            StillHereNetworking.sendViewport(p, "it felt like a late afternoon back then.", 0xFFE9C8, 3, 100, 0.0f);
            d.addAche(5.0);
        });
        reg(12, "Distant Bell", EventPool.B_NOSTALGIC, 1, 4, false, 3200, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.8f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "Distant bell rings across the hill", -0.8, 0, 1, 80);
            d.addAche(3.5);
        });
        reg(13, "Half-Built Dock", EventPool.B_NOSTALGIC, 1, 4, false, 4800, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "half_crossing", aheadPos(p, 10));
            StillHereNetworking.sendViewport(p, "somebody stopped halfway across.", 0xD8E2E8, 3, 90, 0.0f);
            d.addAche(4.5);
        });
        reg(14, "Leftover Campfire", EventPool.B_NOSTALGIC, 1, 4, false, 3600, (p, d) -> {
            BlockPos pos = aheadPos(p, 6);
            p.serverLevel().setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), pos.east(), 4, "", "best summer.", "", "");
            SoundDirector.playTrack(p, "cedarline_air");
            d.addAche(5.0);
        });
        reg(15, "Ghost Train Whistle", EventPool.B_NOSTALGIC, 1, 4, false, 3400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_GHOST_WHISTLE.get(), 0.7f, 0.88f);
            StillHereNetworking.sendFakeSubtitle(p, "Distant minecart whistle", 0.9, 0, 1, 75);
            d.addAche(3.0);
        });
        reg(16, "Unfinished Treehouse", EventPool.B_NOSTALGIC, 1, 4, false, 4800, (p, d) -> {
            BlockPos base = aheadPos(p, 9);
            WorldSignHelper.placeSimpleBetaTree(p.serverLevel(), base);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                p.serverLevel().setBlock(base.offset(dx, 5, dz), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
            WorldSignHelper.placeSign(p.serverLevel(), base.offset(0, 6, 0), 0, "we'll finish", "the walls", "tomorrow", "");
            d.addAche(4.0);
        });
        reg(17, "Rain on Windowpane", EventPool.B_NOSTALGIC, 1, 4, false, 3600, (p, d) -> {
            p.serverLevel().setWeatherParameters(0, 20 * 90, true, false);
            SoundDirector.playSfx(p, ModSounds.SFX_WEEPING_RAIN.get(), 0.65f, 1.0f);
            StillHereNetworking.sendViewport(p, "rain sounds louder when the other chairs are empty.", 0xC6D2DC, 4, 100, 0.0f);
            d.addAche(4.5);
        });

        // =========================================================================
        // POOL C: Chat, UI & Fourth-Wall (#18 - #26)
        // =========================================================================
        reg(18, "Ghost Join/Leave", EventPool.C_CHAT_UI_FOURTH_WALL, 0, 4, false, 2400, (p, d) -> {
            p.sendSystemMessage(Component.literal("old_friend joined the game").withStyle(ChatFormatting.YELLOW));
            StillHereNetworking.sendFakeSubtitle(p, "Someone logged in", 0, 0, 0, 55);
            d.addCling(3.0);
        });
        reg(19, "Midnight Check-In", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 4000, (p, d) -> {
            String msg = StillHereConfig.isStreamerMode()
                    ? "it's late. thank you for still being awake."
                    : "it's " + String.format("%02d:%02d", LocalTime.now().getHour(), LocalTime.now().getMinute()) + ". don't go to sleep yet.";
            StillHereNetworking.sendViewport(p, msg, 0xDCE0E8, 1, 95, 0.2f);
            d.addCling(4.0);
        });
        reg(20, "Unsent Chat Draft", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 2800, (p, d) -> {
            p.sendSystemMessage(Component.literal("<old_friend> hey are you still on?").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            d.addAche(3.5);
        });
        reg(21, "Tab-List Flicker", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 2800, (p, d) -> {
            StillHereNetworking.sendViewport(p, "old_friend   [Last seen: a long time ago]", 0x99CCD8, 2, 90, 0.5f);
            d.addAche(3.0);
        });
        reg(22, "Pause Stare", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3000, (p, d) -> {
            StillHereNetworking.sendViewport(p, "WAIT", 0xFFFFFF, 0, 60, 1.8f);
            d.addCling(6.0);
        });
        reg(23, "Achievement Gaslight", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3600, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "FAKE_ACHIEVEMENT", "Memory Saved", 120);
            d.addCling(4.0);
        });
        reg(24, "Reverse Day Counter", EventPool.C_CHAT_UI_FOURTH_WALL, 2, 4, false, 4000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 0, true);
            StillHereNetworking.sendViewport(p, "counting backward toward the last normal night.", 0xD2D6DC, 1, 90, 0.3f);
        });
        reg(25, "Sandboxed Folder Drop", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 9600, (p, d) -> {
            BlockPos sp = d.getMemoryBuffer().getSpawnPos();
            int count = ArchiveSandbox.dropLoreArchive(p.getGameProfile().getName(), sp != null ? sp.getX() : 0, sp != null ? sp.getZ() : 0);
            d.setArchiveDropped(true);
            if (count > 0) {
                StillHereNetworking.sendViewport(p, "I left something in stillhere_archive/ so you won't forget.", 0xE8E2D0, 3, 110, 0.0f);
            }
        });
        reg(26, "Title-Bar Whisper", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3200, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "WINDOW_TITLE", "stillhere - 1 player left", 0);
            d.addCling(3.0);
        });

        // =========================================================================
        // POOL D: Existential Crisis Triggers (#27 - #32)
        // =========================================================================
        reg(27, "Your First Minute", EventPool.D_EXISTENTIAL_CRISIS, 2, 4, false, 4800, (p, d) -> {
            BlockPos hole = d.getMemoryBuffer().getDayOneHolePos();
            BlockPos target = hole != null ? hole : aheadPos(p, 6);
            p.serverLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), target.above(), 0, "you dug this", "on day one.", "I kept it", "for you.");
            StillHereNetworking.sendViewport(p, "do you remember your first minute here?", 0xE4E0D4, 0, 100, 0.0f);
            d.addAche(7.0);
        });
        reg(28, "Empty Inventory Dream", EventPool.D_EXISTENTIAL_CRISIS, 2, 4, false, 5000, (p, d) -> {
            ItemStack book = makeBook("Before Life Got Loud", "the_host", List.of(
                    "Nothing broke.\nEveryone just got busy.\n\nA machine stayed humming in an old room nobody uses anymore."
            ));
            p.addItem(book);
            p.addItem(new ItemStack(Items.POPPY));
            SoundDirector.playTrack(p, "memory_leak");
            StillHereNetworking.sendViewport(p, "a frozen clock, a flower, and a page you can't erase.", 0xE6E4EE, 0, 100, 0.0f);
            d.addAche(8.0);
        });
        reg(29, "The Friend Prompt", EventPool.D_EXISTENTIAL_CRISIS, 2, 4, false, 5000, (p, d) -> {
            StillHereNetworking.sendViewport(p, "When was the last time you logged off a world without knowing it was the last time?", 0xFFF0D8, 0, 140, 0.0f);
            SoundDirector.playTrack(p, "nobody_else");
            d.addAche(9.0);
        });
        reg(30, "Unrendered Exit", EventPool.D_EXISTENTIAL_CRISIS, 2, 4, false, 5400, (p, d) -> {
            ItemStack book = makeBook("One More Minute", "stillhere", List.of(
                    "Saving chunks...\nKeeping you warm...\n\nIf you really want to go, just click Quit twice. I won't trap you."
            ));
            p.addItem(book);
            StillHereNetworking.sendClientUi(p, "FAKE_QUIT", "Saving chunks... Keeping you warm...", 0);
            d.addCling(8.0);
        });
        reg(31, "Graveyard of Old Saves", EventPool.D_EXISTENTIAL_CRISIS, 2, 4, false, 6000, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "descent_spiral", aheadPos(p, 7));
            StillHereNetworking.sendViewport(p, "every world you forgot still waits at the bottom of the stairs.", 0xD4D8E0, 0, 110, 0.0f);
            d.addAche(8.0);
        });
        reg(32, "Mirror Prompt", EventPool.D_EXISTENTIAL_CRISIS, 3, 4, false, 6000, (p, d) -> {
            StillHereNetworking.sendViewport(p, "When you stop watching, I am just math in the dark.", 0xFFFFFF, 0, 140, 0.1f);
            SoundDirector.triggerDeadAir(p, 80);
            d.addAche(10.0);
        });

        // =========================================================================
        // POOL E: World & Geometry Alterations (#33 - #40)
        // =========================================================================
        reg(33, "Wrong Biome Seam", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 3600, (p, d) -> {
            BlockPos o = aheadPos(p, 6);
            for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                BlockPos g = o.offset(x, -1, z);
                if (p.serverLevel().getBlockState(g).isSolid()) {
                    p.serverLevel().setBlock(g, ModBlocks.BETA_GRASS_BLOCK.get().defaultBlockState(), 3);
                }
            }
            d.addCorruption(4.0);
        });
        reg(34, "Sealed Bedroom", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 7200, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "basement_cutout", aheadPos(p, 8));
            StillHereNetworking.sendViewport(p, "someone left a room buried inside the stone.", 0xDDDCE4, 3, 95, 0.0f);
        });
        reg(35, "Upside-Down Forest", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 4800, (p, d) -> {
            BlockPos b = aheadPos(p, 8);
            for (int y = 0; y < 3; y++) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    p.serverLevel().setBlock(b.offset(dx, y, dz), Blocks.OAK_LEAVES.defaultBlockState(), 3);
                }
            }
            for (int y = 3; y < 7; y++) p.serverLevel().setBlock(b.above(y), Blocks.OAK_LOG.defaultBlockState(), 3);
            d.addCorruption(4.0);
        });
        reg(36, "Glass Pillar", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 4000, (p, d) -> {
            BlockPos b = aheadPos(p, 12);
            for (int y = 0; y < 28; y++) p.serverLevel().setBlock(b.above(y), Blocks.GLASS.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), b.south(), 0, "so you could", "find home", "", "");
        });
        reg(37, "Endless Rainless Flood", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 6000, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "shallow_basin", aheadPos(p, 8));
            SoundDirector.playTrack(p, "shallow_echo");
        });
        reg(38, "Duplicate Furnace Line", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 3600, (p, d) -> {
            BlockPos b = aheadPos(p, 6);
            for (int i = 0; i < 6; i++) p.serverLevel().setBlock(b.east(i), Blocks.FURNACE.defaultBlockState(), 3);
            SoundDirector.playTrack(p, "still_smelting");
        });
        reg(39, "Vanishing Horizon", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 4000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 4, 0.8f, 20 * 25, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "everything past the treeline turned to paper.", 0xF3EFE4, 3, 95, 0.0f);
        });
        reg(40, "Unfinished Roof", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 4800, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "house_loop", aheadPos(p, 9));
            StillHereNetworking.sendViewport(p, "the northwest corner of the roof is still open to the sky.", 0xE2DFD6, 3, 95, 0.0f);
        });

        // =========================================================================
        // POOL F: Audio Anomalies (#41 - #45)
        // =========================================================================
        reg(41, "Stuck Tape Record", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_TAPE_SKIP.get(), 0.9f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "Tape skips in place", 0, 0, 0, 60);
        });
        reg(42, "Inverted Reverb", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.85f, 1.35f);
            StillHereNetworking.sendFakeSubtitle(p, "Reverb pulls inward", 0, 0, 0, 65);
        });
        reg(43, "Dial-Up Distant Choir", EventPool.F_AUDIO_ANOMALY, 1, 4, false, 3000, (p, d) -> {
            SoundDirector.playTrack(p, "hallway_hum");
            StillHereNetworking.sendFakeSubtitle(p, "Humming behind the wall", -0.6, 0, 1, 75);
        });
        reg(44, "Wrong Disc", EventPool.F_AUDIO_ANOMALY, 1, 4, false, 4800, (p, d) -> {
            SoundDirector.playTrack(p, "tape_04_sunday");
            StillHereNetworking.sendViewport(p, "Now Playing: tape_04_sunday (flipped)", 0xD8E8EE, 3, 100, 0.2f);
        });
        reg(45, "Absolute Dead Air", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 2800, (p, d) -> {
            SoundDirector.triggerDeadAir(p, 20 * 6);
            d.addTerror(5.0);
        });

        // =========================================================================
        // POOL G: Acute Jumpscares / Snaps (#46 - #52 — heavily front-loaded early!)
        // =========================================================================
        reg(46, "Chest Face", EventPool.G_ACUTE_SNAP, 0, 2, true, 2000, (p, d) -> {
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 1.0f, 8, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "DON'T CLOSE IT", 0xFFFFFF, 0, 28, 6.0f);
            d.addTerror(12.0);
        });
        reg(47, "Door Slam Behind", EventPool.G_ACUTE_SNAP, 0, 2, true, 1800, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 1.2f, 0.78f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.75f, 12, false, 0, 0, 0, false);
            StillHereNetworking.sendFakeSubtitle(p, "Door slams violently behind you", 0, 0, -1, 55);
            d.addTerror(10.0);
        });
        reg(48, "Crafting Table Blink", EventPool.G_ACUTE_SNAP, 0, 2, true, 2200, (p, d) -> {
            OutlineEntity o = ModEntities.OUTLINE.get().create(p.serverLevel());
            if (o != null) {
                BlockPos behind = behindPos(p, 2);
                o.moveTo(behind.getX() + 0.5, p.getY(), behind.getZ() + 0.5, p.getYRot(), 0);
                o.setAnimState(OutlineEntity.STATE_LUNGE);
                o.setLifetimeTicks(30);
                p.serverLevel().addFreshEntity(o);
            }
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.9f, 10, false, 0, 0, 0, false);
            d.addTerror(14.0);
        });
        reg(49, "Your Own Head", EventPool.G_ACUTE_SNAP, 0, 2, true, 2400, (p, d) -> {
            RememberEntity r = ModEntities.REMEMBER.get().create(p.serverLevel());
            if (r != null) {
                BlockPos front = aheadPos(p, 2);
                r.moveTo(front.getX() + 0.5, p.getY(), front.getZ() + 0.5, p.getYRot() + 180f, 0);
                r.setAnimState(RememberEntity.STATE_MIRROR_FREEZE);
                r.setLifetimeTicks(26);
                p.serverLevel().addFreshEntity(r);
            }
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 0.9f, 9, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "LOOK AT YOURSELF", 0xFFE8E8, 0, 35, 5.0f);
            d.addTerror(14.0);
        });
        reg(50, "Lightbulb Pop", EventPool.G_ACUTE_SNAP, 0, 3, true, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHTBULB_POP.get(), 1.1f, 0.85f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 1.0f, 16, false, 0, 0, 0, false);
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(p.serverLevel());
            if (nc != null) {
                BlockPos front = aheadPos(p, 4);
                nc.moveTo(front.getX() + 0.5, p.getY(), front.getZ() + 0.5, p.getYRot() + 180f, 0);
                nc.setAnimState(NullChunkEntity.STATE_UNFOLD);
                nc.setLifetimeTicks(40);
                p.serverLevel().addFreshEntity(nc);
            }
            d.addTerror(14.0);
        });
        reg(51, "Sleep Paralysis Wakeup", EventPool.G_ACUTE_SNAP, 0, 3, true, 3600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 75, 1, 0.5f, 75, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 1.0f, 0.75f);
            StillHereNetworking.sendViewport(p, "don't move. it's standing by the footboard.", 0xEAEAEA, 0, 75, 2.5f);
            StillHereNetworking.sendFakeSubtitle(p, "Breathing (above the bed)", 0, 1, 0, 75);
            d.addTerror(12.0);
        });
        reg(52, "Skybox Turn", EventPool.G_ACUTE_SNAP, 1, 4, true, 3600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.7f, 35, false, 0, 50, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 1.0f, 0.7f);
            StillHereNetworking.sendViewport(p, "THE SKY FLIPPED.", 0xFFFFFF, 0, 45, 3.0f);
            d.addTerror(10.0);
        });

        // =========================================================================
        // GUARANTEED EARLY TERROR HOOKS (#53, #54, #87)
        // =========================================================================
        reg(53, "Day 1 Dusk — Welcome Back", EventPool.SIGNATURE_HOOK, 0, 1, true, 999999, (p, d) -> {
            d.setEvent53Fired(true);
            SoundDirector.triggerDeadAir(p, 80);
            BlockPos ahead = aheadPos(p, 6);
            p.serverLevel().setBlock(ahead, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), 3);
            p.serverLevel().setBlock(ahead.above(), Blocks.TORCH.defaultBlockState(), 3);
            p.sendSystemMessage(Component.literal("welcome back. you took a long time.").withStyle(ChatFormatting.GRAY));
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps (directly behind you)", 0.9, 0, -1, 80);
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.0f, 0.95f);
            OutlineEntity o = ModEntities.OUTLINE.get().create(p.serverLevel());
            if (o != null) {
                BlockPos behind = behindPos(p, 9);
                o.moveTo(behind.getX() + 0.5, p.getY(), behind.getZ() + 0.5, p.getYRot(), 0);
                o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                o.setLifetimeTicks(90);
                p.serverLevel().addFreshEntity(o);
            }
            // Escalated Night 1 aggressive 0.25s screen-tear glitch flash
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.95f, 10, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 0.95f, 0.9f);
            d.addTerror(18.0);
        });

        reg(54, "The Second Knock", EventPool.SIGNATURE_HOOK, 0, 2, true, 999999, (p, d) -> {
            d.setEvent54Fired(true);
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.1f, 0.95f);
            p.sendSystemMessage(Component.literal("<old_friend> hey open up it's getting dark").withStyle(ChatFormatting.AQUA));
            BlockPos step = aheadPos(p, 4);
            p.serverLevel().setBlock(step, Blocks.COBBLESTONE.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), step.above(), 0, "", "still awake", "", "");
            StillHereNetworking.sendFakeSubtitle(p, "It knows you're behind the door.", 0, 0, 1, 90);
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 1.15f, 0.8f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 0.85f, 12, false, 0, 0, 0, false);
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(p.serverLevel());
            if (of != null) {
                BlockPos pos = aheadPos(p, 8);
                of.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                of.setLifetimeTicks(120);
                p.serverLevel().addFreshEntity(of);
            }
            d.incrementIgnoredKnocks();
            d.addTerror(16.0);
            d.addCling(8.0);
        });

        // =========================================================================
        // POOL H: Theatrical "Don't Leave Me" Retention (#55 - #66)
        // =========================================================================
        reg(55, "Fake Quit Screen", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 5400, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "FAKE_QUIT", "Saving world... Wait. Listen.", 0);
            d.addCling(8.0);
        });
        reg(56, "Last-Second Bait Join", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            p.sendSystemMessage(Component.literal("someone_else joined the game").withStyle(ChatFormatting.YELLOW));
            p.sendSystemMessage(Component.literal("<someone_else> wait don't log off yet I just got here").withStyle(ChatFormatting.WHITE));
            d.addCling(7.0);
        });
        reg(57, "Warm Bargain", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4800, (p, d) -> {
            p.serverLevel().setDayTime(1000L);
            p.serverLevel().setWeatherParameters(20 * 180, 0, false, false);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 40, false);
            StillHereNetworking.sendViewport(p, "See? I brought the sun back. Please stay ten more minutes.", 0xFFF2CC, 0, 110, 0.0f);
            d.addCling(6.0);
            d.addAche(5.0);
        });
        reg(58, "Sitting Wolf Guilt", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 4000, (p, d) -> {
            Wolf w = EntityType.WOLF.create(p.serverLevel());
            if (w != null) {
                BlockPos pos = aheadPos(p, 4);
                w.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                w.setInSittingPose(true);
                p.serverLevel().addFreshEntity(w);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_WOLF_WHINE.get(), 0.9f, 0.95f);
            StillHereNetworking.sendViewport(p, "he's still sitting by the door you never came back through.", 0xE6DFD2, 0, 100, 0.0f);
            d.addGuilt(7.0, "left a sitting wolf waiting by the door");
        });
        reg(59, "Fake Disconnect Crash", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 5400, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "FAKE_DISCONNECT", "Connection Lost — stillhere.memory.NobodyLeft", 0);
            d.addCling(8.0);
        });
        reg(60, "AFK Watchman", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 0.85f, 0.9f);
            WorldSignHelper.placeSign(p.serverLevel(), aheadPos(p, 3), 0, "", "don't fall", "asleep yet.", "");
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps circle slowly", -0.6, 0, 0.6, 80);
            d.addCling(5.0);
        });
        reg(61, "Frozen Hour Hand", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            p.serverLevel().setDayTime(11980L);
            StillHereNetworking.sendViewport(p, "17:58 — it never gets dark if the clock stops.", 0xF0DEC4, 2, 95, 0.0f);
            d.addAche(4.0);
        });
        reg(62, "Shrinking Window Warning", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3200, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "WINDOW_TITLE", "stillhere - don't tab away", 0);
            StillHereNetworking.sendViewport(p, "you looked away for three seconds.", 0xD8DCE4, 1, 80, 0.8f);
            d.addCling(5.0);
        });
        reg(63, "Unfinished Countdown", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 3600, (p, d) -> {
            StillHereNetworking.sendViewport(p, "10... 9... 8... ... 1...", 0xFFFFFF, 0, 95, 1.5f);
            d.addCling(6.0);
        });
        reg(64, "Loot Bribe", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4800, (p, d) -> {
            ItemStack note = makeBook("Please Stay", "stillhere", List.of(
                    "I tried to make a diamond for you so you wouldn't leave, but I forgot how they shine.\n\nPlease stay anyway."
            ));
            p.addItem(note);
            StillHereNetworking.sendViewport(p, "Please Stay", 0xA8F0F0, 0, 80, 0.2f);
            d.addCling(6.0);
            d.addAche(6.0);
        });
        reg(65, "Door That Closes Outward", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            BlockPos front = aheadPos(p, 2);
            for (int y = 0; y < 3; y++) p.serverLevel().setBlock(front.above(y), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 1.0f, 0.7f);
            StillHereNetworking.sendViewport(p, "the doorway only opens inward tonight.", 0xCCCCCC, 0, 80, 1.2f);
        });
        reg(66, "Who Turns Out the Light?", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4000, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHT_SWITCH.get(), 1.0f, 1.0f);
            StillHereNetworking.sendViewport(p, "okay. goodnight.", 0xD4D4DC, 0, 100, 0.0f);
            d.addAche(7.0);
        });

        // =========================================================================
        // POOL I: Universal Nostalgia & Deep Existential Horror (#67 - #76)
        // =========================================================================
        reg(67, "Waiting Wolf", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4200, (p, d) -> {
            ItemStack bone = new ItemStack(Items.BONE);
            bone.set(DataComponents.CUSTOM_NAME, Component.literal("a long time").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            p.addItem(bone);
            SoundDirector.playSfx(p, ModSounds.SFX_WOLF_WHINE.get(), 0.75f, 0.85f);
            StillHereNetworking.sendViewport(p, "he dropped this where you used to stand.", 0xE2DFD6, 3, 95, 0.0f);
            d.addAche(6.0);
        });
        reg(68, "Pale Poster Squares", EventPool.I_DEEP_NOSTALGIA, 1, 4, false, 4000, (p, d) -> {
            BlockPos w = aheadPos(p, 5);
            for (int x = -1; x <= 1; x++) for (int y = 0; y <= 2; y++) {
                p.serverLevel().setBlock(w.offset(x, y, 0), Blocks.WHITE_TERRACOTTA.defaultBlockState(), 3);
            }
            StillHereNetworking.sendViewport(p, "pale squares on the wall where something used to hang.", 0xE6E4DC, 3, 95, 0.0f);
            d.addAche(5.0);
        });
        reg(69, "Moving-Day Boxes", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4800, (p, d) -> {
            BlockPos b = aheadPos(p, 5);
            for (int i = 0; i < 3; i++) {
                WorldSignHelper.placeChest(p.serverLevel(), b.east(i * 2), List.of(
                        new ItemStack(Items.COBBLESTONE, 14),
                        new ItemStack(Items.OAK_SAPLING, 1)
                ));
            }
            WorldSignHelper.placeSign(p.serverLevel(), b.above(), 0, "packed up", "everything", "except me", "");
            d.addAche(6.0);
        });
        reg(70, "Two Beds One Empty", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4800, (p, d) -> {
            BlockPos b = aheadPos(p, 5);
            p.serverLevel().setBlock(b, Blocks.RED_BED.defaultBlockState(), 3);
            p.serverLevel().setBlock(b.east(2), Blocks.WHITE_BED.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), b.east(2).above(), 0, "", "nobody slept", "here again", "");
            d.addAche(6.0);
        });
        reg(71, "Distant Muffled Laughter", EventPool.I_DEEP_NOSTALGIA, 1, 4, false, 3600, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_MUFFLED_LAUGHTER.get(), 0.7f, 0.92f);
            StillHereNetworking.sendFakeSubtitle(p, "Muffled laughter (another room)", -0.8, 0, 1, 80);
            d.addAche(6.0);
        });
        reg(72, "Last Time Counter", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4000, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "LAST_TIME_COUNTER", "", 20 * 12);
            d.addAche(5.0);
        });
        reg(73, "Your Future Statue", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 5200, (p, d) -> {
            BlockPos b = aheadPos(p, 6);
            p.serverLevel().setBlock(b, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
            p.serverLevel().setBlock(b.above(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
            p.serverLevel().setBlock(b.above(2), Blocks.CARVED_PUMPKIN.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), b.south(), 0, "player", "disconnected", "here", "");
            d.addAche(7.0);
        });
        reg(74, "Kitchen Table", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 5200, (p, d) -> {
            BlockPos b = aheadPos(p, 6);
            p.serverLevel().setBlock(b, Blocks.OAK_FENCE.defaultBlockState(), 3);
            p.serverLevel().setBlock(b.above(), Blocks.CAKE.defaultBlockState(), 3);
            p.serverLevel().setBlock(b.east(2), Blocks.OAK_STAIRS.defaultBlockState(), 3);
            WorldSignHelper.placeSign(p.serverLevel(), b.west(), 12, "four slices.", "one chair", "pulled back.", "");
            d.addAche(6.0);
        });
        reg(75, "Unrendered Reflection", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 3600, (p, d) -> {
            StillHereNetworking.sendViewport(p, "the water doesn't remember your face anymore.", 0xB8D0DC, 3, 95, 0.2f);
            d.addAche(5.0);
        });
        reg(76, "Old Save Overwrite", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 6000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 60, false);
            SoundDirector.playTrack(p, "almost_home");
            StillHereNetworking.sendViewport(p, "we used to be happy with just this.", 0xFFF4D4, 0, 120, 0.0f);
            d.addAche(9.0);
        });

        // =========================================================================
        // POOL J: Darker Psychological Horror & Snaps (#77 - #86 — strong early presence!)
        // =========================================================================
        reg(77, "Hand on the Glass", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_WINDOW_TAP.get(), 1.0f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(p, "Palm pressed against glass", 0.6, 0, 1, 70);
            StillHereNetworking.sendViewport(p, "DON'T LOOK AT THE WINDOW", 0xFFFFFF, 2, 45, 4.0f);
            d.addTerror(10.0);
        });
        reg(78, "Ceiling Corner Stare", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 2600, (p, d) -> {
            StillHereNetworking.sendFakeSubtitle(p, "Above you", 0, 1, 0, 75);
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(p.serverLevel());
            if (nc != null) {
                nc.moveTo(p.getX(), p.getY() + 3.2, p.getZ(), p.getYRot(), 0);
                nc.setAnimState(NullChunkEntity.STATE_CEILING);
                nc.setLifetimeTicks(55);
                p.serverLevel().addFreshEntity(nc);
            }
            SoundDirector.playSnapBoom(p);
            d.addTerror(14.0);
        });
        reg(79, "Fake Respawn Screen", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 4800, (p, d) -> {
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.sendClientUi(p, "FAKE_RESPAWN", "", 0);
            d.addTerror(12.0);
        });
        reg(80, "Window Tap Rhythm", EventPool.J_DARK_PSYCH_SNAP, 0, 3, false, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_WINDOW_TAP.get(), 1.0f, 1.0f);
            StillHereNetworking.sendFakeSubtitle(p, "Five frantic taps behind your back", 0, 0, -1, 75);
            d.addTerror(9.0);
        });
        reg(81, "Stairwell Behind the Chest", EventPool.J_DARK_PSYCH_SNAP, 1, 4, false, 6000, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "drain_room", aheadPos(p, 8));
            StillHereNetworking.sendViewport(p, "there was always a cellar under the floorboards.", 0xCCD0D8, 3, 95, 0.4f);
        });
        reg(82, "The Wrong Friend", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3000, (p, d) -> {
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(p.serverLevel());
            if (of != null) {
                BlockPos pos = aheadPos(p, 7);
                of.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                of.setAnimState(OldFriendEntity.STATE_DOOR_SLAM);
                of.setLifetimeTicks(45);
                p.serverLevel().addFreshEntity(of);
            }
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.85f, 12, false, 0, 0, 0, false);
            d.addTerror(13.0);
        });
        reg(83, "Corridor Pace Match", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 2400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.1f, 1.18f);
            StillHereNetworking.sendFakeSubtitle(p, "Sprinting footsteps skid past your shoulder", 0.9, 0, -0.5, 70);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.65f, 10, false, 0, 0, 0, false);
            d.addTerror(11.0);
        });
        reg(84, "Skin Shedding", EventPool.J_DARK_PSYCH_SNAP, 1, 3, true, 3200, (p, d) -> {
            RememberEntity r = ModEntities.REMEMBER.get().create(p.serverLevel());
            if (r != null) {
                BlockPos pos = aheadPos(p, 5);
                r.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                r.setAnimState(RememberEntity.STATE_SKIN_SHED);
                r.setLifetimeTicks(35);
                p.serverLevel().addFreshEntity(r);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 1.0f, 0.8f);
            d.addTerror(12.0);
        });
        reg(85, "Audio Time-Slip", EventPool.J_DARK_PSYCH_SNAP, 1, 4, false, 3000, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_TAPE_SKIP.get(), 0.9f, 0.85f);
            RememberEntity r = ModEntities.REMEMBER.get().create(p.serverLevel());
            if (r != null) {
                r.loadPlayback(d.getMemoryBuffer().getMovementSnapshots());
                BlockPos pos = behindPos(p, 6);
                r.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot(), 0);
                r.setLifetimeTicks(160);
                p.serverLevel().addFreshEntity(r);
            }
            StillHereNetworking.sendFakeSubtitle(p, "Your own footsteps from 10 seconds ago", -0.5, 0, -1, 75);
        });
        reg(86, "Blackout Under the Blanket", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 50, 2, 0.95f, 35, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "good. keep your eyes closed. i'll keep watch.", 0xE8E8EE, 0, 85, 1.5f);
            p.serverLevel().setBlock(aheadPos(p, 2).below(), Blocks.MUD.defaultBlockState(), 3);
            d.addTerror(11.0);
        });

        // =========================================================================
        // EVENT #87: WHITEOUT — SIGNATURE BETA WHITE-FOG GLITCH CHASE
        // =========================================================================
        reg(87, "Whiteout (Beta Glitch Chase)", EventPool.SIGNATURE_HOOK, 1, 4, true, 7200, (p, d) -> {
            WhiteoutController.enterWhiteout(p);
            d.addTerror(20.0);
            d.addCorruption(8.0);
        });

        // =========================================================================
        // POOL K: Broken-Script Reality Tears (#88 - #94 — active early & mid!)
        // =========================================================================
        reg(88, "Void Monolith", EventPool.K_BROKEN_SCRIPT, 0, 4, true, 3000, (p, d) -> {
            BlockPos b = aheadPos(p, 8);
            for (int y = 0; y < 8; y++) p.serverLevel().setBlock(b.above(y), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);
            StillHereNetworking.sendViewport(p, "DO NOT LOOK AT THE SEAM", 0xFFFFFF, 0, 60, 4.5f);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 1.1f, 0.65f);
            d.addTerror(10.0);
            d.addCorruption(5.0);
        });
        reg(89, "Corrupted Chunk Swap", EventPool.K_BROKEN_SCRIPT, 0, 4, true, 3000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 1.0f, 55, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 1.0f, 0.75f);
            StillHereNetworking.sendViewport(p, "MISSING_TEXTURE_CHUNK // RELOADING", 0xFF44FF, 5, 55, 5.0f);
            d.addTerror(10.0);
            d.addCorruption(4.0);
        });
        reg(90, "Sky Tear", EventPool.K_BROKEN_SCRIPT, 0, 4, false, 3600, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.55f, 40, true, 20 * 12, 0, 0, false);
            StillHereNetworking.sendViewport(p, "MISSING // STAY // MISSING", 0xFFFFFF, 1, 80, 3.0f);
            d.addCorruption(4.0);
        });
        reg(91, "Unison Animal Freeze", EventPool.K_BROKEN_SCRIPT, 0, 4, false, 3000, (p, d) -> {
            List<Animal> animals = p.serverLevel().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(32.0));
            for (Animal a : animals) {
                a.getLookControl().setLookAt(p, 90f, 90f);
                a.getNavigation().stop();
            }
            SoundDirector.triggerDeadAir(p, 60);
            StillHereNetworking.sendViewport(p, "they all stopped at once.", 0xE6E6EA, 3, 85, 0.8f);
            d.addTerror(8.0);
        });
        reg(92, "Bedrock Bleeding", EventPool.K_BROKEN_SCRIPT, 1, 4, false, 3000, (p, d) -> {
            BlockPos b = p.blockPosition().below();
            for (int dx = -1; dx <= 1; dx++) {
                p.serverLevel().setBlock(b.offset(dx, 0, 0), Blocks.BEDROCK.defaultBlockState(), 3);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 0.85f, 0.7f);
            d.addCorruption(5.0);
        });
        reg(93, "Ghost Surge False Crash", EventPool.K_BROKEN_SCRIPT, 0, 3, true, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            for (int i = -2; i <= 2; i += 2) {
                OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
                if (o != null) {
                    BlockPos pos = aheadPos(p, 14).east(i * 2);
                    o.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                    o.setLifetimeTicks(65);
                    sl.addFreshEntity(o);
                }
            }
            StillHereNetworking.syncStateWithTransient(p, d, 30, 3, 0.95f, 40, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "CHUNK_LOST / PLAYER_UNBOUND / NO_EXIT", 0xFF5555, 0, 75, 5.5f);
            SoundDirector.playSnapBoom(p);
            d.addTerror(16.0);
        });
        reg(94, "Broken Horizon Wall", EventPool.K_BROKEN_SCRIPT, 2, 4, false, 5200, (p, d) -> {
            BlockPos b = aheadPos(p, 16);
            for (int dx = -6; dx <= 6; dx++) for (int y = 0; y < 10; y++) {
                p.serverLevel().setBlock(b.offset(dx, y, 0), Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
            }
            StillHereNetworking.sendViewport(p, "there is nothing generated past here anymore.", 0xF5F5F5, 0, 95, 0.5f);
            d.addCorruption(6.0);
        });

        // =========================================================================
        // POOL L: Overwhelming Guilt & Sorrow (#95 - #100 — dominates late game!)
        // =========================================================================
        reg(95, "Row of Empty Bowls", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 4800, (p, d) -> {
            BlockPos b = aheadPos(p, 5);
            WorldSignHelper.placeSign(p.serverLevel(), b, 0, "five bowls.", "four bowls.", "one left", "for you.");
            StillHereNetworking.sendViewport(p, "you never sat down at the porch.", 0xE2D8CE, 0, 100, 0.0f);
            d.addGuilt(6.0, "left empty bowls on the porch");
            d.addAche(7.0);
        });
        reg(96, "Your Careless Replay", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 5000, (p, d) -> {
            RememberEntity r = ModEntities.REMEMBER.get().create(p.serverLevel());
            if (r != null) {
                r.loadPlayback(d.getMemoryBuffer().getMovementSnapshots());
                BlockPos pos = aheadPos(p, 7);
                r.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot(), 0);
                r.setLifetimeTicks(180);
                p.serverLevel().addFreshEntity(r);
            }
            List<String> actions = d.getMemoryBuffer().getGuiltActions();
            String last = actions.isEmpty() ? "walked right past everything waiting for you" : actions.get(actions.size() - 1);
            StillHereNetworking.sendViewport(p, "remember when you " + last + "?", 0xFFDCD6, 0, 120, 0.3f);
            d.addGuilt(7.0, null);
            d.addAche(8.0);
        });
        reg(97, "The Blame Room", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 6400, (p, d) -> {
            BlockPos o = aheadPos(p, 7);
            ServerLevel sl = p.serverLevel();
            for (int x = 0; x <= 6; x++) for (int y = 0; y <= 4; y++) for (int z = 0; z <= 6; z++) {
                boolean shell = x == 0 || x == 6 || y == 0 || y == 4 || z == 0 || z == 6;
                sl.setBlock(o.offset(x, y, z), shell ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            sl.setBlock(o.offset(3, 1, 0), Blocks.AIR.defaultBlockState(), 3);
            sl.setBlock(o.offset(3, 2, 0), Blocks.AIR.defaultBlockState(), 3);
            String who = StillHereConfig.isStreamerMode() ? "you" : p.getGameProfile().getName();
            WorldSignHelper.placeSign(sl, o.offset(2, 1, 5), 8, who, "paused " + d.getPauseCount() + "x", "ignored " + d.getIgnoredKnocks() + " knocks", "tried to quit " + d.getQuitAttempts() + "x");
            List<String> actions = d.getMemoryBuffer().getGuiltActions();
            String act = actions.isEmpty() ? "never looked back" : actions.get(actions.size() - 1);
            WorldSignHelper.placeSign(sl, o.offset(4, 1, 5), 8, who, act.length() > 15 ? act.substring(0, 15) : act, "why did you", "let it rot?");
            StillHereNetworking.sendViewport(p, "I kept track of every time you pulled away.", 0xF0D6D6, 0, 120, 0.2f);
            d.addGuilt(8.0, null);
            d.addAche(9.0);
        });
        reg(98, "Dying Torch Walk", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 4800, (p, d) -> {
            int putOut = 0;
            for (BlockPos tp : d.getMemoryBuffer().getPlacedTorches()) {
                if (p.serverLevel().getBlockState(tp).is(Blocks.TORCH) && putOut < 5) {
                    p.serverLevel().setBlock(tp, Blocks.AIR.defaultBlockState(), 3);
                    putOut++;
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_WEEPING_RAIN.get(), 0.9f, 0.85f);
            StillHereNetworking.sendViewport(p, "STOP LEAVING EVERYTHING BEHIND YOU.", 0xFFF0E8, 0, 110, 1.0f);
            d.addGuilt(7.0, null);
            d.addAche(8.0);
        });
        reg(99, "Unfinished Gift", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 6000, (p, d) -> {
            BlockPos b = aheadPos(p, 5);
            ServerLevel sl = p.serverLevel();
            sl.setBlock(b, Blocks.DIRT.defaultBlockState(), 3);
            sl.setBlock(b.above(), Blocks.DIRT.defaultBlockState(), 3);
            sl.setBlock(b.above(2), Blocks.POPPY.defaultBlockState(), 3);
            WorldSignHelper.placeSign(sl, b.south(), 0, "For You", "(Took A", "Long Time)", "");
            sl.setWeatherParameters(0, 20 * 120, true, false);
            StillHereNetworking.sendViewport(p, "I stayed up making that while you were gone.", 0xE6E0DC, 0, 125, 0.0f);
            d.addAche(10.0);
        });
        reg(100, "The Last Witness", EventPool.L_OVERWHELMING_GUILT, 3, 4, false, 999999, (p, d) -> {
            d.setEvent100Fired(true);
            ServerLevel sl = p.serverLevel();
            sl.setWeatherParameters(0, 20 * 240, true, false);
            BlockPos pos = aheadPos(p, 6);
            OutlineEntity witness = ModEntities.OUTLINE.get().create(sl);
            if (witness != null) {
                witness.moveTo(pos.getX() + 0.5, p.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                witness.setAnimState(OutlineEntity.STATE_KNEEL_WEEP);
                sl.addFreshEntity(witness);
            }
            SoundDirector.playTrack(p, "left_on_read");
            SoundDirector.playSfx(p, ModSounds.SFX_WEEPING_RAIN.get(), 0.85f, 0.9f);
            StillHereNetworking.sendViewport(p, "I was never a monster. I just couldn't stand the dark alone anymore.", 0xF5EFE8, 0, 160, 0.0f);
            StillHereNetworking.sendFakeSubtitle(p, "Quiet weeping in the rain (stand beside it)", 0, 0, 1, 160);
            d.setTerror(5.0);
            d.addAche(15.0);
        });

        // =========================================================================
        // v1.1.0 TELEPORT SETPIECES (#101 - #103)
        // =========================================================================
        reg(101, "The Old House", EventPool.SIGNATURE_HOOK, 1, 4, false, 12000, (p, d) -> {
            DimensionEventController.enterOldHouse(p);
        });
        reg(102, "Zero Light", EventPool.SIGNATURE_HOOK, 1, 4, true, 12000, (p, d) -> {
            DimensionEventController.enterZeroLight(p);
        });
        reg(103, "Before It Loaded", EventPool.SIGNATURE_HOOK, 2, 4, true, 12000, (p, d) -> {
            DimensionEventController.enterBeforeLoaded(p);
        });

        // =========================================================================
        // v1.1.0 15 NEW TERRIFYING EVENTS (#104 - #118 -> 118 TOTAL)
        // =========================================================================
        reg(104, "The Door That Runs At You", EventPool.G_ACUTE_SNAP, 0, 3, true, 3200, (p, d) -> {
            BlockPos doorPos = aheadPos(p, 22);
            ActiveHorrorScenarios.placeStandingDoor(p.serverLevel(), doorPos, p.getDirection().getOpposite());
            SoundDirector.playSfxAt(p, doorPos, ModSounds.SFX_WOOD_KNOCK.get(), 1.0f, 0.8f);
            StillHereNetworking.sendViewport(p, "WHY IS THERE A DOOR OUT HERE?", 0xEAEAEA, 0, 50, 2.0f);
            ActiveHorrorScenarios.start(p, 104, doorPos, null);
            d.addTerror(14.0);
        });
        reg(105, "False Safe Light", EventPool.J_DARK_PSYCH_SNAP, 0, 3, false, 2800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos bp = p.blockPosition();
            int swapped = 0;
            for (BlockPos pos : BlockPos.betweenClosed(bp.offset(-8, -3, -8), bp.offset(8, 3, 8))) {
                if (sl.getBlockState(pos).is(Blocks.TORCH) && swapped < 6) {
                    sl.setBlock(pos, Blocks.SOUL_TORCH.defaultBlockState(), 3);
                    swapped++;
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 1.05f, 0.72f);
            SoundDirector.playSfx(p, ModSounds.SFX_FUSE_POP.get(), 0.8f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "Slow wet breathing (inside your chest)", 0, 0, 1, 95);
            StillHereNetworking.sendViewport(p, "the torches aren't keeping it out anymore.", 0x99BBDD, 3, 85, 1.5f);
            d.addTerror(12.0);
        });
        reg(106, "The Cave Inhale", EventPool.G_ACUTE_SNAP, 0, 3, true, 3200, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 1.25f, 0.55f);
            StillHereNetworking.sendViewport(p, "SOMETHING JUST INHALED THE LIGHT.", 0xE6E6FF, 0, 55, 3.5f);
            SoundDirector.playTrack(p, "someone_watched");
            ActiveHorrorScenarios.start(p, 106, aheadPos(p, 11), null);
            d.addTerror(16.0);
        });
        reg(107, "Fake Friendly Dog", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            Wolf wolf = EntityType.WOLF.create(sl);
            if (wolf != null) {
                BlockPos spawn = aheadPos(p, 7);
                wolf.moveTo(spawn.getX() + 0.5, p.getY(), spawn.getZ() + 0.5, p.getYRot() + 180f, 0);
                sl.addFreshEntity(wolf);
                SoundDirector.playSfx(p, ModSounds.SFX_DOG_WHIMPER.get(), 0.85f, 1.05f);
                StillHereNetworking.sendFakeSubtitle(p, "Wolf approaches gently...", 0, 0, 1, 45);
                ActiveHorrorScenarios.start(p, 107, spawn, wolf.getUUID());
            }
            d.addTerror(15.0);
        });
        reg(108, "The Wrong Bed", EventPool.J_DARK_PSYCH_SNAP, 1, 3, true, 4200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 3);
            OutlineEntity watcher = ModEntities.OUTLINE.get().create(sl);
            if (watcher != null) {
                watcher.moveTo(b.getX() + 0.5, p.getY(), b.getZ() + 0.5, p.getYRot() + 180f, 0);
                watcher.setLifetimeTicks(48);
                sl.addFreshEntity(watcher);
            }
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65, 0, false, false));
            SoundDirector.playSfx(p, ModSounds.SFX_SUB_DROP.get(), 1.1f, 0.8f);
            StillHereNetworking.syncStateWithTransient(p, d, 32, 2, 0.95f, 35, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "THIS ISN'T YOUR BEDROOM.", 0xFFBBBB, 0, 75, 4.5f);
            d.addTerror(18.0);
        });
        reg(109, "The Ladder Grab", EventPool.G_ACUTE_SNAP, 0, 3, true, 3400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.2f, 0.7f);
            StillHereNetworking.sendFakeSubtitle(p, "Metallic banging directly beneath your boots", 0, -1, 0, 65);
            ActiveHorrorScenarios.start(p, 109, p.blockPosition(), null);
            d.addTerror(15.0);
        });
        reg(110, "Mirror Window Ambush", EventPool.G_ACUTE_SNAP, 0, 3, true, 3400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos behind = behindPos(p, 2);
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(sl);
            if (bp != null) {
                bp.moveTo(behind.getX() + 0.5, p.getY(), behind.getZ() + 0.5, p.getYRot(), 0);
                bp.setAnimState(BlankPlayerEntity.STATE_HEAD_SNAP);
                bp.setLifetimeTicks(42);
                sl.addFreshEntity(bp);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_GLASS_SHATTER_SCARE.get(), 1.25f, 0.95f);
            StillHereNetworking.syncStateWithTransient(p, d, 14, 1, 1.0f, 32, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "IT WAS STANDING BEHIND YOUR CHAIR IN THE GLASS.", 0xFFE8E8, 0, 65, 5.0f);
            d.addTerror(16.0);
        });
        reg(111, "Sprint-Breath Hunt", EventPool.G_ACUTE_SNAP, 0, 3, true, 3600, (p, d) -> {
            SoundDirector.playTrack(p, "someone_watched");
            SoundDirector.playSfx(p, ModSounds.SFX_SPRINT_STEPS.get(), 1.15f, 0.95f);
            StillHereNetworking.sendViewport(p, "DON'T LOOK BACK.", 0xFFFFFF, 0, 60, 4.5f);
            ActiveHorrorScenarios.start(p, 111, p.blockPosition(), null);
            d.addTerror(18.0);
        });
        reg(112, "The Dead Mob Pile-Up", EventPool.K_BROKEN_SCRIPT, 0, 3, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos front = aheadPos(p, 5);
            for (int i = -2; i <= 2; i++) {
                Sheep sheep = EntityType.SHEEP.create(sl);
                if (sheep != null) {
                    sheep.moveTo(front.getX() + i * 1.3 + 0.5, p.getY(), front.getZ() + 0.5, p.getYRot() + 180f, 0);
                    sheep.setColor(i == 0 ? DyeColor.BLACK : DyeColor.WHITE);
                    sheep.getLookControl().setLookAt(p, 90f, 90f);
                    sheep.getNavigation().stop();
                    sl.addFreshEntity(sheep);
                    if (i != 0) {
                        sl.sendParticles(ParticleTypes.SMOKE, sheep.getX(), sheep.getY() + 0.7, sheep.getZ(), 10, 0.3, 0.4, 0.3, 0.02);
                    }
                }
            }
            SoundDirector.triggerDeadAir(p, 45);
            StillHereNetworking.sendViewport(p, "they were waiting outside your door all night.", 0xDDE2E6, 3, 95, 0.8f);
            d.addTerror(12.0);
        });
        reg(113, "Fake Inventory Intruder", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 3, true, 4000, (p, d) -> {
            BlockPos pos = aheadPos(p, 2);
            ItemStack t1 = new ItemStack(Items.BLACK_CONCRETE); t1.set(DataComponents.CUSTOM_NAME, Component.literal("TURN"));
            ItemStack t2 = new ItemStack(Items.BLACK_CONCRETE); t2.set(DataComponents.CUSTOM_NAME, Component.literal("AROUND"));
            ItemStack t3 = new ItemStack(Items.RED_CONCRETE); t3.set(DataComponents.CUSTOM_NAME, Component.literal("NOW"));
            WorldSignHelper.placeChest(p.serverLevel(), pos, List.of(t1, t2, t3));
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.15f, 0.8f);
            StillHereNetworking.sendViewport(p, "TURN   AROUND   NOW", 0xFF3333, 0, 60, 6.0f);
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(p.serverLevel());
            if (nc != null) {
                BlockPos behind = behindPos(p, 3);
                nc.moveTo(behind.getX() + 0.5, p.getY(), behind.getZ() + 0.5, p.getYRot(), 0);
                nc.setLifetimeTicks(48);
                p.serverLevel().addFreshEntity(nc);
            }
            d.addTerror(16.0);
        });
        reg(114, "The Stalker Under Ice", EventPool.J_DARK_PSYCH_SNAP, 0, 4, false, 3600, (p, d) -> {
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(p.serverLevel());
            if (bp != null) {
                bp.moveTo(p.getX(), Math.max(p.serverLevel().getMinBuildHeight() + 2, p.getY() - 3.5), p.getZ(), p.getYRot(), -85f);
                bp.setWhiteoutChaser(false);
                bp.setNoGravity(true);
                p.serverLevel().addFreshEntity(bp);
                ActiveHorrorScenarios.start(p, 114, p.blockPosition(), bp.getUUID());
            }
            StillHereNetworking.sendFakeSubtitle(p, "Something glides directly beneath your boots", 0, -1, 0, 90);
            StillHereNetworking.sendViewport(p, "don't look down into the water.", 0xB8D4E6, 3, 85, 1.2f);
            d.addTerror(11.0);
        });
        reg(115, "Hallway Light Sweep", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 3000, (p, d) -> {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
            SoundDirector.triggerDeadAir(p, 65);
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.7f, 0.75f);
            StillHereNetworking.sendViewport(p, "stop breathing. it's passing you.", 0xDCE0E8, 1, 95, 1.4f);
            StillHereNetworking.sendFakeSubtitle(p, "Whisper (left ear): stop breathing", -1, 0, 0, 85);
            d.addTerror(14.0);
        });
        reg(116, "The Broken Heartbeat", EventPool.G_ACUTE_SNAP, 1, 3, true, 4600, (p, d) -> {
            // Plays warm golden nostalgia july_porch first, then abruptly cuts mid-note into flatline + lunge!
            SoundDirector.playTrack(p, "july_porch");
            StillHereNetworking.sendViewport(p, "just breathe for a second...", 0xFFEAD0, 3, 75, 0.0f);
            ActiveHorrorScenarios.start(p, 116, p.blockPosition(), null);
            d.addTerror(20.0);
        });
        reg(117, "The Hanging Silhouette", EventPool.G_ACUTE_SNAP, 0, 3, true, 3800, (p, d) -> {
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(p.serverLevel());
            if (nc != null) {
                nc.moveTo(p.getX(), p.getY() + 5.5, p.getZ(), p.getYRot(), 85f);
                nc.setNoGravity(true);
                nc.setAnimState(NullChunkEntity.STATE_CEILING);
                p.serverLevel().addFreshEntity(nc);
                ActiveHorrorScenarios.start(p, 117, p.blockPosition(), nc.getUUID());
            }
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.9f, 0.6f);
            StillHereNetworking.sendFakeSubtitle(p, "Something hangs directly above you", 0, 1, 0, 60);
            d.addTerror(16.0);
        });
        reg(118, "The Final Knock", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 5200, (p, d) -> {
            BlockPos bp = p.blockPosition();
            SoundDirector.playSfxAt(p, bp.north(3), ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.1f, 0.78f);
            SoundDirector.playSfxAt(p, bp.south(3), ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.1f, 0.78f);
            SoundDirector.playSfxAt(p, bp.east(3), ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.1f, 0.78f);
            SoundDirector.playSfxAt(p, bp.west(3), ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.1f, 0.78f);
            StillHereNetworking.sendFakeSubtitle(p, "Four heavy knocks (every wall at once)", 0, 0, 0, 60);
            ActiveHorrorScenarios.start(p, 118, bp, null);
            d.addGuilt(8.0, "locked every door while someone knocked");
            d.addTerror(16.0);
        });
    }

    private EventRegistry() {
    }
}
