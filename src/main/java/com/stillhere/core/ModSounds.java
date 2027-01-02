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
 * Registers all 26 original stereo soundtrack tracks and 34 custom positional/UI/block horror SFX.
 */
public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUND_EVENTS =
            DeferredRegister.create(BuiltInRegistries.SOUND_EVENT, StillHereMod.MOD_ID);

    // Original 12-Track Soundtrack (#1-#12)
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

    // v1.1.0 Expanded Soundtrack (#13-#20)
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_13_PORCH_DOG = reg("music.porch_dog");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_14_UNDER_THE_FLOOR = reg("music.under_the_floor");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_15_FLAT_SKY = reg("music.flat_sky");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_16_COBBLE_RAIN = reg("music.cobble_rain");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_17_SOMEONE_WATCHED = reg("music.someone_watched");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_18_EMPTY_STREET = reg("music.empty_street");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_19_LAST_HEART = reg("music.last_heart");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_20_DID_YOU_MEAN_TO = reg("music.did_you_mean_to");

    // v1.2.0 New Atmospheric & Realm Tracks (#21-#26)
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_21_NARROW_BUZZ = reg("music.narrow_buzz");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_22_BLACK_WATER = reg("music.black_water");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_23_RAFTERS_CREAK = reg("music.rafters_creak");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_24_STATIC_RING = reg("music.static_ring");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_25_SUMMER_LADDER = reg("music.summer_ladder");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRACK_26_LAST_EMBERS = reg("music.last_embers");

    // 25 Existing Horror & Nostalgic SFX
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
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_HEAVY_DOOR_SLAM = reg("sfx.heavy_door_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_NECK_SNAP = reg("sfx.neck_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_DOG_WHIMPER = reg("sfx.dog_whimper");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_MUFFLED_CRYING = reg("sfx.muffled_crying");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_SPRINT_STEPS = reg("sfx.sprint_steps");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_FUSE_POP = reg("sfx.fuse_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_SUB_DROP = reg("sfx.sub_drop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_HURT_ECHO = reg("sfx.hurt_echo");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_GLASS_SHATTER_SCARE = reg("sfx.glass_shatter_scare");

    // v1.2.0 New Glitched Block, Jumpscare & Empathy SFX (9 new -> 34 total)
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_STATIC_CRACKLE = reg("sfx.static_crackle");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_PHANTOM_SNAP = reg("sfx.phantom_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_VOID_SLOSH = reg("sfx.void_slosh");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_BALLAST_CLICK = reg("sfx.ballast_click");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_CEILING_SPLINTER = reg("sfx.ceiling_splinter");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WATER_ERUPT = reg("sfx.water_erupt");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_LAMP_POP = reg("sfx.lamp_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_STATIC_SNAP = reg("sfx.static_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WARM_CHIME = reg("sfx.warm_chime");

    // v1.5.0 Remastered Entity Jumpscare Signatures & Spatial 3D Horror SFX Pack (13 new -> 47 total SFX)
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_JUMPSCARE_SEEN = reg("sfx.jumpscare_seen");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_JUMPSCARE_UNSEEN = reg("sfx.jumpscare_unseen");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_JUMPSCARE_BLANK_PLAYER = reg("sfx.jumpscare_blank_player");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_JUMPSCARE_NULL_CHUNK = reg("sfx.jumpscare_null_chunk");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_JUMPSCARE_SNAP = reg("sfx.jumpscare_snap");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_HEARTBEAT_THUMP = reg("sfx.heartbeat_thump");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_GHOST_PICKAXE = reg("sfx.ghost_pickaxe");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WRONG_FOOTSTEP = reg("sfx.wrong_footstep");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_UPSTAIRS_CHEST = reg("sfx.upstairs_chest");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_BEHIND_EXHALE = reg("sfx.behind_exhale");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WRONG_MOB_VOCAL = reg("sfx.wrong_mob_vocal");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_CORRUPTED_ANIMAL_SCREECH = reg("sfx.corrupted_animal_screech");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_BREAKER_POP = reg("sfx.breaker_pop");

    // v1.7.0 8 New LOUD Chair-Jumping Horror SFX (55 total SFX!)
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_SCREAM_SHRIEK_LOUD = reg("sfx.scream_shriek_loud");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_METALLIC_SCREECH_SLAM = reg("sfx.metallic_screech_slam");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_CORRIDOR_ROAR_STINGER = reg("sfx.corridor_roar_stinger");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_NECK_CRACK_LUNGE = reg("sfx.neck_crack_lunge");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_STATIC_BURST_SCREAM = reg("sfx.static_burst_scream");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_WHISPER_CHOIR_BURST = reg("sfx.whisper_choir_burst");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_DOOR_BANG_VIOLENT = reg("sfx.door_bang_violent");
    public static final DeferredHolder<SoundEvent, SoundEvent> SFX_BREATH_IN_EAR_LOUD = reg("sfx.breath_in_ear_loud");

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
