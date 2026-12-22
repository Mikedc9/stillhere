package com.stillhere.core;

import com.stillhere.StillHereMod;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.JukeboxSong;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Registers all 12 soundtrack tracks and 16 custom positional/UI horror SFX.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, StillHereMod.MOD_ID);

    // 12-Track Soundtrack
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_01_LEFT_ON_READ = reg("music.left_on_read");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_02_JULY_PORCH = reg("music.july_porch");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_03_CEDARLINE_AIR = reg("music.cedarline_air");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_04_TAPE_04_SUNDAY = reg("music.tape_04_sunday");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_05_SHALLOW_ECHO = reg("music.shallow_echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_06_HALLWAY_HUM = reg("music.hallway_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_07_NOBODY_ELSE = reg("music.nobody_else");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_08_STILL_SMELTING = reg("music.still_smelting");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_09_MEMORY_LEAK = reg("music.memory_leak");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_10_ALMOST_HOME = reg("music.almost_home");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_11_STATIC_WINDOW = reg("music.static_window");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_12_TURN_OFF_THE_LIGHTS = reg("music.turn_off_the_lights");

    // 16 Custom SFX
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_SNAP_BOOM = reg("sfx.snap_boom");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_DOOR_SLAM = reg("sfx.door_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WOOD_KNOCK = reg("sfx.wood_knock");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_HEAVY_BREATH = reg("sfx.heavy_breath");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_GLITCH_STATIC = reg("sfx.glitch_static");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_LIGHTBULB_POP = reg("sfx.lightbulb_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_TAPE_SKIP = reg("sfx.tape_skip");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_DISTANT_BELL = reg("sfx.distant_bell");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_GHOST_WHISTLE = reg("sfx.ghost_whistle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_MUFFLED_LAUGHTER = reg("sfx.muffled_laughter");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WOLF_WHINE = reg("sfx.wolf_whine");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_LIGHT_SWITCH = reg("sfx.light_switch");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WINDOW_TAP = reg("sfx.window_tap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_VOID_HUM = reg("sfx.void_hum");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WEEPING_RAIN = reg("sfx.weeping_rain");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_EAR_CRUNCH = reg("sfx.ear_crunch");

    public static final ResourceKey<JukeboxSong> TAPE_04_SUNDAY_SONG = ResourceKey.create(
            Registries.JUKEBOX_SONG,
            ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, "tape_04_sunday")
    );

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String id) {
        return SOUND_EVENTS.register(id, () ->
                SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(StillHereMod.MOD_ID, id)));
    }

    public static void register(IEventBus bus) {
        SOUND_EVENTS.register(bus);
    }

    private ModSounds() {
    }
}
