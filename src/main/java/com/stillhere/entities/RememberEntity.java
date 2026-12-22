package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.memory.MemoryBuffer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.List;

/**
 * REMEMBER: Desaturated, flickering copy of the player's own skin & Day 1 tool.
 * Plays back recorded MemoryBuffer snippets; freezes & snaps head 180° when approached, or sheds skin into black fog.
 */
public class RememberEntity extends AbstractStillHereEntity {
    public static final int STATE_WALK = 0;
    public static final int STATE_MINE = 1;
    public static final int STATE_MIRROR_FREEZE = 2;
    public static final int STATE_SKIN_SHED = 3;

    private List<MemoryBuffer.MovementSample> playback = List.of();
    private int playbackIndex = 0;
    private int freezeTicks = 0;

    public RememberEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public void loadPlayback(List<MemoryBuffer.MovementSample> samples) {
        this.playback = samples != null ? samples : List.of();
        this.playbackIndex = 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        Player nearest = this.level().getNearestPlayer(this, 36.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        double dist = this.distanceTo(sp);
        if (dist < 4.5) {
            if (getAnimState() != STATE_MIRROR_FREEZE && getAnimState() != STATE_SKIN_SHED) {
                setAnimState(STATE_MIRROR_FREEZE);
                StillHereNetworking.sendFakeSubtitle(sp, "Footsteps (your own)", 0, 0, -1, 50);
            }
            freezeTicks++;
            if (freezeTicks == 28) {
                setAnimState(STATE_SKIN_SHED);
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_SNAP_BOOM.get(), SoundSource.HOSTILE, 0.9f, 1.15f);
                if (this.level() instanceof ServerLevel sl) {
                    sl.sendParticles(ParticleTypes.LARGE_SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 24, 0.4, 0.8, 0.4, 0.04);
                }
                StillHereSavedData data = StillHereSavedData.get(sp.server);
                StillHereNetworking.syncStateWithTransient(sp, data, 0, 1, 0.7f, 15, false, 0, 0, 0, false);
            }
            if (freezeTicks > 40) {
                this.discard();
            }
            return;
        }

        // Play back MemoryBuffer movement snippets every 5 ticks
        if (!playback.isEmpty() && this.tickCount % 5 == 0) {
            MemoryBuffer.MovementSample s = playback.get(playbackIndex % playback.size());
            playbackIndex++;
            this.setPos(s.x(), s.y(), s.z());
            this.setYRot(s.yaw());
            this.setXRot(s.pitch());
            setAnimState(s.swinging() ? STATE_MINE : STATE_WALK);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state -> {
            return switch (getAnimState()) {
                case STATE_MINE -> state.setAndContinue(RawAnimation.begin().thenLoop("mine_air"));
                case STATE_MIRROR_FREEZE -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("freeze_mirror_head"));
                case STATE_SKIN_SHED -> state.setAndContinue(RawAnimation.begin().thenPlay("skin_shed_lunge"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("playback_walk"));
            };
        }));
    }
}
