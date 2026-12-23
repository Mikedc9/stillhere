package com.stillhere.core;

import com.stillhere.StillHereMod;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

import java.util.Set;

/**
 * Clean server-side helper for granting silent stillhere milestones in the 10-node Advancement Tree.
 */
public final class AdvancementHelper {
    private static final Set<String> SCARY_REALMS = Set.of("narrow_hall", "endless_basement", "attic", "static_clearing");
    private static final Set<String> MEMORY_REALMS = Set.of("old_house", "treehouse", "last_campfire", "unpacked_bedroom", "quiet_pier", "old_swing");

    public static void grant(ServerPlayer player, String id) {
        if (player == null || player.server == null || id == null || id.isBlank()) return;
        ResourceLocation rl = ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, id);
        AdvancementHolder holder = player.server.getAdvancements().get(rl);
        if (holder == null) return;
        var progress = player.getAdvancements().getOrStartProgress(holder);
        if (!progress.isDone()) {
            for (String crit : progress.getRemainingCriteria()) {
                player.getAdvancements().award(holder, crit);
            }
        }
    }

    public static void checkRealmMilestones(ServerPlayer player, StillHereSavedData data) {
        Set<String> visited = data.getVisitedRealms();
        if (visited.containsAll(SCARY_REALMS)) {
            grant(player, "all_scary_realms");
        }
        if (visited.containsAll(MEMORY_REALMS)) {
            grant(player, "every_memory");
        }
    }

    private AdvancementHelper() {
    }
}
