package com.stillhere.audio;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/**
 * Central helper for triggering the 26 soundtrack tracks, 34 custom horror SFX,
 * dead-air suppression, and smooth audio ducking so scares punch through clearly.
 */
public final class SoundDirector {
    public static void playTrack(ServerPlayer player, String trackId) {
        StillHereNetworking.sendClientUi(player, "PLAY_TRACK", trackId, 0);
    }

    public static void duckMusic(ServerPlayer player, int ticks) {
        StillHereNetworking.sendClientUi(player, "AUDIO_DUCK", "", ticks);
    }

    public static void playSfx(ServerPlayer player, SoundEvent sound, float volume, float pitch) {
        if (volume >= 0.85f) {
            duckMusic(player, 45);
        }
        player.level().playSound(null, player.blockPosition(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    public static void playSfxAt(ServerPlayer player, BlockPos pos, SoundEvent sound, float volume, float pitch) {
        if (volume >= 0.9f) {
            duckMusic(player, 35);
        }
        player.level().playSound(null, pos, sound, SoundSource.AMBIENT, volume, pitch);
    }

    public static void triggerDeadAir(ServerPlayer player, int ticks) {
        StillHereNetworking.sendClientUi(player, "DEAD_AIR", "", ticks);
        StillHereNetworking.sendFakeSubtitle(player, "Silence", 0, 0, 0, Math.min(80, ticks));
    }

    public static void playSnapBoom(ServerPlayer player) {
        duckMusic(player, 70);
        playSfx(player, ModSounds.SFX_SNAP_BOOM.get(), 1.05f, 0.9f);
    }

    private SoundDirector() {
    }
}
