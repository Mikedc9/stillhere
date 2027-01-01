package com.stillhere.entities;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.core.TensionEngine;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * OUTLINE: Taller, narrow matte fog-grey faceless silhouette (model & skin untouched!).
 * States: 0=idle, 1=head_tilt_15, 2=nod, 3=peripheral_lunge, 4=kneel_weep (Event #100 climax).
 * v1.5.0: Strict 1.5s (30-tick) direct gaze lock + partial-body cover peeking & smooth ducking,
 * while preserving empathetic crouch-nod recognition and Event #100 The Last Witness.
 */
public class OutlineEntity extends AbstractStillHereEntity {
    public static final int STATE_IDLE = 0;
    public static final int STATE_HEAD_TILT = 1;
    public static final int STATE_NOD = 2;
    public static final int STATE_LUNGE = 3;
    public static final int STATE_KNEEL_WEEP = 4;

    private final GazeLockHelper.GazeLockTracker gazeTracker = new GazeLockHelper.GazeLockTracker();
    private int witnessComfortTicks = 0;
    private boolean prevPlayerSneak = false;
    private int crouchNods = 0;
    private boolean calmed = false;

    public OutlineEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

        Player nearest = this.level().getNearestPlayer(this, 68.0);
        if (!(nearest instanceof ServerPlayer sp)) {
            gazeTracker.decayOthers(null);
            return;
        }

        // Face player gently unless kneeling
        if (getAnimState() != STATE_KNEEL_WEEP) {
            this.getLookControl().setLookAt(sp, 30.0F, 30.0F);
        }

        // Event #100 The Last Witness: standing peacefully beside kneeling OUTLINE for 15s pauses Corruption & opens Phase 5
        if (getAnimState() == STATE_KNEEL_WEEP) {
            if (this.distanceTo(sp) < 6.0) {
                witnessComfortTicks++;
                if (witnessComfortTicks == 100) {
                    StillHereNetworking.sendViewport(sp, "you stayed...", 0xE6E6EA, 0, 80, 0.3f);
                }
                if (witnessComfortTicks == 300) {
                    StillHereSavedData data = StillHereSavedData.get(sp.server);
                    data.setCorruptionPausedByWitness(true);
                    StillHereNetworking.syncState(sp, data);
                    StillHereNetworking.sendViewport(sp, "the rain feels warmer when someone stands beside you.", 0xFFF2D6, 0, 120, 0.0f);
                    StillHereNetworking.sendClientUi(sp, "CLOSURE_CREDITS", "", 0);
                }
            }
            return;
        }

        // Empathetic crouch-nod recognition: crouching twice while facing OUTLINE calms it!
        Vec3 look = sp.getLookAngle().normalize();
        Vec3 toMe = this.getEyePosition().subtract(sp.getEyePosition()).normalize();
        double dot = look.dot(toMe);
        if (!calmed && dot > 0.82 && this.distanceTo(sp) < 20.0) {
            boolean sneaking = sp.isShiftKeyDown();
            if (sneaking && !prevPlayerSneak) {
                crouchNods++;
                if (crouchNods >= 2) {
                    calmed = true;
                    setAnimState(STATE_NOD);
                    StillHereSavedData data = StillHereSavedData.get(sp.server);
                    TensionEngine.triggerEmpathyReward(sp, data, this.blockPosition(), "Crouched quietly and nodded back to OUTLINE.");
                    StillHereNetworking.sendViewport(sp, "...it nodded back.", 0xE8EEF2, 3, 85, 0.0f);
                    sl.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.6, this.getZ(), 10, 0.3, 0.5, 0.3, 0.01);
                    setLifetimeTicks(40);
                    return;
                }
            }
            prevPlayerSneak = sneaking;
        }
        if (calmed) return;

        // v1.5.0 Strict 1.5s (30-tick) direct gaze lock + partial-body peeking/ducking
        gazeTracker.decayOthers(sp.getUUID());
        boolean locked = gazeTracker.updateAndCheckTriggered(sl, this, sp, 56.0, true);
        int curLock = gazeTracker.getLockTicks(sp.getUUID());

        if (curLock >= 10 && getAnimState() == STATE_IDLE) {
            setAnimState(STATE_HEAD_TILT);
        }

        if (!locked && tickPeekCoverDuck(sl, sp, curLock)) {
            return;
        }

        if (locked) {
            if (this.distanceTo(sp) < 16.0) {
                setAnimState(STATE_LUNGE);
                StillHereSavedData data = StillHereSavedData.get(sp.server);
                StillHereNetworking.syncStateWithTransient(sp, data, 0, 1, 0.85f, 12, false, 0, 0, 0, false);
                SoundDirector.playSnapBoom(sp);
                this.discard();
            } else {
                // At longer distance, silently melt back behind cover/ash when stared down for 1.5s
                if (hasPeekCover()) {
                    beginDuckBehindCover();
                } else {
                    sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.1, this.getZ(), 16, 0.3, 0.8, 0.3, 0.015);
                    this.discard();
                }
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            return switch (getAnimState()) {
                case STATE_HEAD_TILT -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("head_tilt_15"));
                case STATE_NOD -> state.setAndContinue(RawAnimation.begin().thenPlay("nod"));
                case STATE_LUNGE -> state.setAndContinue(RawAnimation.begin().thenPlay("peripheral_lunge"));
                case STATE_KNEEL_WEEP -> state.setAndContinue(RawAnimation.begin().thenLoop("kneel_weep"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("idle"));
            };
        }));
    }
}
