package com.stillhere.items;

import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/**
 * Diegetic Field Journal / Archive Log Item:
 * Tracks discovered lore structures, signs/books read, memory realms visited, clues decoded,
 * and the current emotional "feel" of the world (poetic entries, zero dry debug numbers).
 */
public class FieldJournalItem extends Item {
    public FieldJournalItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer sp) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            String payload = buildDiegeticJournalText(data);
            StillHereNetworking.sendClientUi(sp, "OPEN_JOURNAL", payload, 0);
            level.playSound(null, sp.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.92f);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.stillhere.field_journal.1").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
        tooltip.add(Component.translatable("tooltip.stillhere.field_journal.2").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static String buildDiegeticJournalText(StillHereSavedData d) {
        List<String> pages = new ArrayList<>();

        // Page 1: How the World Feels
        StringBuilder p1 = new StringBuilder();
        p1.append("FIELD JOURNAL — HOW IT FEELS\n\n");
        p1.append(describeAtmosphere(d)).append("\n\n");
        if (d.getEmpathyCount() >= 3) {
            p1.append("Small kindnesses linger longer than torches here. Something quiet seems less afraid when you slow down.");
        } else if (d.getGuilt() >= 45.0) {
            p1.append("The air feels heavy whenever you look away. Doors remember how hard they were slammed.");
        } else {
            p1.append("Every path looks half-finished, like somebody stood up for dinner and meant to come right back.");
        }
        pages.add(p1.toString());

        // Page 2: Places Found (Structures)
        StringBuilder p2 = new StringBuilder();
        p2.append("PLACES LEFT BEHIND\n\n");
        if (d.getDiscoveredStructures().isEmpty()) {
            p2.append("Nothing mapped yet.\nWalk past the familiar hills — old builds tend to hide where the fog sits low.");
        } else {
            int shown = 0;
            for (String s : d.getDiscoveredStructures()) {
                p2.append("- ").append(prettyStructureName(s)).append("\n");
                shown++;
                if (shown >= 9) {
                    int more = d.getDiscoveredStructures().size() - shown;
                    if (more > 0) p2.append("...and ").append(more).append(" more quiet ruins.\n");
                    break;
                }
            }
        }
        pages.add(p2.toString());

        // Page 3: Places Remembered (Memory Realms & Liminal Pulls)
        StringBuilder p3 = new StringBuilder();
        p3.append("PLACES REMEMBERED\n\n");
        if (d.getVisitedRealms().isEmpty()) {
            p3.append("Only the waking terrain so far.\nSome nights, the fog folds inward and takes you somewhere older.");
        } else {
            for (String r : d.getVisitedRealms()) {
                p3.append("- ").append(prettyRealmName(r)).append("\n");
            }
        }
        pages.add(p3.toString());

        // Page 4: Clues & Margin Notes
        StringBuilder p4 = new StringBuilder();
        p4.append("CLUES & MARGIN NOTES\n\n");
        if (d.getArgSignsRead() > 0) {
            p4.append("Wooden signs keep repeating the first letters of a sentence nobody finished.\n");
        }
        if (d.isArchiveDropped()) {
            p4.append("Old notes surfaced inside stillhere_archive/.\n");
        }
        if (d.isHouseLoopExtinguished()) {
            p4.append("The starter house finally grew dark and quiet.\n");
        }
        int sleepCount = 0;
        for (int sid = 138; sid <= 144; sid++) {
            if (d.hasTriggeredEvent(sid)) sleepCount++;
        }
        if (sleepCount > 0) {
            p4.append("Rest hasn't been safe lately (").append(sleepCount).append("/7 restless nights remembered).\n");
        }
        if (!d.getJournalNotes().isEmpty()) {
            p4.append("\n");
            int start = Math.max(0, d.getJournalNotes().size() - 5);
            for (int i = start; i < d.getJournalNotes().size(); i++) {
                p4.append("* ").append(d.getJournalNotes().get(i)).append("\n");
            }
        } else if (d.getArgSignsRead() == 0 && !d.isArchiveDropped()) {
            p4.append("Watch old signs, abandoned chests, and quiet rooms.\nSomeone tried to spell out how to let this place rest.");
        }
        pages.add(p4.toString());

        return String.join("\u001E", pages);
    }

    private static String describeAtmosphere(StillHereSavedData d) {
        if (d.getPhase() >= 5) {
            return "Morning light finally reaches the grass. Nothing is pacing behind the walls anymore.";
        }
        return switch (d.getPhase()) {
            case 0 -> "The treeline watches too closely after sundown. Footsteps arrive half a second after yours stop.";
            case 1 -> "Something outside the torchlight is angry that it was left running in the dark for so long.";
            case 2 -> "The hostility keeps slipping. Behind the static and slammed doors, it sounds less like rage and more like panic.";
            case 3 -> "The jumpscares are fading into long silences. Half the chunks feel like they are forgetting what color grass used to be.";
            default -> "Rain falls over pale ash and broken seams. Whoever stayed behind just doesn't want to be the last one online.";
        };
    }

    private static String prettyStructureName(String id) {
        return switch (id) {
            case "house_loop" -> "The Unfinished Starter House (open NW roof)";
            case "shallow_basin" -> "Shallow Tiled Basin (ankle-deep echo)";
            case "hallway_09" -> "Archive Hallway 09 (leave something at Door 04)";
            case "descent_spiral" -> "The Aging Stairwell (stand still to climb out)";
            case "basement_cutout" -> "Sealed Subterranean Bedroom (poster marks)";
            case "quiet_grid" -> "Flat Alpha Plaza (don't run)";
            case "drain_room" -> "Flooded Cellar Drain";
            case "half_crossing" -> "The Skybridge ('brb.')";
            case "dock_00" -> "Unloaded Horizon Pier (dock_00)";
            case "old_cobble_tower" -> "Crooked Cobble Watchtower";
            case "abandoned_minecart_line" -> "Dead Minecart Line";
            case "empty_classroom" -> "Empty Brick Classroom (attendance: 1)";
            case "floating_dirt_hut" -> "First-Night Dirt Hut (mid-air)";
            case "empty_sandstone_hall" -> "Sandstone Hall (statue facing the wall)";
            case "one_street_town" -> "The Street That Stopped";
            case "overgrown_greenhouse" -> "Overgrown Glass Greenhouse";
            case "flooded_cellar_well" -> "Meadow Well (tunnel below)";
            case "broken_bridge_archive" -> "The Half-Bridge That Stopped";
            case "the_forgotten_dockhouse" -> "Forgotten Bait & Tackle Shed";
            case "memory_mailbox_row" -> "Dead-End Mailbox Lane";
            case "old_server_spawn_platform" -> "Original Mossy Spawn Square";
            case "the_unfinished_fence_farm" -> "Three-Sided Animal Pen";
            case "hollow_lighthouse" -> "Dark Coastal Lighthouse (tallied walls)";
            case "childhood_bunker" -> "Secret Dirt Bunker (never found)";
            case "corrupted_player_echo" -> "An Echo of Your Own Shelter";
            case "abandoned_player_base" -> "Abandoned Two-Story Base (armor stands left behind)";
            default -> id.replace('_', ' ');
        };
    }

    private static String prettyRealmName(String id) {
        return switch (id) {
            case "whiteout" -> "The Whiteout (milky Alpha fog)";
            case "old_house" -> "The Old House (he never moved from the door)";
            case "zero_light" -> "Zero Light (flooded black hallway)";
            case "before_loaded" -> "Before It Loaded (dissolving grass strip)";
            case "narrow_hall" -> "The Narrow Hall (lamps popping behind you)";
            case "endless_basement" -> "The Endless Basement (black water sump)";
            case "attic" -> "The Attic Between Walls (steps overhead)";
            case "static_clearing" -> "The Static Clearing (five figures in the ash)";
            case "the_below" -> "The Below (iron-barred cistern beneath the flooded well)";
            case "treehouse" -> "The Half-Built Treehouse (golden afternoon)";
            case "last_campfire" -> "The Last Campfire (three embers left)";
            case "unpacked_bedroom" -> "The Unpacked Bedroom (moving day sunbeams)";
            case "quiet_pier" -> "The Quiet Pier (ripples in still dusk water)";
            case "old_swing" -> "The Old Swing (hilltop above the clouds)";
            default -> id.replace('_', ' ');
        };
    }
}
