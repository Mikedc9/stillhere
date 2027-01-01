package com.stillhere.audio;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/**
 * Central helper for triggering the 26 soundtrack tracks, 34 custom horror SFX,
 * binaural 3D directional positioning behind the player's actual camera yaw/pitch,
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

    /**
     * Plays a tightly panned 3D spatial horror sound relative to the player's live camera yaw/pitch:
     * earOffset (- = hard left ear, + = hard right ear), backDist (>0 = directly behind shoulder).
     */
    public static void playBinauralBehind(ServerPlayer player, SoundEvent sound, float volume, float pitch,
                                          double earOffset, double backDist) {
        Vec3 forward = player.getLookAngle().multiply(1.0, 0.0, 1.0);
        if (forward.lengthSqr() < 0.001) forward = new Vec3(0.0, 0.0, 1.0);
        else forward = forward.normalize();
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);

        Vec3 target = player.getEyePosition()
                .subtract(forward.scale(backDist))
                .add(right.scale(earOffset));
        if (volume >= 0.8f) duckMusic(player, 40);
        player.level().playSound(null, target.x, target.y, target.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    public static void triggerDeadAir(ServerPlayer player, int ticks) {
        StillHereNetworking.sendClientUi(player, "DEAD_AIR", "", ticks);
        StillHereNetworking.sendFakeSubtitle(player, "Silence", 0, 0, 0, Math.min(80, ticks));
    }

    public static void playSnapBoom(ServerPlayer player) {
        duckMusic(player, 75);
        playSfx(player, ModSounds.SFX_JUMPSCARE_SNAP.get(), 1.45f, 0.96f);
    }

    /**
     * Plays the distinct, remastered horror jumpscare audio signature for the named entity
     * while aggressively ducking music & ambient channels so the silence-cut impact hits hard.
     */
    public static void playJumpscareSignature(ServerPlayer player, String entityKey) {
        StillHereNetworking.sendClientUi(player, "JUMPSCARE_DUCK", "", 65);
        String key = entityKey != null ? entityKey.toLowerCase() : "";
        SoundEvent sig = switch (key) {
            case "seen" -> ModSounds.SFX_JUMPSCARE_SEEN.get();
            case "unseen" -> ModSounds.SFX_JUMPSCARE_UNSEEN.get();
            case "blank_player" -> ModSounds.SFX_JUMPSCARE_BLANK_PLAYER.get();
            case "null_chunk" -> ModSounds.SFX_JUMPSCARE_NULL_CHUNK.get();
            default -> ModSounds.SFX_JUMPSCARE_SNAP.get();
        };
        player.level().playSound(null, player.blockPosition(), sig, SoundSource.HOSTILE, 1.5f, 1.0f);
    }

    private SoundDirector() {
    }
}
