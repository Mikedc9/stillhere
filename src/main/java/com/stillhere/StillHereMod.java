package com.stillhere;

import com.mojang.logging.LogUtils;
import com.stillhere.commands.StillHereCommands;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModAttachments;
import com.stillhere.core.ModBlocks;
import com.stillhere.core.ModCreativeTabs;
import com.stillhere.core.ModItems;
import com.stillhere.core.ModSounds;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.TensionEngine;
import com.stillhere.entities.ModEntities;
import com.stillhere.events.ActiveHorrorScenarios;
import com.stillhere.events.ClosureManager;
import com.stillhere.events.EventDirector;
import com.stillhere.events.EventRegistry;
import com.stillhere.events.PassiveAnimalHorrorManager;
import com.stillhere.events.SleepHorrorController;
import com.stillhere.events.StalkerBehaviorDirector;
import com.stillhere.world.CorruptionEngine;
import com.stillhere.world.DimensionEventController;
import com.stillhere.world.LiminalStructureManager;
import com.stillhere.world.ModStructures;
import com.stillhere.world.WhiteoutController;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

@Mod(StillHereMod.MOD_ID)
public class StillHereMod {
    public static final String MOD_ID = "stillhere";
    public static final Logger LOGGER = LogUtils.getLogger();

    public StillHereMod(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Initializing {} (Minecraft 1.21.1 NeoForge)", MOD_ID);

        // Register Archive Settings config
        modContainer.registerConfig(ModConfig.Type.COMMON, StillHereConfig.SPEC);

        // Core registries
        ModAttachments.register(modEventBus);
        ModBlocks.register(modEventBus);
        ModItems.register(modEventBus);
        ModSounds.register(modEventBus);
        ModEntities.register(modEventBus);
        ModStructures.register(modEventBus);
        ModCreativeTabs.register(modEventBus);

        // Mod bus events
        modEventBus.addListener(StillHereNetworking::register);

        // Game bus events
        NeoForge.EVENT_BUS.register(TensionEngine.class);
        NeoForge.EVENT_BUS.register(ClosureManager.class);
        NeoForge.EVENT_BUS.register(LethalityEngine.class);
        NeoForge.EVENT_BUS.register(DimensionEventController.class);
        NeoForge.EVENT_BUS.register(ActiveHorrorScenarios.class);
        NeoForge.EVENT_BUS.register(StalkerBehaviorDirector.class);
        NeoForge.EVENT_BUS.register(PassiveAnimalHorrorManager.class);
        NeoForge.EVENT_BUS.register(SleepHorrorController.class);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> StillHereCommands.register(e.getDispatcher()));

        // Slice 4 & v1.1.0 world hooks
        SliceHooks.structureSpawner = LiminalStructureManager::spawnStructure;
        SliceHooks.whiteoutHandler = (player, enter) -> enter
                ? WhiteoutController.enterWhiteout(player)
                : WhiteoutController.exitWhiteout(player);
        SliceHooks.worldSliceTicker = (level, player, data) -> {
            LiminalStructureManager.tickActiveLoops(level, player, data);
            DimensionEventController.tick(level, player, data);
            ActiveHorrorScenarios.tick(level, player, data);
            StalkerBehaviorDirector.tick(level, player, data);
            CorruptionEngine.tick(level, player, data);
        };

        // Slice 5 100-event & closure hooks
        SliceHooks.eventTrigger = EventRegistry::trigger;
        SliceHooks.eventDirectorTicker = EventDirector::tick;
        SliceHooks.closureExecutor = ClosureManager::executeClosure;
    }
}
