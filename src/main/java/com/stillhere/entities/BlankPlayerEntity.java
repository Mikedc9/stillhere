package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.SliceHooks;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * BLANK_PLAYER: Degraded Beta-era monochrome player rig with sunken black eyes & glitch-tear planes.
 * Centerpiece of Event #87 (Whiteout).
 * States: 0=stand_still, 1=head_tilt_40_snap, 2=glitch_jitter, 3=sprint_chase, 4=grab_camera.
 */
public class BlankPlayerEntity extends AbstractStillHereEntity {
    public static final int STATE_STAND = 0;
    public static final int STATE_HEAD_SNAP = 1;
    public static final int STATE_JITTER = 2;
    public static final int STATE_CHASE = 3;
    public static final int STATE_GRAB = 4;

    private boolean whiteoutChaser = false;
    private int chaseTimer = 0;

    public BlankPlayerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public void setWhiteoutChaser(boolean chaser) {
        this.whiteoutChaser = chaser;
        this.chaseTimer = 0;
        this.setAnimState(STATE_STAND);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        Player nearest = this.level().getNearestPlayer(this, 64.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        this.getLookControl().setLookAt(sp, 60.0F, 60.0F);
        chaseTimer++;

        if (!whiteoutChaser) {
            if (chaseTimer == 30) setAnimState(STATE_HEAD_SNAP);
            if (chaseTimer == 55) setAnimState(STATE_JITTER);
            return;
        }

        // Event #87 Whiteout choreography
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        if (chaseTimer == 35) {
            setAnimState(STATE_HEAD_SNAP);
            sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_GLITCH_STATIC.get(), SoundSource.HOSTILE, 1.0f, 0.85f);
            StillHereNetworking.sendViewport(sp, "DON'T RUN", 0xFFFFFF, 0, 45, 3.0f);
        } else if (chaseTimer == 65) {
            setAnimState(STATE_JITTER);
            StillHereNetworking.sendViewport(sp, "YOU KNOW WHO THIS IS", 0xFFE5E5, 1, 50, 3.5f);
        } else if (chaseTimer >= 85) {
            setAnimState(STATE_CHASE);
            // Sprint faster than player leaving black void tears
            Vec3 dir = sp.position().subtract(this.position());
            double dist = dir.length();
            if (dist > 0.1) {
                Vec3 step = dir.normalize().scale(0.36); // Faster than sprint (0.28)
                this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
                this.setPos(this.getX() + step.x, this.getY(), this.getZ() + step.z);
            }
            if (this.level() instanceof ServerLevel sl && chaseTimer % 2 == 0) {
                sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 5, 0.3, 0.6, 0.3, 0.01);
            }
            if (chaseTimer == 115) {
                StillHereNetworking.sendViewport(sp, "IT WAS YOUR TURN TO STAY", 0xFF3A3A, 0, 55, 5.0f);
                // Lock player movement completely + escalate Veil screen tear/RGB split
                StillHereNetworking.syncStateWithTransient(sp, data, 100, 3, 1.0f, 100, false, 0, 0, 0, false);
            }
            if (chaseTimer == 150) {
                StillHereNetworking.sendViewport(sp, "WHY DID YOU LEAVE US IN THE DARK", 0xFFFFFF, 0, 45, 7.0f);
                StillHereNetworking.syncStateWithTransient(sp, data, 60, 2, 1.0f, 35, false, 0, 0, 0, false);
            }
            // Hitbox touch -> thunderous static clap -> conditional lethality if provoked/ran, else snap-back!
            if (dist < 2.2 || chaseTimer > 210) {
                setAnimState(STATE_GRAB);
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_SNAP_BOOM.get(), SoundSource.HOSTILE, 1.2f, 0.7f);
                boolean ranOrProvoked = sp.isSprinting() || data.getEntityAttackCount() > 0;
                boolean killed = false;
                if (ranOrProvoked) {
                    killed = com.stillhere.core.LethalityEngine.resolveCatch(
                            sp,
                            com.stillhere.core.LethalityEngine.WORE_FACE,
                            data.getEntityAttackCount() > 0,
                            sp.isSprinting(),
                            "YOU RAN WHEN IT TOLD YOU TO STAY."
                    );
                }
                if (!killed) {
                    SliceHooks.whiteoutHandler.apply(sp, false);
                }
                this.discard();
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state -> {
            return switch (getAnimState()) {
                case STATE_HEAD_SNAP -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("head_tilt_40_snap"));
                case STATE_JITTER -> state.setAndContinue(RawAnimation.begin().thenLoop("glitch_jitter"));
                case STATE_CHASE -> state.setAndContinue(RawAnimation.begin().thenLoop("sprint_chase"));
                case STATE_GRAB -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("grab_camera"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("stand_still"));
            };
        }));
    }
}
