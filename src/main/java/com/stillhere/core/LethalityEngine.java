package com.stillhere.core;

import com.stillhere.StillHereMod;
import com.stillhere.audio.SoundDirector;
import com.stillhere.world.WorldSignHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * v1.1.0 Conditional Lethality Engine ("Can Kill, Not Every Time"):
 * - Fair 15-30% base lethal chance scaling with low HP (<40%), provocation, and ignored warnings.
 * - 20-minute Post-Death Mercy cooldown after any mod-caused death (0% lethal rolls).
 * - Safe Keep-Inventory or Bed/Spawn Grave Chest protection so players fear dying without losing hours of gear.
 * - 7 Custom Unsettling Death Messages registered via Minecraft 1.21.1 DamageType registry.
 */
public final class LethalityEngine {
    public static final long MERCY_DURATION_TICKS = 20L * 60L * 20L; // 20 real-world minutes (24,000 ticks)
    private static final Random RNG = new Random();

    // Custom 1.21.1 DamageType keys
    public static final ResourceKey<DamageType> STAYED_TOO_LONG = key("stayed_too_long");
    public static final ResourceKey<DamageType> LOOKED_STRAIGHT = key("looked_straight");
    public static final ResourceKey<DamageType> FORGOT_WAY_BACK = key("forgot_way_back");
    public static final ResourceKey<DamageType> OPENED_THE_DOOR = key("opened_the_door");
    public static final ResourceKey<DamageType> LEFT_IN_DARK = key("left_in_dark");
    public static final ResourceKey<DamageType> WORE_FACE = key("wore_face");
    public static final ResourceKey<DamageType> BROKE_PROMISE = key("broke_promise");
    public static final ResourceKey<DamageType> SEEN_CATCH = key("seen_catch");
    public static final ResourceKey<DamageType> UNSEEN_STARE = key("unseen_stare");

    private static final Set<UUID> PENDING_MOD_DEATH = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, List<ItemStack>> SAVED_INVENTORIES = new ConcurrentHashMap<>();
    private static final Set<UUID> PLAY_LAST_HEART_ON_RESPAWN = ConcurrentHashMap.newKeySet();

    private static ResourceKey<DamageType> key(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, id));
    }

    /**
     * Resolves an eligible horror catch/ambush.
     *
     * @return true if the player was genuinely killed by the lethal roll; false if they survived with heavy scare/damage.
     */
    public static boolean resolveCatch(
            ServerPlayer player,
            ResourceKey<DamageType> deathType,
            boolean provoked,
            boolean ignoredWarning,
            String survivalViewportMsg
    ) {
        StillHereSavedData data = StillHereSavedData.get(player.server);
        ServerLevel level = player.serverLevel();
        long now = level.getGameTime();

        // Determine if a lethal roll is permitted (per-UUID Post-Death Mercy cooldown!)
        var prof = data.getProfile(player);
        boolean configAllowed = StillHereConfig.COMMON.allowLethalEvents.get()
                && StillHereConfig.pace() != StillHereConfig.PacePreset.MUSEUM_PEACEFUL;
        int forcedMode = data.getLethalOverrideMode(); // 0=normal, 1=force, -1=off
        boolean inMercy = now < Math.max(prof.getPostDeathMercyUntilTick(), data.getPostDeathMercyUntilTick());

        boolean willKill = false;
        if (forcedMode == 1) {
            willKill = true;
        } else if (forcedMode != -1 && configAllowed && !inMercy && !player.isCreative() && !player.isSpectator()) {
            double chance = computeLethalChance(player, data, provoked, ignoredWarning);
            willKill = RNG.nextDouble() < chance;
        }

        if (willKill) {
            // Genuine conditional horror death (20-min Post-Death Mercy per player UUID!)
            prof.setPostDeathMercyUntilTick(now + MERCY_DURATION_TICKS);
            data.setPostDeathMercyUntilTick(now + MERCY_DURATION_TICKS);
            data.addTerror(18.0);
            StillHereNetworking.syncStateWithTransient(player, data, 15, 2, 1.0f, 30, false, 0, 0, 0, false);
            SoundDirector.playSfx(player, ModSounds.SFX_SUB_DROP.get(), 1.2f, 0.78f);
            SoundDirector.playSfx(player, ModSounds.SFX_HURT_ECHO.get(), 1.0f, 0.88f);

            PENDING_MOD_DEATH.add(player.getUUID());
            PLAY_LAST_HEART_ON_RESPAWN.add(player.getUUID());
            var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(deathType);
            DamageSource src = holder.map(DamageSource::new).orElseGet(() -> level.damageSources().genericKill());
            player.hurt(src, 9999.0F);
            // If another mod cancelled lethal damage, clear pending flag cleanly
            if (player.isAlive()) {
                PENDING_MOD_DEATH.remove(player.getUUID());
                return false;
            }
            return true;
        }

        // Default (~70-85% of catches): Brutal jumpscare + heavy non-lethal damage (leaves 1-3 hearts)
        float hp = player.getHealth();
        float targetHp = Math.max(2.0F, Math.min(6.0F, 2.0F + RNG.nextFloat() * 4.0F));
        if (hp > targetHp) {
            player.setHealth(targetHp);
        } else if (hp > 1.0F) {
            player.setHealth(Math.max(1.0F, hp - 1.0F));
        }

        player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 75, 0, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
        SoundDirector.playSfx(player, ModSounds.SFX_SUB_DROP.get(), 1.15f, 0.85f);
        SoundDirector.playSfx(player, ModSounds.SFX_HURT_ECHO.get(), 0.9f, 0.95f);
        StillHereNetworking.syncStateWithTransient(player, data, 12, 1, 1.0f, 38, false, 0, 0, 0, false);
        if (survivalViewportMsg != null && !survivalViewportMsg.isBlank()) {
            StillHereNetworking.sendViewport(player, survivalViewportMsg, 0xFFCCCC, 0, 75, 4.0f);
        }
        if (player.getHealth() <= 4.5F) {
            SoundDirector.playTrack(player, "last_heart");
        }
        data.addTerror(12.0);
        StillHereNetworking.syncState(player, data);
        return false;
    }

    public static double computeLethalChance(ServerPlayer player, StillHereSavedData data, boolean provoked, boolean ignoredWarning) {
        double chance = 0.18; // Base ~18% (in 15-30% range)
        if (player.getHealth() < player.getMaxHealth() * 0.40F) {
            chance += 0.24; // Low HP (<40%) scales danger up cleanly
        }
        if (provoked) {
            chance += 0.22; // Provoked entity / griefed Old House / harmed dog
        }
        if (ignoredWarning) {
            chance += 0.16; // Ignored explicit FREEZE / DON'T RUN / STOP warning
        }
        if (data.getProfile(player).getEntityAttackCount() >= 2 || data.getEntityAttackCount() >= 2) {
            chance += 0.14; // Repeatedly attacking unkillable horror entities
        }
        if (data.getTerror() >= 80.0) {
            chance += 0.06;
        }
        return Math.max(0.15, Math.min(0.85, chance));
    }

    public static void markPendingModDeath(ServerPlayer player) {
        PENDING_MOD_DEATH.add(player.getUUID());
        PLAY_LAST_HEART_ON_RESPAWN.add(player.getUUID());
    }

    public static void clearPendingModDeath(ServerPlayer player) {
        PENDING_MOD_DEATH.remove(player.getUUID());
        PLAY_LAST_HEART_ON_RESPAWN.remove(player.getUUID());
    }

    public static DamageSource createDamageSource(ServerLevel level, ResourceKey<DamageType> type) {
        var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolder(type);
        return holder.map(DamageSource::new).orElseGet(() -> level.damageSources().magic());
    }

    public static long getRemainingMercySeconds(ServerLevel level, StillHereSavedData data) {
        long rem = data.getPostDeathMercyUntilTick() - level.getGameTime();
        return Math.max(0L, rem / 20L);
    }

    public static long getRemainingMercySeconds(ServerPlayer player, StillHereSavedData data) {
        long until = Math.max(data.getProfile(player).getPostDeathMercyUntilTick(), data.getPostDeathMercyUntilTick());
        long rem = until - player.serverLevel().getGameTime();
        return Math.max(0L, rem / 20L);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        boolean isStillHereDeath = PENDING_MOD_DEATH.contains(id)
                || event.getSource().getMsgId().startsWith("stillhere.");
        if (!isStillHereDeath) return;

        PENDING_MOD_DEATH.add(id);
        StillHereConfig.Common.DeathInventoryMode mode = StillHereConfig.COMMON.deathInventoryMode.get();
        if (mode == StillHereConfig.Common.DeathInventoryMode.KEEP_INVENTORY) {
            List<ItemStack> snapshot = new ArrayList<>();
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                snapshot.add(st.isEmpty() ? ItemStack.EMPTY : st.copy());
            }
            SAVED_INVENTORIES.put(id, snapshot);
            inv.clearContent();
        } else if (mode == StillHereConfig.Common.DeathInventoryMode.GRAVE_CHEST) {
            List<ItemStack> items = new ArrayList<>();
            Inventory inv = player.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i);
                if (!st.isEmpty()) items.add(st.copy());
            }
            inv.clearContent();
            placeSafeGraveChest(player, items);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        UUID id = player.getUUID();
        if (!PENDING_MOD_DEATH.contains(id)) return;
        if (StillHereConfig.COMMON.deathInventoryMode.get() != StillHereConfig.Common.DeathInventoryMode.VANILLA_DROP) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (!(event.getEntity() instanceof ServerPlayer newPlayer)) return;
        if (!event.isWasDeath()) return;
        UUID id = newPlayer.getUUID();
        List<ItemStack> saved = SAVED_INVENTORIES.remove(id);
        if (saved != null) {
            Inventory inv = newPlayer.getInventory();
            for (int i = 0; i < Math.min(saved.size(), inv.getContainerSize()); i++) {
                inv.setItem(i, saved.get(i));
            }
        }
        PENDING_MOD_DEATH.remove(id);
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp)) return;
        if (PLAY_LAST_HEART_ON_RESPAWN.remove(sp.getUUID())) {
            SoundDirector.playTrack(sp, "last_heart");
            StillHereNetworking.sendViewport(sp, "you woke up shaking. (20m Mercy active)", 0xD8D4CE, 3, 110, 0.3f);
        }
    }

    private static void placeSafeGraveChest(ServerPlayer player, List<ItemStack> items) {
        if (items.isEmpty()) return;
        ServerLevel overworld = player.server.getLevel(Level.OVERWORLD);
        if (overworld == null) return;
        BlockPos target = player.getRespawnPosition();
        if (target == null) {
            target = StillHereSavedData.get(player.server).getAnchorOr(overworld.getSharedSpawnPos());
        }
        // Find an open spot near bed/spawn
        BlockPos chestPos = target.above();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockPos cand = target.offset(dx, 0, dz);
                if (overworld.isEmptyBlock(cand)) {
                    chestPos = cand;
                    break;
                }
            }
        }
        // Place up to 2 chests side-by-side if player had > 27 items
        int split = Math.min(27, items.size());
        WorldSignHelper.placeChest(overworld, chestPos, items.subList(0, split));
        if (items.size() > 27) {
            WorldSignHelper.placeChest(overworld, chestPos.east(), items.subList(27, Math.min(54, items.size())));
        }
        player.sendSystemMessage(Component.literal("[stillhere] Your belongings were placed safely in a Grave Chest at " + chestPos.toShortString()));
    }

    private LethalityEngine() {
    }
}
