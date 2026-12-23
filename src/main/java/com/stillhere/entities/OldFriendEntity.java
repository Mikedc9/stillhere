package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.core.TensionEngine;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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

/**
 * old_friend: Pale cyan-white nametag drifting toward unfinished roofs; faded nostalgic colors holding a poppy.
 * Passive unless attacked or unfinished builds are griefed nearby.
 * v1.2.0: Crouching respectfully nearby earns warm dust motes, soft chime, and lowered Guilt.
 */
public class OldFriendEntity extends AbstractStillHereEntity {
    public static final int STATE_CROUCH = 0;
    public static final int STATE_WAVE = 1;
    public static final int STATE_DOOR_SLAM = 2;
    public static final int STATE_WALK = 3;

    private boolean acknowledged = false;

    public OldFriendEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setCustomName(Component.literal("old_friend").withStyle(ChatFormatting.AQUA));
        this.setCustomNameVisible(true);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        Player nearest = this.level().getNearestPlayer(this, 42.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        this.getLookControl().setLookAt(sp, 25.0F, 25.0F);
        double dist = this.distanceTo(sp);
        if (!acknowledged && sp.isShiftKeyDown() && dist < 14.0 && getAnimState() != STATE_DOOR_SLAM) {
            acknowledged = true;
            setAnimState(STATE_WAVE);
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            TensionEngine.triggerEmpathyReward(sp, data, this.blockPosition(), "Crouched quietly beside old_friend.");
            if (this.level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.2, this.getZ(), 12, 0.35, 0.5, 0.35, 0.015);
            }
            StillHereNetworking.sendViewport(sp, "glad you didn't forget how to wave.", 0xCBE8F0, 3, 90, 0.0f);
            setLifetimeTicks(45);
            return;
        }
        if (dist > 14.0 && dist < 34.0 && getAnimState() == STATE_CROUCH) {
            setAnimState(STATE_WAVE);
        } else if (dist < 4.5 && getAnimState() != STATE_DOOR_SLAM) {
            StillHereSavedData data = StillHereSavedData.get(sp.server);
            data.addAche(2.0);
            this.discard();
        }
    }

    @Override
    protected void onPlayerStruck(ServerPlayer player) {
        setAnimState(STATE_DOOR_SLAM);
        StillHereSavedData data = StillHereSavedData.get(player.server);
        data.addGuilt(12.0, "struck old_friend while they were only waiting");
        data.addTerror(10.0);
        player.level().playSound(null, player.blockPosition(), ModSounds.SFX_DOOR_SLAM.get(), SoundSource.HOSTILE, 1.1f, 0.85f);
        StillHereNetworking.sendViewport(player, "why did you finish it without me", 0xCBE8F0, 0, 90, 2.0f);
        StillHereNetworking.syncStateWithTransient(player, data, 0, 1, 0.8f, 18, false, 0, 0, 0, false);
        this.discard();
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            return switch (getAnimState()) {
                case STATE_WAVE -> state.setAndContinue(RawAnimation.begin().thenLoop("wave_distant"));
                case STATE_DOOR_SLAM -> state.setAndContinue(RawAnimation.begin().thenPlay("door_slam_snap"));
                case STATE_WALK -> state.setAndContinue(RawAnimation.begin().thenLoop("drift_walk"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("crouch_idle"));
            };
        }));
    }
}
