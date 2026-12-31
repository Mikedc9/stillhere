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
    private int chaseStartTick = 360; // ~18s exploration & sighting buildup before chase starts
    private boolean chaseStarted = false;

    public BlankPlayerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public void setWhiteoutChaser(boolean chaser) {
        this.whiteoutChaser = chaser;
        this.chaseTimer = 0;
        this.chaseStartTick = 360;
        this.chaseStarted = false;
        this.setAnimState(STATE_STAND);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) return;

        Player nearest = this.level().getNearestPlayer(this, 180.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        this.getLookControl().setLookAt(sp, 60.0F, 60.0F);
        chaseTimer++;

        if (!whiteoutChaser) {
            if (chaseTimer == 30) setAnimState(STATE_HEAD_SNAP);
            if (chaseTimer == 55) setAnimState(STATE_JITTER);
            return;
        }

        // Event #87 Whiteout v1.4.0 extended choreography:
        // ~18s buildup (0..360 ticks) -> ~30-35s escalating chase (360..1080 ticks) -> max 75s cap (1500 ticks)
        StillHereSavedData data = StillHereSavedData.get(sp.server);
        Vec3 dir = sp.position().subtract(this.position());
        double dist = dir.length();

        if (!chaseStarted) {
            if (chaseTimer == 60) {
                StillHereNetworking.sendFakeSubtitle(sp, "Something stands still past the cobalt creek", 0, 0, 1, 90);
            } else if (chaseTimer == 150) {
                setAnimState(STATE_HEAD_SNAP);
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_GLITCH_STATIC.get(), SoundSource.HOSTILE, 0.9f, 0.85f);
                StillHereNetworking.sendViewport(sp, "DON'T RUN", 0xFFFFFF, 0, 75, 2.5f);
            } else if (chaseTimer == 260) {
                setAnimState(STATE_JITTER);
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_HEAVY_BREATH.get(), SoundSource.HOSTILE, 0.85f, 0.78f);
                StillHereNetworking.sendViewport(sp, "YOU KNOW WHO THIS IS", 0xFFE5E5, 1, 80, 3.2f);
            } else if (chaseTimer == 340) {
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.0f, 0.88f);
            }

            // Start chase at ~18s (360 ticks), or earlier (after 10s) if player walks right up within 8 blocks
            if (chaseTimer >= chaseStartTick || (chaseTimer >= 200 && dist < 8.5)) {
                chaseStarted = true;
                chaseStartTick = chaseTimer;
                setAnimState(STATE_CHASE);
                sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_GLITCH_STATIC.get(), SoundSource.HOSTILE, 1.15f, 0.8f);
                StillHereNetworking.sendViewport(sp, "IT'S MOVING", 0xFFBBBB, 0, 65, 4.0f);
            }
            return;
        }

        int chaseElapsed = chaseTimer - chaseStartTick;
        setAnimState(STATE_CHASE);

        // Escalating pursuit speed: starts close to sprint (0.275) for a real 25-35s chase, then accelerates to 0.345!
        double speed = Math.min(0.35, 0.272 + (chaseElapsed / 700.0) * 0.075);
        if (dist > 0.1) {
            Vec3 step = dir.normalize().scale(speed);
            this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
            this.setPos(this.getX() + step.x, this.getY(), this.getZ() + step.z);
        }
        if (this.level() instanceof ServerLevel sl && chaseTimer % 2 == 0) {
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 5, 0.3, 0.6, 0.3, 0.01);
        }
        if (chaseElapsed == 200) {
            StillHereNetworking.sendViewport(sp, "IT WAS YOUR TURN TO STAY", 0xFF3A3A, 0, 75, 4.5f);
            StillHereNetworking.syncStateWithTransient(sp, data, 0, 1, 0.75f, 45, false, 0, 0, 0, false);
        } else if (chaseElapsed == 440) {
            StillHereNetworking.sendViewport(sp, "WHY DID YOU LEAVE US IN THE DARK", 0xFFFFFF, 0, 80, 6.0f);
            StillHereNetworking.syncStateWithTransient(sp, data, 0, 3, 0.9f, 55, false, 0, 0, 0, false);
        } else if (chaseElapsed == 640) {
            // Brief late-chase freeze & heavy glitch tear as it catches up (~50s total)
            StillHereNetworking.syncStateWithTransient(sp, data, 45, 3, 1.0f, 65, false, 0, 0, 0, false);
        }

        // Hitbox touch OR max cap (~75s = 1500 ticks) -> jumpscare finale + conditional lethality or snap-back
        if (dist < 2.2 || chaseTimer >= 1500) {
            setAnimState(STATE_GRAB);
            sp.level().playSound(null, sp.blockPosition(), ModSounds.SFX_SNAP_BOOM.get(), SoundSource.HOSTILE, 1.25f, 0.7f);
            StillHereNetworking.sendClientUi(sp, "ENTITY_JUMPSCARE", "blank_player", 18);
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
