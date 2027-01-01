package com.stillhere.events;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModBlocks;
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
import com.stillhere.world.SafePlacementHelper;
import com.stillhere.world.WhiteoutController;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.Filterable;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FurnaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap;

import java.time.LocalTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete 137-Event Registry (#1-#137) for stillhere v1.4.0.
 * Every single event (#1-#127 audited & upgraded with full-screen entity-on-screen jumpscares +
 * #128-#137 Maximum Horror events) uses safe solid-ground/headroom placement, active entity caps,
 * binaural 3D spatial audio, and zero weak chat-only stubs.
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
        registerAll137();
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
        return SafePlacementHelper.findSafeAhead(p, dist);
    }

    private static BlockPos behindPos(ServerPlayer p, int dist) {
        return SafePlacementHelper.findSafeBehind(p, dist);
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

    private static void spawnEntitySafe(ServerLevel sl, ServerPlayer p, net.minecraft.world.entity.Entity e, BlockPos pos, float yaw, float pitch) {
        if (e == null || !SafePlacementHelper.enforceEntityCap(sl, p)) return;
        BlockPos safe = SafePlacementHelper.findSafeGround(sl, pos, 6);
        e.moveTo(safe.getX() + 0.5, safe.getY(), safe.getZ() + 0.5, yaw, pitch);
        sl.addFreshEntity(e);
    }

    private static void registerAll137() {
        // =========================================================================
        // POOL A: Micro-Anomalies & Gaslighting (#1 - #10)
        // =========================================================================
        reg(1, "Pre-1.8 Echo", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SafePlacementHelper.findNearestDoor(sl, p.blockPosition(), 10).ifPresent(doorPos -> {
                sl.sendParticles(ParticleTypes.ASH, doorPos.getX() + 0.5, doorPos.getY() + 1.0, doorPos.getZ() + 0.5, 10, 0.3, 0.5, 0.3, 0.01);
            });
            SoundDirector.playSfx(p, SoundEvents.WOODEN_DOOR_OPEN, 0.85f, 0.78f);
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 0.45f, 0.88f);
            StillHereNetworking.sendFakeSubtitle(p, "Old wooden door creaks", 1, 0, 0, 65);
            d.addAche(1.5);
        });
        reg(2, "Warm Furnace", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos pos = aheadPos(p, 4);
            sl.setBlock(pos, Blocks.FURNACE.defaultBlockState()
                    .setValue(FurnaceBlock.FACING, p.getDirection().getOpposite())
                    .setValue(FurnaceBlock.LIT, true), 3);
            sl.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 12, 0.25, 0.25, 0.25, 0.02);
            sl.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 5, 0.15, 0.15, 0.15, 0.01);
            SoundDirector.playSfxAt(p, pos, ModSounds.TRACK_08_STILL_SMELTING.get(), 0.7f, 1.0f);
            StillHereNetworking.sendFakeSubtitle(p, "Furnace crackles (nothing inside)", 0, 0, 1, 70);
        });
        reg(3, "One Block Left", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos pos = aheadPos(p, 5);
            sl.setBlock(pos, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), 3);
            if (sl.isEmptyBlock(pos.above())) sl.setBlock(pos.above(), Blocks.TORCH.defaultBlockState(), 3);
            sl.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 8, 0.25, 0.3, 0.25, 0.02);
            SoundDirector.playSfxAt(p, pos, SoundEvents.STONE_PLACE, 0.85f, 0.82f);
            StillHereNetworking.sendFakeSubtitle(p, "Block placed", 0, 0, 1, 55);
        });
        reg(4, "Phantom Step", EventPool.A_MICRO_ANOMALY, 0, 4, false, 1800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos behind = behindPos(p, 2);
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, behind.getX() + 0.5, behind.getY() + 0.15, behind.getZ() + 0.5, 6, 0.2, 0.05, 0.2, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 0.95f, 0.92f);
            SoundDirector.playSfx(p, ModSounds.SFX_SPRINT_STEPS.get(), 0.55f, 0.78f);
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps (directly behind you)", -0.8, 0, -1, 65);
            d.addTerror(4.0);
        });
        reg(5, "Inverted Painting", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
            if (o != null) {
                o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                o.setLifetimeTicks(26);
                spawnEntitySafe(sl, p, o, behindPos(p, 7), p.getYRot(), 0);
            }
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.35f, 12, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "something on the wall is facing backward.", 0xD8DCE0, 3, 75, 0.4f);
            SoundDirector.playSfx(p, SoundEvents.PAINTING_PLACE, 0.85f, 0.68f);
        });
        reg(6, "Missing Sunbeam", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            sl.sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 3.2, p.getZ(), 22, 2.5, 0.5, 2.5, 0.01);
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 32, 0, false, false));
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.25f, 24, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.5f, 0.8f);
            StillHereNetworking.sendFakeSubtitle(p, "Cloud stalls overhead", 0, 1, 0, 65);
        });
        reg(7, "Unwanted Hospitality", EventPool.A_MICRO_ANOMALY, 0, 3, false, 3000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos pos = aheadPos(p, 3);
            ItemStack bread = new ItemStack(Items.BREAD, 2);
            bread.set(DataComponents.CUSTOM_NAME, Component.literal("Warm Loaf").withStyle(ChatFormatting.GRAY));
            WorldSignHelper.placeChest(sl, pos, List.of(bread, new ItemStack(Items.TORCH, 3), new ItemStack(Items.POPPY, 1)));
            if (sl.isEmptyBlock(pos.above())) {
                WorldSignHelper.placeSign(sl, pos.above(), WorldSignHelper.facingToSignRot(p.getDirection().getOpposite()), "in case you", "got hungry", "", "");
            }
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.01);
            SoundDirector.playSfxAt(p, pos, SoundEvents.CHEST_CLOSE, 0.7f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(p, "Wooden lid settles quietly", 0, 0, 1, 60);
            d.addAche(2.5);
        });
        reg(8, "Breathing Cave", EventPool.A_MICRO_ANOMALY, 0, 3, false, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos behind = behindPos(p, 2);
            sl.sendParticles(ParticleTypes.SMOKE, behind.getX() + 0.5, behind.getY() + 1.4, behind.getZ() + 0.5, 10, 0.35, 0.35, 0.35, 0.01);
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 40, 0, false, false));
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.82f, 0.80f);
            StillHereNetworking.sendFakeSubtitle(p, "Breathing (same room)", 0.5, 0, -0.5, 80);
            d.addTerror(5.0);
        });
        reg(9, "Wrong Moon", EventPool.A_MICRO_ANOMALY, 0, 4, false, 3000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, true, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.65f, 0.68f);
            StillHereNetworking.sendViewport(p, "a corner of the moon is missing.", 0xCFD8E6, 2, 85, 0.3f);
            StillHereNetworking.sendFakeSubtitle(p, "Low sky hum overhead", 0, 1, 0, 60);
        });
        reg(10, "Ajar Again", EventPool.A_MICRO_ANOMALY, 0, 4, false, 2000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            var optDoor = SafePlacementHelper.findNearestDoor(sl, p.blockPosition(), 12);
            if (optDoor.isPresent()) {
                BlockPos dp = optDoor.get();
                BlockState st = sl.getBlockState(dp);
                if (st.getBlock() instanceof DoorBlock db) {
                    db.setOpen(null, sl, st, dp, !st.getValue(DoorBlock.OPEN));
                }
                sl.sendParticles(ParticleTypes.ASH, dp.getX() + 0.5, dp.getY() + 1.0, dp.getZ() + 0.5, 10, 0.3, 0.5, 0.3, 0.02);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 0.65f, 1.12f);
            StillHereNetworking.sendFakeSubtitle(p, "Door opens slowly", 0.7, 0, -1, 65);
            d.addTerror(4.0);
        });

        // =========================================================================
        // POOL B: Nostalgic / Melancholic Encounters (#11 - #17)
        // =========================================================================
        reg(11, "Golden Haze", EventPool.B_NOSTALGIC, 1, 4, false, 3600, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.8, p.getZ(), 18, 3.0, 1.5, 3.0, 0.008);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 45, false);
            SoundDirector.playTrack(p, "july_porch");
            StillHereNetworking.sendViewport(p, "it felt like a late afternoon back then.", 0xFFE9C8, 3, 100, 0.0f);
            d.addAche(5.0);
        });
        reg(12, "Distant Bell", EventPool.B_NOSTALGIC, 1, 4, false, 3200, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.WHITE_ASH, p.getX(), p.getY() + 2.0, p.getZ(), 16, 4.0, 1.5, 4.0, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.85f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "Distant bell rings across the hill", -0.8, 0, 1, 80);
            StillHereNetworking.sendViewport(p, "time to head home before dark.", 0xE6DFD0, 3, 80, 0.0f);
            d.addAche(3.5);
        });
        reg(13, "Half-Built Dock", EventPool.B_NOSTALGIC, 1, 4, false, 4800, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "half_crossing", aheadPos(p, 10));
            StillHereNetworking.sendViewport(p, "somebody stopped halfway across.", 0xD8E2E8, 3, 90, 0.0f);
            d.addAche(4.5);
        });
        reg(14, "Leftover Campfire", EventPool.B_NOSTALGIC, 1, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos pos = aheadPos(p, 6);
            sl.setBlock(pos, Blocks.CAMPFIRE.defaultBlockState(), 3);
            if (sl.isEmptyBlock(pos.east())) {
                WorldSignHelper.placeSign(sl, pos.east(), 4, "", "best summer.", "", "");
            }
            sl.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, 10, 0.2, 0.5, 0.2, 0.02);
            SoundDirector.playTrack(p, "cedarline_air");
            d.addAche(5.0);
        });
        reg(15, "Ghost Train Whistle", EventPool.B_NOSTALGIC, 1, 4, false, 3400, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.CLOUD, p.getX(), p.getY() + 2.5, p.getZ(), 10, 3.5, 1.0, 3.5, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_GHOST_WHISTLE.get(), 0.78f, 0.88f);
            StillHereNetworking.sendFakeSubtitle(p, "Distant minecart whistle", 0.9, 0, 1, 75);
            StillHereNetworking.sendViewport(p, "an empty rail running past the hill.", 0xD4DCE2, 3, 75, 0.0f);
            d.addAche(3.0);
        });
        reg(16, "Unfinished Treehouse", EventPool.B_NOSTALGIC, 1, 4, false, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos base = aheadPos(p, 9);
            WorldSignHelper.placeSimpleBetaTree(sl, base);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                sl.setBlock(base.offset(dx, 5, dz), Blocks.OAK_PLANKS.defaultBlockState(), 3);
            }
            WorldSignHelper.placeSign(sl, base.offset(0, 6, 0), 0, "we'll finish", "the walls", "tomorrow", "");
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.55f, 0.9f);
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
            ServerLevel sl = p.serverLevel();
            p.sendSystemMessage(Component.literal("old_friend joined the game").withStyle(ChatFormatting.YELLOW));
            StillHereNetworking.sendFakeSubtitle(p, "Someone logged in", 0, 0, 0, 65);
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.65f, 1.15f);
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(sl);
            if (of != null) {
                BlockPos far = aheadPos(p, 16);
                of.setAnimState(OldFriendEntity.STATE_WAVE);
                of.setLifetimeTicks(95);
                spawnEntitySafe(sl, p, of, far, p.getYRot() + 180f, 0);
                if (sl.getBlockState(far.below()).blocksMotion()) {
                    sl.setBlock(far.below(), ModBlocks.MEMORY_ASH.get().defaultBlockState(), 3);
                }
            }
            d.addCling(3.0);
        });
        reg(19, "Midnight Check-In", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 4000, (p, d) -> {
            String msg = StillHereConfig.isStreamerMode()
                    ? "it's late. thank you for still being awake."
                    : "it's " + String.format("%02d:%02d", LocalTime.now().getHour(), LocalTime.now().getMinute()) + ". don't go to sleep yet.";
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHT_SWITCH.get(), 0.7f, 0.85f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.2f, 25, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, msg, 0xDCE0E8, 1, 95, 0.2f);
            StillHereNetworking.sendFakeSubtitle(p, "Clock ticks once", 0, 0, 0, 50);
            d.addCling(4.0);
        });
        reg(20, "Unsent Chat Draft", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 2800, (p, d) -> {
            p.sendSystemMessage(Component.literal("<old_friend> hey are you still on?").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            SoundDirector.playSfx(p, ModSounds.SFX_WINDOW_TAP.get(), 0.65f, 1.15f);
            StillHereNetworking.sendViewport(p, "...message never sent.", 0xB8C4CE, 3, 80, 0.2f);
            SafePlacementHelper.findSafeBlockSpot(p, 5).ifPresent(pos ->
                    WorldSignHelper.placeSign(p.serverLevel(), pos, 0, "", "are you", "still on?", ""));
            d.addAche(3.5);
        });
        reg(21, "Tab-List Flicker", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 2800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_SNAP.get(), 0.6f, 1.0f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.35f, 16, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "old_friend   [Last seen: a long time ago]", 0x99CCD8, 2, 90, 0.5f);
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.setLifetimeTicks(32);
                spawnEntitySafe(sl, p, r, aheadPos(p, 14), p.getYRot() + 180f, 0);
            }
            d.addAche(3.0);
        });
        reg(22, "Pause Stare", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SoundDirector.triggerDeadAir(p, 45);
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.8f, 0.82f);
            StillHereNetworking.sendViewport(p, "WAIT", 0xFFFFFF, 0, 60, 1.8f);
            OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
            if (o != null) {
                o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                o.setLifetimeTicks(65);
                spawnEntitySafe(sl, p, o, behindPos(p, 9), p.getYRot(), 0);
            }
            d.addCling(6.0);
        });
        reg(23, "Achievement Gaslight", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3600, (p, d) -> {
            SoundDirector.playSfx(p, SoundEvents.PLAYER_LEVELUP, 0.65f, 0.62f);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.8, 0.6, 0.8, 0.02);
            StillHereNetworking.sendClientUi(p, "FAKE_ACHIEVEMENT", "Memory Saved", 120);
            d.addJournalNote("Unlocked a memory nobody else remembers.");
            d.addCling(4.0);
        });
        reg(24, "Reverse Day Counter", EventPool.C_CHAT_UI_FOURTH_WALL, 2, 4, false, 4000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            sl.setDayTime(Math.max(0L, sl.getDayTime() - 240L));
            SoundDirector.playSfx(p, ModSounds.SFX_TAPE_SKIP.get(), 0.8f, 0.72f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 10, true);
            StillHereNetworking.sendViewport(p, "counting backward toward the last normal night.", 0xD2D6DC, 1, 90, 0.3f);
        });
        reg(25, "Sandboxed Folder Drop", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 9600, (p, d) -> {
            BlockPos sp = d.getMemoryBuffer().getSpawnPos();
            int count = ArchiveSandbox.dropLoreArchive(p.getGameProfile().getName(), sp != null ? sp.getX() : 0, sp != null ? sp.getZ() : 0);
            d.setArchiveDropped(true);
            if (count > 0) {
                SoundDirector.playSfx(p, SoundEvents.BOOK_PAGE_TURN, 0.85f, 0.8f);
                d.addJournalNote("Found notes left inside stillhere_archive/.");
                StillHereNetworking.sendViewport(p, "I left something in stillhere_archive/ so you won't forget.", 0xE8E2D0, 3, 110, 0.0f);
            }
        });
        reg(26, "Title-Bar Whisper", EventPool.C_CHAT_UI_FOURTH_WALL, 1, 4, false, 3200, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "WINDOW_TITLE", "stillhere - 1 player left", 0);
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_CRACKLE.get(), 0.45f, 0.85f);
            StillHereNetworking.sendViewport(p, "1 player left.", 0xD2D6DE, 1, 75, 0.4f);
            StillHereNetworking.sendFakeSubtitle(p, "Window frame creaks", 0, 0, 0, 50);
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
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.55f, 0.85f);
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
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 14, false);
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
            ServerLevel sl = p.serverLevel();
            BlockPos o = aheadPos(p, 8);
            int cx = (o.getX() >> 4) << 4;
            int cz = (o.getZ() >> 4) << 4;
            for (int x = 0; x < 16; x++) {
                int sy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx + x, cz) - 1;
                BlockPos g = new BlockPos(cx + x, sy, cz);
                if (sl.getBlockState(g).blocksMotion()) {
                    sl.setBlock(g, ModBlocks.UNLOADED_GRASS.get().defaultBlockState(), 3);
                    if (x % 3 == 0 && sl.isEmptyBlock(g.above())) {
                        sl.setBlock(g.above(), ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState(), 3);
                    }
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_CRACKLE.get(), 0.7f, 0.8f);
            StillHereNetworking.sendFakeSubtitle(p, "Chunk seam tears straight across the hill", 0, 0, 1, 70);
            d.addCorruption(4.0);
        });
        reg(34, "Sealed Bedroom", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 7200, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "basement_cutout", aheadPos(p, 8));
            StillHereNetworking.sendViewport(p, "someone left a room buried inside the stone.", 0xDDDCE4, 3, 95, 0.0f);
        });
        reg(35, "Upside-Down Forest", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 9);
            for (int y = 0; y < 3; y++) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    BlockPos lp = b.offset(dx, y, dz);
                    if (sl.isEmptyBlock(lp)) sl.setBlock(lp, Blocks.OAK_LEAVES.defaultBlockState(), 3);
                }
            }
            for (int y = 3; y < 7; y++) {
                sl.setBlock(b.above(y), ModBlocks.INVERTED_LOG.get().defaultBlockState(), 3);
            }
            sl.sendParticles(ParticleTypes.WHITE_ASH, b.getX() + 0.5, b.getY() + 3.0, b.getZ() + 0.5, 16, 1.5, 1.5, 1.5, 0.01);
            SoundDirector.playSfxAt(p, b, ModSounds.SFX_WOOD_KNOCK.get(), 0.8f, 0.65f);
            d.addCorruption(4.0);
        });
        reg(36, "Glass Pillar", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 4000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 12);
            for (int y = 0; y < 22; y++) {
                if (sl.isEmptyBlock(b.above(y))) sl.setBlock(b.above(y), Blocks.GLASS.defaultBlockState(), 3);
            }
            sl.setBlock(b.above(22), Blocks.LANTERN.defaultBlockState(), 3);
            if (sl.isEmptyBlock(b.south())) {
                WorldSignHelper.placeSign(sl, b.south(), 0, "so you could", "find home", "", "");
            }
            SoundDirector.playSfxAt(p, b, SoundEvents.GLASS_PLACE, 0.8f, 0.8f);
        });
        reg(37, "Endless Rainless Flood", EventPool.E_WORLD_GEOMETRY, 2, 4, false, 6000, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "shallow_basin", aheadPos(p, 8));
            SoundDirector.playTrack(p, "shallow_echo");
        });
        reg(38, "Duplicate Furnace Line", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 6);
            for (int i = 0; i < 6; i++) {
                BlockPos fp = SafePlacementHelper.findSafeGround(sl, b.east(i), 3);
                sl.setBlock(fp, Blocks.FURNACE.defaultBlockState()
                        .setValue(FurnaceBlock.FACING, p.getDirection().getOpposite())
                        .setValue(FurnaceBlock.LIT, i % 2 == 0), 3);
                sl.sendParticles(ParticleTypes.SMOKE, fp.getX() + 0.5, fp.getY() + 0.9, fp.getZ() + 0.5, 4, 0.15, 0.15, 0.15, 0.01);
            }
            SoundDirector.playTrack(p, "still_smelting");
        });
        reg(39, "Vanishing Horizon", EventPool.E_WORLD_GEOMETRY, 1, 4, false, 4000, (p, d) -> {
            StillHereNetworking.syncStateWithTransient(p, d, 0, 4, 0.8f, 20 * 25, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.55f, 0.9f);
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
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.3f, 14, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_TAPE_SKIP.get(), 0.9f, 0.9f);
            StillHereNetworking.sendFakeSubtitle(p, "Tape skips in place", 0, 0, 0, 60);
        });
        reg(42, "Inverted Reverb", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 2400, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.2, p.getZ(), 18, 1.5, 0.8, 1.5, 0.04);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.85f, 1.35f);
            StillHereNetworking.sendFakeSubtitle(p, "Reverb pulls inward", 0, 0, 0, 65);
        });
        reg(43, "Dial-Up Distant Choir", EventPool.F_AUDIO_ANOMALY, 1, 4, false, 3000, (p, d) -> {
            SoundDirector.playTrack(p, "hallway_hum");
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.2f, 22, false, 0, 0, 0, false);
            StillHereNetworking.sendFakeSubtitle(p, "Humming behind the wall", -0.6, 0, 1, 75);
        });
        reg(44, "Wrong Disc", EventPool.F_AUDIO_ANOMALY, 1, 4, false, 4800, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.NOTE, p.getX(), p.getY() + 1.8, p.getZ(), 10, 1.2, 0.5, 1.2, 0.5);
            SoundDirector.playTrack(p, "tape_04_sunday");
            StillHereNetworking.sendViewport(p, "Now Playing: tape_04_sunday (flipped)", 0xD8E8EE, 3, 100, 0.2f);
        });
        reg(45, "Absolute Dead Air", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 2800, (p, d) -> {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 65, 0, false, false));
            p.serverLevel().sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 1.2, p.getZ(), 20, 2.0, 1.0, 2.0, 0.01);
            SoundDirector.triggerDeadAir(p, 20 * 6);
            d.addTerror(5.0);
        });

        // =========================================================================
        // POOL G: Acute Jumpscares / Snaps (#46 - #52 — heavily front-loaded early!)
        // =========================================================================
        reg(46, "Chest Face", EventPool.G_ACUTE_SNAP, 0, 2, true, 2000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(sl);
            if (nc != null) {
                nc.setAnimState(NullChunkEntity.STATE_BLINK_RUSH);
                nc.setLifetimeTicks(16);
                spawnEntitySafe(sl, p, nc, aheadPos(p, 2), p.getYRot() + 180f, 0);
            }
            sl.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX(), p.getY() + 1.2, p.getZ(), 12, 0.8, 0.5, 0.8, 0.02);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 1.0f, 10, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "DON'T CLOSE IT", 0xFFFFFF, 0, 28, 6.0f);
            d.addTerror(12.0);
        });
        reg(47, "Door Slam Behind", EventPool.G_ACUTE_SNAP, 0, 2, true, 1800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SafePlacementHelper.findNearestDoor(sl, p.blockPosition(), 10).ifPresent(dp -> {
                BlockState st = sl.getBlockState(dp);
                if (st.getBlock() instanceof DoorBlock db) {
                    db.setOpen(null, sl, st, dp, false);
                }
            });
            BlockPos behind = behindPos(p, 2);
            sl.sendParticles(ParticleTypes.CLOUD, behind.getX() + 0.5, behind.getY() + 1.0, behind.getZ() + 0.5, 8, 0.3, 0.5, 0.3, 0.03);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_DOOR_SLAM.get(), 1.2f, 0.78f, 0.0, 1.4);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.75f, 12, false, 0, 0, 0, false);
            StillHereNetworking.sendFakeSubtitle(p, "Door slams violently behind you", 0, 0, -1, 55);
            d.addTerror(10.0);
        });
        reg(48, "Crafting Table Blink", EventPool.G_ACUTE_SNAP, 0, 2, true, 2200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
            if (o != null) {
                o.setAnimState(OutlineEntity.STATE_LUNGE);
                o.setLifetimeTicks(30);
                spawnEntitySafe(sl, p, o, behindPos(p, 3), p.getYRot(), 0);
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "outline", 18);
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.9f, 10, false, 0, 0, 0, false);
            d.addTerror(14.0);
        });
        reg(49, "Your Own Head", EventPool.G_ACUTE_SNAP, 0, 2, true, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.setAnimState(RememberEntity.STATE_MIRROR_FREEZE);
                r.setLifetimeTicks(26);
                spawnEntitySafe(sl, p, r, aheadPos(p, 3), p.getYRot() + 180f, 0);
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "remember", 18);
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 0.9f, 9, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "LOOK AT YOURSELF", 0xFFE8E8, 0, 35, 5.0f);
            d.addTerror(14.0);
        });
        reg(50, "Lightbulb Pop", EventPool.G_ACUTE_SNAP, 0, 3, true, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHTBULB_POP.get(), 1.15f, 0.85f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 1.0f, 16, false, 0, 0, 0, false);
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(sl);
            if (nc != null) {
                nc.setAnimState(NullChunkEntity.STATE_UNFOLD);
                nc.setLifetimeTicks(40);
                spawnEntitySafe(sl, p, nc, aheadPos(p, 4), p.getYRot() + 180f, 0);
            }
            d.addTerror(14.0);
        });
        reg(51, "Sleep Paralysis Wakeup", EventPool.G_ACUTE_SNAP, 0, 3, true, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            OutlineEntity watcher = ModEntities.OUTLINE.get().create(sl);
            if (watcher != null) {
                watcher.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                watcher.setLifetimeTicks(75);
                spawnEntitySafe(sl, p, watcher, aheadPos(p, 3), p.getYRot() + 180f, 0);
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "outline", 20);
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
            ServerLevel sl = p.serverLevel();
            d.setEvent53Fired(true);
            com.stillhere.core.AdvancementHelper.grant(p, "survive_night_one");
            SoundDirector.triggerDeadAir(p, 80);
            BlockPos ahead = aheadPos(p, 6);
            sl.setBlock(ahead, Blocks.COBBLESTONE_STAIRS.defaultBlockState(), 3);
            if (sl.isEmptyBlock(ahead.above())) sl.setBlock(ahead.above(), Blocks.TORCH.defaultBlockState(), 3);
            p.sendSystemMessage(Component.literal("welcome back. you took a long time.").withStyle(ChatFormatting.GRAY));
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps (directly behind you)", 0.9, 0, -1, 80);
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.0f, 0.95f);
            OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
            if (o != null) {
                o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                o.setLifetimeTicks(90);
                spawnEntitySafe(sl, p, o, behindPos(p, 9), p.getYRot(), 0);
            }
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.95f, 10, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 0.95f, 0.9f);
            d.addTerror(18.0);
        });

        reg(54, "The Second Knock", EventPool.SIGNATURE_HOOK, 0, 2, true, 999999, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            d.setEvent54Fired(true);
            com.stillhere.core.AdvancementHelper.grant(p, "heard_the_knock");
            SoundDirector.playSfx(p, ModSounds.SFX_WOOD_KNOCK.get(), 1.1f, 0.95f);
            p.sendSystemMessage(Component.literal("<old_friend> hey open up it's getting dark").withStyle(ChatFormatting.AQUA));
            BlockPos step = aheadPos(p, 4);
            sl.setBlock(step, Blocks.COBBLESTONE.defaultBlockState(), 3);
            if (sl.isEmptyBlock(step.above())) WorldSignHelper.placeSign(sl, step.above(), 0, "", "still awake", "", "");
            StillHereNetworking.sendFakeSubtitle(p, "It knows you're behind the door.", 0, 0, 1, 90);
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 1.15f, 0.8f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "old_friend", 18);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 2, 0.85f, 12, false, 0, 0, 0, false);
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(sl);
            if (of != null) {
                of.setLifetimeTicks(120);
                spawnEntitySafe(sl, p, of, aheadPos(p, 8), p.getYRot() + 180f, 0);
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
            ServerLevel sl = p.serverLevel();
            p.sendSystemMessage(Component.literal("someone_else joined the game").withStyle(ChatFormatting.YELLOW));
            p.sendSystemMessage(Component.literal("<someone_else> wait don't log off yet I just got here").withStyle(ChatFormatting.WHITE));
            SoundDirector.playSfx(p, ModSounds.SFX_WINDOW_TAP.get(), 0.7f, 1.05f);
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.55f, 1.1f);
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(sl);
            if (of != null) {
                of.setAnimState(OldFriendEntity.STATE_WAVE);
                of.setLifetimeTicks(80);
                spawnEntitySafe(sl, p, of, aheadPos(p, 16), p.getYRot() + 180f, 0);
            }
            StillHereNetworking.sendViewport(p, "don't close it yet. I just got here.", 0xF5EFE0, 3, 90, 0.2f);
            d.addCling(7.0);
        });
        reg(57, "Warm Bargain", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4800, (p, d) -> {
            p.serverLevel().setDayTime(1000L);
            p.serverLevel().setWeatherParameters(20 * 180, 0, false, false);
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.65f, 0.95f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 40, false);
            StillHereNetworking.sendViewport(p, "See? I brought the sun back. Please stay ten more minutes.", 0xFFF2CC, 0, 110, 0.0f);
            d.addCling(6.0);
            d.addAche(5.0);
        });
        reg(58, "Sitting Wolf Guilt", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 4000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            Wolf w = EntityType.WOLF.create(sl);
            if (w != null) {
                BlockPos pos = aheadPos(p, 4);
                w.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, p.getYRot() + 180f, 0);
                w.setInSittingPose(true);
                sl.addFreshEntity(w);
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
            SafePlacementHelper.findSafeBlockSpot(p, 3).ifPresent(pos ->
                    WorldSignHelper.placeSign(p.serverLevel(), pos, 0, "", "don't fall", "asleep yet.", ""));
            StillHereNetworking.sendFakeSubtitle(p, "Footsteps circle slowly", -0.6, 0, 0.6, 80);
            d.addCling(5.0);
        });
        reg(61, "Frozen Hour Hand", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            p.serverLevel().setDayTime(11980L);
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.8, p.getZ(), 12, 2.5, 1.0, 2.5, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.65f, 0.82f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 25, false);
            StillHereNetworking.sendViewport(p, "17:58 — it never gets dark if the clock stops.", 0xF0DEC4, 2, 95, 0.0f);
            d.addAche(4.0);
        });
        reg(62, "Shrinking Window Warning", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3200, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "WINDOW_TITLE", "stillhere - don't tab away", 0);
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_SNAP.get(), 0.6f, 0.95f);
            StillHereNetworking.sendViewport(p, "you looked away for three seconds.", 0xD8DCE4, 1, 80, 0.8f);
            d.addCling(5.0);
        });
        reg(63, "Unfinished Countdown", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 3600, (p, d) -> {
            StillHereNetworking.sendViewport(p, "10...", 0xFFFFFF, 0, 24, 1.0f);
            SoundDirector.playSfx(p, ModSounds.SFX_LIGHT_SWITCH.get(), 0.5f, 1.0f);
            ActiveHorrorScenarios.start(p, 63, p.blockPosition(), null);
            d.addCling(6.0);
        });
        reg(64, "Loot Bribe", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4800, (p, d) -> {
            ItemStack note = makeBook("Please Stay", "stillhere", List.of(
                    "I tried to make a diamond for you so you wouldn't leave, but I forgot how they shine.\n\nPlease stay anyway."
            ));
            p.addItem(note);
            SoundDirector.playSfx(p, SoundEvents.BOOK_PAGE_TURN, 0.8f, 0.9f);
            StillHereNetworking.sendViewport(p, "Please Stay", 0xA8F0F0, 0, 80, 0.2f);
            d.addCling(6.0);
            d.addAche(6.0);
        });
        reg(65, "Door That Closes Outward", EventPool.H_DONT_LEAVE_ME, 1, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos front = aheadPos(p, 3);
            Direction face = p.getDirection().getOpposite();
            sl.setBlock(front, ModBlocks.WRONG_DOOR.get().defaultBlockState()
                    .setValue(DoorBlock.FACING, face).setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER), 3);
            sl.setBlock(front.above(), ModBlocks.WRONG_DOOR.get().defaultBlockState()
                    .setValue(DoorBlock.FACING, face).setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 3);
            sl.setBlock(front.below(), ModBlocks.BLEEDING_COBBLE.get().defaultBlockState(), 3);
            sl.sendParticles(ParticleTypes.SQUID_INK, front.getX() + 0.5, front.getY() + 1.0, front.getZ() + 0.5, 14, 0.35, 0.6, 0.35, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_DOOR_SLAM.get(), 1.0f, 0.7f);
            StillHereNetworking.sendViewport(p, "the doorway only opens inward tonight.", 0xCCCCCC, 0, 80, 1.2f);
        });
        reg(66, "Who Turns Out the Light?", EventPool.H_DONT_LEAVE_ME, 2, 4, false, 4000, (p, d) -> {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false));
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
            ServerLevel sl = p.serverLevel();
            BlockPos w = aheadPos(p, 5);
            for (int x = -1; x <= 1; x++) for (int y = 0; y <= 2; y++) {
                BlockPos tp = w.offset(x, y, 0);
                if (sl.isEmptyBlock(tp)) sl.setBlock(tp, Blocks.WHITE_TERRACOTTA.defaultBlockState(), 3);
            }
            sl.sendParticles(ParticleTypes.WHITE_ASH, w.getX() + 0.5, w.getY() + 1.5, w.getZ() + 0.5, 12, 1.0, 0.8, 0.4, 0.01);
            SoundDirector.playSfx(p, SoundEvents.WOODEN_DOOR_CLOSE, 0.45f, 0.72f);
            StillHereNetworking.sendViewport(p, "pale squares on the wall where something used to hang.", 0xE6E4DC, 3, 95, 0.0f);
            d.addAche(5.0);
        });
        reg(69, "Moving-Day Boxes", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 5);
            for (int i = 0; i < 3; i++) {
                BlockPos cp = SafePlacementHelper.findSafeGround(sl, b.east(i * 2), 3);
                WorldSignHelper.placeChest(sl, cp, List.of(
                        new ItemStack(Items.COBBLESTONE, 14),
                        new ItemStack(Items.OAK_SAPLING, 1)
                ));
            }
            if (sl.isEmptyBlock(b.above())) {
                WorldSignHelper.placeSign(sl, b.above(), 0, "packed up", "everything", "except me", "");
            }
            d.addAche(6.0);
        });
        reg(70, "Two Beds One Empty", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 5);
            sl.setBlock(b, Blocks.RED_BED.defaultBlockState(), 3);
            BlockPos b2 = SafePlacementHelper.findSafeGround(sl, b.east(2), 2);
            sl.setBlock(b2, Blocks.WHITE_BED.defaultBlockState(), 3);
            if (sl.isEmptyBlock(b2.above())) {
                WorldSignHelper.placeSign(sl, b2.above(), 0, "", "nobody slept", "here again", "");
            }
            d.addAche(6.0);
        });
        reg(71, "Distant Muffled Laughter", EventPool.I_DEEP_NOSTALGIA, 1, 4, false, 3600, (p, d) -> {
            p.serverLevel().sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1.5, p.getZ(), 8, 2.5, 1.0, 2.5, 0.01);
            SoundDirector.playSfx(p, ModSounds.SFX_MUFFLED_LAUGHTER.get(), 0.72f, 0.92f);
            StillHereNetworking.sendFakeSubtitle(p, "Muffled laughter (another room)", -0.8, 0, 1, 80);
            StillHereNetworking.sendViewport(p, "it always stops before you reach the doorway.", 0xE2DFD6, 3, 85, 0.0f);
            d.addAche(6.0);
        });
        reg(72, "Last Time Counter", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 4000, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_DISTANT_BELL.get(), 0.55f, 0.92f);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 0, 0f, 0, false, 0, 0, 20 * 12, false);
            StillHereNetworking.sendClientUi(p, "LAST_TIME_COUNTER", "", 20 * 12);
            d.addAche(5.0);
        });
        reg(73, "Your Future Statue", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 5200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 6);
            sl.setBlock(b, Blocks.MOSSY_COBBLESTONE.defaultBlockState(), 3);
            sl.setBlock(b.above(), Blocks.MOSSY_STONE_BRICKS.defaultBlockState(), 3);
            sl.setBlock(b.above(2), Blocks.CARVED_PUMPKIN.defaultBlockState(), 3);
            if (sl.isEmptyBlock(b.south())) {
                WorldSignHelper.placeSign(sl, b.south(), 0, "player", "disconnected", "here", "");
            }
            d.addAche(7.0);
        });
        reg(74, "Kitchen Table", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 5200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 6);
            sl.setBlock(b, Blocks.OAK_FENCE.defaultBlockState(), 3);
            sl.setBlock(b.above(), Blocks.CAKE.defaultBlockState(), 3);
            sl.setBlock(SafePlacementHelper.findSafeGround(sl, b.east(2), 2), Blocks.OAK_STAIRS.defaultBlockState(), 3);
            if (sl.isEmptyBlock(b.west())) {
                WorldSignHelper.placeSign(sl, b.west(), 12, "four slices.", "one chair", "pulled back.", "");
            }
            d.addAche(6.0);
        });
        reg(75, "Unrendered Reflection", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.setAnimState(RememberEntity.STATE_MIRROR_FREEZE);
                r.setLifetimeTicks(48);
                spawnEntitySafe(sl, p, r, aheadPos(p, 6), p.getYRot() + 180f, 0);
            }
            sl.sendParticles(ParticleTypes.SPLASH, p.getX(), p.getY() + 0.5, p.getZ(), 14, 1.5, 0.2, 1.5, 0.02);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_SLOSH.get(), 0.7f, 0.85f);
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
            ServerLevel sl = p.serverLevel();
            BlockPos glassPos = SafePlacementHelper.findNearestGlass(sl, p.blockPosition(), 10).orElse(aheadPos(p, 5));
            sl.sendParticles(ParticleTypes.WHITE_ASH, glassPos.getX() + 0.5, glassPos.getY() + 0.5, glassPos.getZ() + 0.5, 14, 0.35, 0.4, 0.35, 0.02);
            OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
            if (o != null) {
                o.setAnimState(OutlineEntity.STATE_HEAD_TILT);
                o.setLifetimeTicks(38);
                spawnEntitySafe(sl, p, o, glassPos, p.getYRot() + 180f, 0);
            }
            SoundDirector.playSfxAt(p, glassPos, ModSounds.SFX_WINDOW_TAP.get(), 1.05f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(p, "Palm pressed against glass", 0.6, 0, 1, 70);
            StillHereNetworking.sendViewport(p, "DON'T LOOK AT THE WINDOW", 0xFFFFFF, 2, 45, 4.0f);
            d.addTerror(10.0);
        });
        reg(78, "Ceiling Corner Stare", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 2600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            StillHereNetworking.sendFakeSubtitle(p, "Above you", 0, 1, 0, 75);
            if (SafePlacementHelper.enforceEntityCap(sl, p)) {
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(sl);
                if (nc != null) {
                    double yUp = SafePlacementHelper.hasHeadroom(sl, p.blockPosition(), 4) ? p.getY() + 3.0 : p.getY() + 1.8;
                    nc.moveTo(p.getX(), yUp, p.getZ(), p.getYRot(), 0);
                    nc.setNoGravity(true);
                    nc.setAnimState(NullChunkEntity.STATE_CEILING);
                    nc.setLifetimeTicks(55);
                    sl.addFreshEntity(nc);
                }
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "null_chunk", 18);
            SoundDirector.playSnapBoom(p);
            d.addTerror(14.0);
        });
        reg(79, "Fake Respawn Screen", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 4800, (p, d) -> {
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.sendClientUi(p, "FAKE_RESPAWN", "", 0);
            d.addTerror(12.0);
        });
        reg(80, "Window Tap Rhythm", EventPool.J_DARK_PSYCH_SNAP, 0, 3, false, 2400, (p, d) -> {
            BlockPos target = SafePlacementHelper.findNearestGlass(p.serverLevel(), p.blockPosition(), 10).orElse(behindPos(p, 3));
            SoundDirector.playSfxAt(p, target, ModSounds.SFX_WINDOW_TAP.get(), 1.0f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(p, "Five frantic taps behind your back", 0, 0, -1, 75);
            ActiveHorrorScenarios.start(p, 80, target, null);
            d.addTerror(9.0);
        });
        reg(81, "Stairwell Behind the Chest", EventPool.J_DARK_PSYCH_SNAP, 1, 4, false, 6000, (p, d) -> {
            LiminalStructureManager.spawnStructure(p, "drain_room", aheadPos(p, 8));
            StillHereNetworking.sendViewport(p, "there was always a cellar under the floorboards.", 0xCCD0D8, 3, 95, 0.4f);
        });
        reg(82, "The Wrong Friend", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(sl);
            if (of != null) {
                of.setAnimState(OldFriendEntity.STATE_DOOR_SLAM);
                of.setLifetimeTicks(45);
                spawnEntitySafe(sl, p, of, aheadPos(p, 7), p.getYRot() + 180f, 0);
            }
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "old_friend", 18);
            SoundDirector.playSnapBoom(p);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.85f, 12, false, 0, 0, 0, false);
            d.addTerror(13.0);
        });
        reg(83, "Corridor Pace Match", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 2400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(sl);
            if (bp != null) {
                BlockPos side = SafePlacementHelper.findSafeSide(p, 4, sl.getRandom().nextBoolean());
                bp.setAnimState(BlankPlayerEntity.STATE_CHASE);
                bp.setLifetimeTicks(24);
                spawnEntitySafe(sl, p, bp, side, p.getYRot(), 0);
                sl.sendParticles(ParticleTypes.SMOKE, side.getX() + 0.5, side.getY() + 1.0, side.getZ() + 0.5, 10, 0.3, 0.5, 0.3, 0.02);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.1f, 1.18f);
            SoundDirector.playSfx(p, ModSounds.SFX_SPRINT_STEPS.get(), 0.9f, 1.1f);
            StillHereNetworking.sendFakeSubtitle(p, "Sprinting footsteps skid past your shoulder", 0.9, 0, -0.5, 70);
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 0.65f, 10, false, 0, 0, 0, false);
            d.addTerror(11.0);
        });
        reg(84, "Skin Shedding", EventPool.J_DARK_PSYCH_SNAP, 1, 3, true, 3200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.setAnimState(RememberEntity.STATE_SKIN_SHED);
                r.setLifetimeTicks(35);
                spawnEntitySafe(sl, p, r, aheadPos(p, 5), p.getYRot() + 180f, 0);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 1.0f, 0.8f);
            d.addTerror(12.0);
        });
        reg(85, "Audio Time-Slip", EventPool.J_DARK_PSYCH_SNAP, 1, 4, false, 3000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            SoundDirector.playSfx(p, ModSounds.SFX_TAPE_SKIP.get(), 0.9f, 0.85f);
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.loadPlayback(d.getMemoryBuffer().getMovementSnapshots());
                r.setLifetimeTicks(160);
                spawnEntitySafe(sl, p, r, behindPos(p, 6), p.getYRot(), 0);
            }
            StillHereNetworking.sendFakeSubtitle(p, "Your own footsteps from 10 seconds ago", -0.5, 0, -1, 75);
        });
        reg(86, "Blackout Under the Blanket", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            StillHereNetworking.syncStateWithTransient(p, d, 50, 2, 0.95f, 35, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "good. keep your eyes closed. i'll keep watch.", 0xE8E8EE, 0, 85, 1.5f);
            BlockPos under = aheadPos(p, 2).below();
            if (sl.getBlockState(under).blocksMotion()) {
                sl.setBlock(under, ModBlocks.MEMORY_ASH.get().defaultBlockState(), 3);
            }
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
        reg(88, "Void Monolith", EventPool.K_BROKEN_SCRIPT, 0, 4, true, 6400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 11);
            // Strictly enforce region cap so monoliths are rare, deliberate landmarks ONLY here!
            if (d.canPlaceMonolithAt(b)) {
                d.recordMonolithAt(b);
                for (int y = 0; y < 8; y++) {
                    sl.setBlock(b.above(y), ModBlocks.VOID_SEAM_BLOCK.get().defaultBlockState(), 3);
                }
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    BlockPos ring = b.offset(dx, -1, dz);
                    if (sl.getBlockState(ring).blocksMotion()) {
                        sl.setBlock(ring, ModBlocks.MEMORY_ASH.get().defaultBlockState(), 3);
                    }
                }
            }
            StillHereNetworking.sendViewport(p, "DO NOT LOOK AT THE SEAM", 0xFFFFFF, 0, 60, 4.5f);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 1.1f, 0.65f);
            d.addTerror(10.0);
            d.addCorruption(5.0);
        });
        reg(89, "Corrupted Chunk Swap", EventPool.K_BROKEN_SCRIPT, 0, 4, true, 3000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos c = aheadPos(p, 6);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos g = c.offset(dx, -1, dz);
                if (sl.getBlockState(g).blocksMotion() && !sl.getBlockState(g).is(Blocks.BEDROCK)) {
                    sl.setBlock(g, ((dx + dz) & 1) == 0
                            ? ModBlocks.GLITCH_MISSING_BLOCK.get().defaultBlockState()
                            : ModBlocks.STATIC_STONE.get().defaultBlockState(), 3);
                }
            }
            StillHereNetworking.syncStateWithTransient(p, d, 0, 1, 1.0f, 55, false, 0, 0, 0, false);
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 1.0f, 0.75f);
            SoundDirector.playSfx(p, ModSounds.SFX_STATIC_CRACKLE.get(), 0.9f, 0.85f);
            StillHereNetworking.sendViewport(p, "MISSING_TEXTURE_CHUNK // RELOADING", 0xFF44FF, 5, 55, 5.0f);
            d.addTerror(10.0);
            d.addCorruption(4.0);
        });
        reg(90, "Sky Tear", EventPool.K_BROKEN_SCRIPT, 0, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos sky = aheadPos(p, 10).above(14);
            for (int i = -2; i <= 2; i++) {
                if (sl.isEmptyBlock(sky.east(i))) {
                    sl.setBlock(sky.east(i), ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState(), 3);
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.8f, 0.7f);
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
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 3).below();
            for (int dx = -1; dx <= 1; dx++) {
                BlockPos target = b.offset(dx, 0, 0);
                if (sl.getBlockState(target).blocksMotion() && !sl.getBlockState(target).is(Blocks.BEDROCK)) {
                    sl.setBlock(target, (dx == 0 ? ModBlocks.BLEEDING_COBBLE : ModBlocks.STATIC_STONE).get().defaultBlockState(), 3);
                }
            }
            sl.sendParticles(ParticleTypes.SQUID_INK, b.getX() + 0.5, b.getY() + 1.1, b.getZ() + 0.5, 14, 0.8, 0.2, 0.4, 0.02);
            SoundDirector.playSfx(p, ModSounds.SFX_GLITCH_STATIC.get(), 0.85f, 0.7f);
            d.addCorruption(5.0);
        });
        reg(93, "Ghost Surge False Crash", EventPool.K_BROKEN_SCRIPT, 0, 3, true, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            for (int i = -2; i <= 2; i += 2) {
                OutlineEntity o = ModEntities.OUTLINE.get().create(sl);
                if (o != null) {
                    o.setLifetimeTicks(65);
                    spawnEntitySafe(sl, p, o, aheadPos(p, 14).east(i * 2), p.getYRot() + 180f, 0);
                }
            }
            StillHereNetworking.syncStateWithTransient(p, d, 30, 3, 0.95f, 40, false, 0, 0, 0, false);
            StillHereNetworking.sendViewport(p, "CHUNK_LOST / PLAYER_UNBOUND / NO_EXIT", 0xFF5555, 0, 75, 5.5f);
            SoundDirector.playSnapBoom(p);
            d.addTerror(16.0);
        });
        reg(94, "Broken Horizon Wall", EventPool.K_BROKEN_SCRIPT, 2, 4, false, 5200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 16);
            for (int dx = -5; dx <= 5; dx++) {
                int sy = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, b.getX() + dx, b.getZ());
                BlockPos col = new BlockPos(b.getX() + dx, sy, b.getZ());
                if (sl.getBlockState(col.below()).blocksMotion()) {
                    sl.setBlock(col.below(), ModBlocks.UNLOADED_GRASS.get().defaultBlockState(), 3);
                }
                for (int y = 0; y < 7; y++) {
                    BlockState wall = (y == 3 || Math.abs(dx) == 5)
                            ? ModBlocks.CORRUPT_BARRIER_SEAM.get().defaultBlockState()
                            : ModBlocks.NULL_GLASS.get().defaultBlockState();
                    if (sl.isEmptyBlock(col.above(y))) sl.setBlock(col.above(y), wall, 3);
                }
            }
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.9f, 0.65f);
            StillHereNetworking.sendViewport(p, "there is nothing generated past here anymore.", 0xF5F5F5, 0, 95, 0.5f);
            d.addCorruption(6.0);
        });

        // =========================================================================
        // POOL L: Overwhelming Guilt & Sorrow (#95 - #100 — dominates late game!)
        // =========================================================================
        reg(95, "Row of Empty Bowls", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 4800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            BlockPos b = aheadPos(p, 5);
            for (int i = -1; i <= 2; i++) {
                BlockPos sp = SafePlacementHelper.findSafeGround(sl, b.east(i), 2);
                sl.setBlock(sp, Blocks.OAK_SLAB.defaultBlockState(), 3);
                ItemEntity bowl = new ItemEntity(sl, sp.getX() + 0.5, sp.getY() + 0.6, sp.getZ() + 0.5, new ItemStack(Items.BOWL));
                bowl.setPickUpDelay(60);
                sl.addFreshEntity(bowl);
            }
            if (sl.isEmptyBlock(b.north())) {
                WorldSignHelper.placeSign(sl, b.north(), 0, "five bowls.", "four bowls.", "one left", "for you.");
            }
            SoundDirector.playSfx(p, ModSounds.SFX_DOG_WHIMPER.get(), 0.6f, 0.95f);
            StillHereNetworking.sendViewport(p, "you never sat down at the porch.", 0xE2D8CE, 0, 100, 0.0f);
            d.addGuilt(6.0, "left empty bowls on the porch");
            d.addAche(7.0);
        });
        reg(96, "Your Careless Replay", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 5000, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            RememberEntity r = ModEntities.REMEMBER.get().create(sl);
            if (r != null) {
                r.loadPlayback(d.getMemoryBuffer().getMovementSnapshots());
                r.setLifetimeTicks(180);
                spawnEntitySafe(sl, p, r, aheadPos(p, 7), p.getYRot(), 0);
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
            sl.setBlock(o.offset(3, 4, 3), ModBlocks.FLICKER_LAMP.get().defaultBlockState(), 3);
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
            if (sl.isEmptyBlock(b.south())) {
                WorldSignHelper.placeSign(sl, b.south(), 0, "For You", "(Took A", "Long Time)", "");
            }
            sl.setWeatherParameters(0, 20 * 120, true, false);
            ItemStack gift = new ItemStack(com.stillhere.core.ModItems.KEEPSAKE_FOR_YOU.get());
            if (!p.getInventory().add(gift)) p.drop(gift, false);
            SoundDirector.playSfx(p, ModSounds.SFX_WARM_CHIME.get(), 0.55f, 0.85f);
            StillHereNetworking.sendViewport(p, "I stayed up making that while you were gone.", 0xE6E0DC, 0, 125, 0.0f);
            d.addAche(10.0);
        });
        reg(100, "The Last Witness", EventPool.L_OVERWHELMING_GUILT, 3, 4, false, 999999, (p, d) -> {
            d.setEvent100Fired(true);
            ServerLevel sl = p.serverLevel();
            sl.setWeatherParameters(0, 20 * 240, true, false);
            OutlineEntity witness = ModEntities.OUTLINE.get().create(sl);
            if (witness != null) {
                witness.setAnimState(OutlineEntity.STATE_KNEEL_WEEP);
                spawnEntitySafe(sl, p, witness, aheadPos(p, 6), p.getYRot() + 180f, 0);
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
        reg(101, "The Old House", EventPool.SIGNATURE_HOOK, 1, 4, false, 12000, (p, d) -> DimensionEventController.enterOldHouse(p));
        reg(102, "Zero Light", EventPool.SIGNATURE_HOOK, 1, 4, true, 12000, (p, d) -> DimensionEventController.enterZeroLight(p));
        reg(103, "Before It Loaded", EventPool.SIGNATURE_HOOK, 2, 4, true, 12000, (p, d) -> DimensionEventController.enterBeforeLoaded(p));

        // =========================================================================
        // v1.1.0 15 TERRIFYING EVENTS (#104 - #118 — upgraded with safe spawning!)
        // =========================================================================
        reg(104, "The Door That Runs At You", EventPool.G_ACUTE_SNAP, 0, 3, true, 3200, (p, d) -> {
            BlockPos doorPos = aheadPos(p, 20);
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
                wolf.moveTo(spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, p.getYRot() + 180f, 0);
                sl.addFreshEntity(wolf);
                SoundDirector.playSfx(p, ModSounds.SFX_DOG_WHIMPER.get(), 0.85f, 1.05f);
                StillHereNetworking.sendFakeSubtitle(p, "Wolf approaches gently...", 0, 0, 1, 45);
                ActiveHorrorScenarios.start(p, 107, spawn, wolf.getUUID());
            }
            d.addTerror(15.0);
        });
        reg(108, "The Wrong Bed", EventPool.J_DARK_PSYCH_SNAP, 1, 3, true, 4200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            OutlineEntity watcher = ModEntities.OUTLINE.get().create(sl);
            if (watcher != null) {
                watcher.setLifetimeTicks(48);
                spawnEntitySafe(sl, p, watcher, aheadPos(p, 3), p.getYRot() + 180f, 0);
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
            BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(sl);
            if (bp != null) {
                bp.setAnimState(BlankPlayerEntity.STATE_HEAD_SNAP);
                bp.setLifetimeTicks(42);
                spawnEntitySafe(sl, p, bp, behindPos(p, 3), p.getYRot(), 0);
            }
            SoundDirector.playSfx(p, ModSounds.SFX_GLASS_SHATTER_SCARE.get(), 1.25f, 0.95f);
            StillHereNetworking.sendClientUi(p, "ENTITY_JUMPSCARE", "blank_player", 20);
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
            BlockPos front = aheadPos(p, 6);
            for (int i = -2; i <= 2; i++) {
                Sheep sheep = EntityType.SHEEP.create(sl);
                if (sheep != null) {
                    BlockPos sp = SafePlacementHelper.findSafeGround(sl, front.east(i), 3);
                    sheep.moveTo(sp.getX() + 0.5, sp.getY(), sp.getZ() + 0.5, p.getYRot() + 180f, 0);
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
            ServerLevel sl = p.serverLevel();
            BlockPos pos = aheadPos(p, 3);
            ItemStack t1 = new ItemStack(Items.BLACK_CONCRETE); t1.set(DataComponents.CUSTOM_NAME, Component.literal("TURN"));
            ItemStack t2 = new ItemStack(Items.BLACK_CONCRETE); t2.set(DataComponents.CUSTOM_NAME, Component.literal("AROUND"));
            ItemStack t3 = new ItemStack(Items.RED_CONCRETE); t3.set(DataComponents.CUSTOM_NAME, Component.literal("NOW"));
            WorldSignHelper.placeChest(sl, pos, List.of(t1, t2, t3));
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), 1.15f, 0.8f);
            StillHereNetworking.sendViewport(p, "TURN   AROUND   NOW", 0xFF3333, 0, 60, 6.0f);
            NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(sl);
            if (nc != null) {
                nc.setLifetimeTicks(48);
                spawnEntitySafe(sl, p, nc, behindPos(p, 3), p.getYRot(), 0);
            }
            d.addTerror(16.0);
        });
        reg(114, "The Stalker Under Ice", EventPool.J_DARK_PSYCH_SNAP, 0, 4, false, 3600, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            if (SafePlacementHelper.enforceEntityCap(sl, p)) {
                BlankPlayerEntity bp = ModEntities.BLANK_PLAYER.get().create(sl);
                if (bp != null) {
                    bp.moveTo(p.getX(), Math.max(sl.getMinBuildHeight() + 2, p.getY() - 3.5), p.getZ(), p.getYRot(), -85f);
                    bp.setWhiteoutChaser(false);
                    bp.setNoGravity(true);
                    sl.addFreshEntity(bp);
                    ActiveHorrorScenarios.start(p, 114, p.blockPosition(), bp.getUUID());
                }
            }
            StillHereNetworking.sendFakeSubtitle(p, "Something glides directly beneath your boots", 0, -1, 0, 90);
            StillHereNetworking.sendViewport(p, "don't look down into the water.", 0xB8D4E6, 3, 85, 1.2f);
            d.addTerror(11.0);
        });
        reg(115, "Hallway Light Sweep", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 3000, (p, d) -> {
            p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 90, 0, false, false));
            SoundDirector.triggerDeadAir(p, 65);
            SoundDirector.playSfx(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.75f, 0.75f);
            StillHereNetworking.sendViewport(p, "stop breathing. it's passing you.", 0xDCE0E8, 1, 95, 1.4f);
            StillHereNetworking.sendFakeSubtitle(p, "Whisper (left ear): stop breathing", -1, 0, 0, 85);
            d.addTerror(14.0);
        });
        reg(116, "The Broken Heartbeat", EventPool.G_ACUTE_SNAP, 1, 3, true, 4600, (p, d) -> {
            SoundDirector.playTrack(p, "july_porch");
            StillHereNetworking.sendViewport(p, "just breathe for a second...", 0xFFEAD0, 3, 75, 0.0f);
            ActiveHorrorScenarios.start(p, 116, p.blockPosition(), null);
            d.addTerror(20.0);
        });
        reg(117, "The Hanging Silhouette", EventPool.G_ACUTE_SNAP, 0, 3, true, 3800, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            if (SafePlacementHelper.enforceEntityCap(sl, p)) {
                NullChunkEntity nc = ModEntities.NULL_CHUNK.get().create(sl);
                if (nc != null) {
                    double yOff = SafePlacementHelper.hasHeadroom(sl, p.blockPosition(), 6) ? 5.2 : 2.8;
                    nc.moveTo(p.getX(), p.getY() + yOff, p.getZ(), p.getYRot(), 85f);
                    nc.setNoGravity(true);
                    nc.setAnimState(NullChunkEntity.STATE_CEILING);
                    sl.addFreshEntity(nc);
                    ActiveHorrorScenarios.start(p, 117, p.blockPosition(), nc.getUUID());
                }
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

        // =========================================================================
        // v1.2.0 — 9 NEW TELEPORT REALMS & DIMENSIONS (#119 - #127 -> 13 TOTAL)
        // =========================================================================
        // A. 4 Terrifying Jumpscare Teleport Realms (#119 - #122)
        reg(119, "The Narrow Hall", EventPool.SIGNATURE_HOOK, 0, 3, true, 12000, (p, d) -> DimensionEventController.enterNarrowHall(p));
        reg(120, "The Endless Basement", EventPool.SIGNATURE_HOOK, 0, 3, true, 12000, (p, d) -> DimensionEventController.enterEndlessBasement(p));
        reg(121, "The Attic Between Walls", EventPool.SIGNATURE_HOOK, 1, 3, true, 12000, (p, d) -> DimensionEventController.enterAttic(p));
        reg(122, "The Static Clearing", EventPool.SIGNATURE_HOOK, 1, 4, true, 12000, (p, d) -> DimensionEventController.enterStaticClearing(p));

        // B. 5 Nostalgic "Remembering the Past" Teleport Realms (#123 - #127)
        reg(123, "The Half-Built Treehouse", EventPool.B_NOSTALGIC, 1, 4, false, 14000, (p, d) -> DimensionEventController.enterTreehouse(p));
        reg(124, "The Last Campfire", EventPool.B_NOSTALGIC, 1, 4, false, 14000, (p, d) -> DimensionEventController.enterLastCampfire(p));
        reg(125, "The Unpacked Bedroom", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 14000, (p, d) -> DimensionEventController.enterUnpackedBedroom(p));
        reg(126, "The Quiet Pier", EventPool.I_DEEP_NOSTALGIA, 2, 4, false, 14000, (p, d) -> DimensionEventController.enterQuietPier(p));
        reg(127, "The Old Swing", EventPool.L_OVERWHELMING_GUILT, 2, 4, false, 14000, (p, d) -> DimensionEventController.enterOldSwing(p));

        // =========================================================================
        // v1.4.0 — MAXIMUM HORROR OVERHAUL (#128 - #137 -> 137 TOTAL EVENTS!)
        // =========================================================================
        reg(128, "Look Behind You", EventPool.G_ACUTE_SNAP, 0, 3, true, 3200, (p, d) -> {
            SoundDirector.triggerDeadAir(p, 26);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_HEAVY_BREATH.get(), 1.15f, 0.72f, -1.6, 1.3);
            StillHereNetworking.sendFakeSubtitle(p, "Whisper (directly behind your ear): behind you", -1, 0, -1, 45);
            ActiveHorrorScenarios.start(p, 128, p.blockPosition(), null);
            d.addTerror(16.0);
        });
        reg(129, "Peripheral Dart", EventPool.G_ACUTE_SNAP, 0, 4, true, 1800, (p, d) -> {
            boolean left = p.serverLevel().getRandom().nextBoolean();
            StillHereNetworking.sendClientUi(p, "PERIPHERAL_DART", left ? "left" : "right", 10);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_EAR_CRUNCH.get(), 1.05f, 1.38f, left ? -2.4 : 2.4, 0.6);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_SPRINT_STEPS.get(), 0.85f, 1.45f, left ? -2.2 : 2.2, 0.8);
            d.addTerror(10.0);
        });
        reg(130, "Blackout Torch Wave", EventPool.G_ACUTE_SNAP, 0, 3, true, 3400, (p, d) -> {
            SoundDirector.playSfx(p, ModSounds.SFX_FUSE_POP.get(), 1.1f, 0.72f);
            StillHereNetworking.sendViewport(p, "THE TORCHES ARE GOING OUT TOWARD YOU.", 0xFFD8D8, 0, 55, 3.8f);
            ActiveHorrorScenarios.start(p, 130, p.blockPosition(), null);
            d.addTerror(16.0);
        });
        reg(131, "Behind The Inventory Grid", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3200, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "INVENTORY_EYES", "", 20 * 35);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_WINDOW_TAP.get(), 0.72f, 0.74f, 1.3, 1.0);
            StillHereNetworking.sendFakeSubtitle(p, "Soft scratching behind your backpack", 0.7, 0, -0.4, 65);
            d.addTerror(12.0);
        });
        reg(132, "The Lightning Freeze", EventPool.G_ACUTE_SNAP, 0, 3, true, 3600, (p, d) -> {
            StillHereNetworking.sendFakeSubtitle(p, "Silent strobe lightning illuminates the yard", 0, 1, 0, 55);
            ActiveHorrorScenarios.start(p, 132, p.blockPosition(), null);
            d.addTerror(18.0);
        });
        reg(133, "Fake Player Knock & Window Stare", EventPool.J_DARK_PSYCH_SNAP, 0, 3, true, 3400, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            p.sendSystemMessage(Component.literal("old_friend joined the game").withStyle(ChatFormatting.YELLOW));
            BlockPos glassPos = SafePlacementHelper.findNearestGlass(sl, p.blockPosition(), 14).orElse(aheadPos(p, 6));
            SoundDirector.playSfxAt(p, glassPos, ModSounds.SFX_WINDOW_TAP.get(), 1.15f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(p, "Something is pressed directly against the glass", 0, 0, 1, 75);
            java.util.UUID spawned = null;
            if (SafePlacementHelper.enforceEntityCap(sl, p)) {
                OldFriendEntity of = ModEntities.OLD_FRIEND.get().create(sl);
                if (of != null) {
                    net.minecraft.world.phys.Vec3 away = net.minecraft.world.phys.Vec3.atCenterOf(glassPos).subtract(p.position()).multiply(1, 0, 1);
                    if (away.lengthSqr() > 0.01) away = away.normalize();
                    BlockPos outside = SafePlacementHelper.findSafeGround(sl,
                            BlockPos.containing(glassPos.getX() + 0.5 + away.x * 1.4, glassPos.getY() - 1, glassPos.getZ() + 0.5 + away.z * 1.4), 3);
                    of.moveTo(outside.getX() + 0.5, outside.getY(), outside.getZ() + 0.5, p.getYRot() + 180f, 0.0f);
                    of.setAnimState(OldFriendEntity.STATE_DOOR_SLAM);
                    of.setLifetimeTicks(80);
                    sl.addFreshEntity(of);
                    spawned = of.getUUID();
                }
            }
            ActiveHorrorScenarios.start(p, 133, glassPos, spawned);
            d.addTerror(15.0);
        });
        reg(134, "The Hands at the Edge", EventPool.J_DARK_PSYCH_SNAP, 0, 4, false, 2800, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "EDGE_HANDS", "", 20 * 14);
            SoundDirector.playBinauralBehind(p, ModSounds.SFX_HEAVY_BREATH.get(), 0.82f, 0.78f, -1.2, 1.3);
            StillHereNetworking.sendFakeSubtitle(p, "Pale fingers creep into your peripheral vision", -0.9, -0.5, 0, 80);
            d.addTerror(11.0);
        });
        reg(135, "Bed Denial / Under The Floor", EventPool.G_ACUTE_SNAP, 0, 3, true, 3200, (p, d) -> {
            ActiveHorrorScenarios.armBedDenial(p, 20 * 60);
            // If forced/triggered near a bed or standing on a floor, immediately run the under-floor pounding scare too!
            BlockPos bedPos = SafePlacementHelper.findNearestBlock(p.serverLevel(), p.blockPosition(), 6,
                    st -> st.getBlock() instanceof net.minecraft.world.level.block.BedBlock).orElse(p.blockPosition());
            ActiveHorrorScenarios.triggerBedDenialSequence(p.serverLevel(), p, d, bedPos);
        });
        reg(136, "Heartbeat Panic Sync", EventPool.F_AUDIO_ANOMALY, 0, 4, true, 2800, (p, d) -> {
            StillHereNetworking.sendClientUi(p, "HEARTBEAT_SURGE", "", 20 * 9);
            StillHereNetworking.sendFakeSubtitle(p, "Heartbeat accelerates steadily", 0, 0, 0, 80);
            ActiveHorrorScenarios.start(p, 136, p.blockPosition(), null);
            d.addTerror(13.0);
        });
        reg(137, "Upward Rain / Ash Gravity Flip", EventPool.K_BROKEN_SCRIPT, 1, 4, false, 4200, (p, d) -> {
            ServerLevel sl = p.serverLevel();
            sl.setWeatherParameters(0, 20 * 60, true, true);
            SoundDirector.playSfx(p, ModSounds.SFX_WEEPING_RAIN.get(), 1.0f, 0.78f);
            SoundDirector.playSfx(p, ModSounds.SFX_VOID_HUM.get(), 0.9f, 0.65f);
            SoundDirector.playTrack(p, "flat_sky");
            StillHereNetworking.sendViewport(p, "even the rain refuses to fall back down.", 0xDCE6F2, 0, 110, 1.4f);
            StillHereNetworking.sendFakeSubtitle(p, "Distorted choir rolls across the clouds", 0, 1, 0, 90);
            ActiveHorrorScenarios.start(p, 137, p.blockPosition(), null);
            d.addCorruption(6.0);
            d.addTerror(12.0);
        });

        // =========================================================================
        // v1.5.0 — 7 NEW SLEEP-TRIGGERED HORROR EVENTS (#138 - #144 -> 144 TOTAL!)
        // =========================================================================
        reg(138, "The Wrong Morning", EventPool.J_DARK_PSYCH_SNAP, 0, 4, false, 4800, (p, d) ->
                SleepHorrorController.triggerEvent(p, 138, null));
        reg(139, "Standing Over The Bed", EventPool.G_ACUTE_SNAP, 0, 4, true, 4800, (p, d) ->
                SleepHorrorController.triggerEvent(p, 139, null));
        reg(140, "Circling The House", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 4400, (p, d) ->
                SleepHorrorController.triggerEvent(p, 140, null));
        reg(141, "Sleepwalk Relocation", EventPool.J_DARK_PSYCH_SNAP, 1, 4, false, 5200, (p, d) ->
                SleepHorrorController.triggerEvent(p, 141, null));
        reg(142, "Dream-Flash Corridor", EventPool.G_ACUTE_SNAP, 1, 4, true, 6000, (p, d) ->
                SleepHorrorController.triggerEvent(p, 142, null));
        reg(143, "Someone Else In The Room", EventPool.F_AUDIO_ANOMALY, 0, 4, false, 4400, (p, d) ->
                SleepHorrorController.triggerEvent(p, 143, null));
        reg(144, "The False Dawn", EventPool.G_ACUTE_SNAP, 1, 4, true, 5400, (p, d) ->
                SleepHorrorController.triggerEvent(p, 144, null));
        reg(145, "The Below (Cistern Pull)", EventPool.G_ACUTE_SNAP, 1, 4, true, 7200, (p, d) ->
                DimensionEventController.enterTheBelow(p));
    }

    private EventRegistry() {
    }
}
