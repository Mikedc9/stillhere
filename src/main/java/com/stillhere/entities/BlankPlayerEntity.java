package com.stillhere.entities;

import com.stillhere.audio.SoundDirector;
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
 * BLANK_PLAYER: Degraded Beta-era monochrome Steve-skinned entity with sunken black eyes & glitch-tear planes.
 * Modes:
 * 1. Event #87 (Whiteout) chaser (`whiteoutChaser = true`): extended ~18s buildup -> accelerating sprint chase.
 * 2. v1.5.0 Distant Overworld Stalker (`distantOverworldStalker = true`):
 *    - Spawns 40-68 blocks away on solid dry ground, tree edges, hilltops, or plains.
 *    - Stands completely motionless facing the player with eerie head tilt (`head_tilt_40_snap`).
 *    - 5-Second Vanish Rule: the moment the player actively looks directly at it, starts a 100-tick (5s) countdown
 *      (motionless tilted stare + subtle brief glitch twitch/hum, zero chase, zero damage), then vanishes cleanly.
 *    - Also vanishes cleanly if ignored for ~18s or if the player approaches within 14 blocks.
 */
public class BlankPlayerEntity extends AbstractStillHereEntity {
    public static final int STATE_STAND = 0;
    public static final int STATE_HEAD_SNAP = 1;
    public static final int STATE_JITTER = 2;
    public static final int STATE_CHASE = 3;
    public static final int STATE_GRAB = 4;

    private static final int LOOKED_VANISH_TICKS = 100; // Exact 5 seconds (100 ticks)
    private static final int UNSEEN_MAX_TICKS = 360;    // ~18 seconds if player never looks at it
    private static final double TOO_CLOSE_VANISH_DIST = 14.0;

    private boolean whiteoutChaser = false;
    private boolean distantOverworldStalker = false;
    private int stalkerAgeTicks = 0;
    private boolean lookedAtTriggered = false;
    private int lookedCountdownTicks = -1;

    private int chaseTimer = 0;
    private int chaseStartTick = 360; // ~18s exploration & sighting buildup before chase starts
    private boolean chaseStarted = false;

    public BlankPlayerEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public void setWhiteoutChaser(boolean chaser) {
        this.whiteoutChaser = chaser;
        if (chaser) this.distantOverworldStalker = false;
        this.chaseTimer = 0;
        this.chaseStartTick = 360;
        this.chaseStarted = false;
        this.setAnimState(STATE_STAND);
    }

    public void setDistantOverworldStalker(boolean stalker) {
        this.distantOverworldStalker = stalker;
        if (stalker) {
            this.whiteoutChaser = false;
            this.stalkerAgeTicks = 0;
            this.lookedAtTriggered = false;
            this.lookedCountdownTicks = -1;
            this.setAnimState(STATE_HEAD_SNAP);
        }
    }

    public boolean isDistantOverworldStalker() {
        return this.distantOverworldStalker;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return distantOverworldStalker && dist > 120.0 * 120.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

        // Mode 2: v1.5.0 Distant Overworld Stalking (40-68b away, tilted head, 5s vanish after direct look)
        if (distantOverworldStalker) {
            tickDistantOverworldStalker(sl);
            return;
        }

        Player nearest = this.level().getNearestPlayer(this, 180.0);
        if (!(nearest instanceof ServerPlayer sp)) return;

        this.getLookControl().setLookAt(sp, 60.0F, 60.0F);
        chaseTimer++;

        if (!whiteoutChaser) {
            if (chaseTimer == 30) setAnimState(STATE_HEAD_SNAP);
            if (chaseTimer == 55) setAnimState(STATE_JITTER);
            return;
        }

        // Mode 1: Event #87 Whiteout extended choreography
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

        double speed = Math.min(0.35, 0.272 + (chaseElapsed / 700.0) * 0.075);
        if (dist > 0.1) {
            Vec3 step = dir.normalize().scale(speed);
            this.setDeltaMovement(step.x, this.getDeltaMovement().y, step.z);
            this.setPos(this.getX() + step.x, this.getY(), this.getZ() + step.z);
        }
        if (chaseTimer % 2 == 0) {
            sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 5, 0.3, 0.6, 0.3, 0.01);
        }
        if (chaseElapsed == 200) {
            StillHereNetworking.sendViewport(sp, "IT WAS YOUR TURN TO STAY", 0xFF3A3A, 0, 75, 4.5f);
            StillHereNetworking.syncStateWithTransient(sp, data, 0, 1, 0.75f, 45, false, 0, 0, 0, false);
        } else if (chaseElapsed == 440) {
            StillHereNetworking.sendViewport(sp, "WHY DID YOU LEAVE US IN THE DARK", 0xFFFFFF, 0, 80, 6.0f);
            StillHereNetworking.syncStateWithTransient(sp, data, 0, 3, 0.9f, 55, false, 0, 0, 0, false);
        } else if (chaseElapsed == 640) {
            StillHereNetworking.syncStateWithTransient(sp, data, 45, 3, 1.0f, 65, false, 0, 0, 0, false);
        }

        if (dist < 2.2 || chaseTimer >= 1500) {
            setAnimState(STATE_GRAB);
            SoundDirector.playJumpscareSignature(sp, "blank_player");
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

    private void tickDistantOverworldStalker(ServerLevel sl) {
        // Stand completely motionless
        this.getNavigation().stop();
        Vec3 vel = this.getDeltaMovement();
        this.setDeltaMovement(0.0, Math.min(0.0, vel.y), 0.0);

        ServerPlayer nearest = null;
        double bestDistSq = 96.0 * 96.0;
        for (ServerPlayer sp : sl.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            double dSq = sp.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                nearest = sp;
            }
        }

        if (nearest == null) {
            vanishSilently(sl);
            return;
        }

        double dist = Math.sqrt(bestDistSq);
        // Face the player with eerie tilted head stare
        Vec3 toPlayer = nearest.position().subtract(this.position());
        float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.setYBodyRot(yaw);
        this.setYHeadRot(yaw);
        this.getLookControl().setLookAt(nearest, 45.0F, 45.0F);

        // Cleanly vanish if player closes within 14 blocks so it never lingers awkwardly
        if (dist < TOO_CLOSE_VANISH_DIST) {
            vanishSilently(sl);
            return;
        }

        // 5-Second Vanish Rule: starts the moment player actively looks at BLANK_PLAYER (direct LOS gaze)
        if (!lookedAtTriggered) {
            stalkerAgeTicks++;
            setAnimState(STATE_HEAD_SNAP);

            if (GazeLockHelper.isDirectlyAimedAt(nearest, this, 84.0)) {
                lookedAtTriggered = true;
                lookedCountdownTicks = LOOKED_VANISH_TICKS; // 100 ticks = 5.0 seconds
                // Faint distant static hum — no chase, no damage
                sl.playSound(null, nearest.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.AMBIENT, 0.28f, 0.78f);
                return;
            }

            // Never looked at for ~18s -> cleanly despawn
            if (stalkerAgeTicks >= UNSEEN_MAX_TICKS) {
                vanishSilently(sl);
            }
            return;
        }

        // Counting down 5 seconds since first looked at: keep staring silently with tilted head
        lookedCountdownTicks--;
        if (lookedCountdownTicks <= 52 && lookedCountdownTicks >= 45) {
            // Brief subtle glitch twitch halfway through the 5-second stare
            setAnimState(STATE_JITTER);
        } else {
            setAnimState(STATE_HEAD_SNAP);
        }

        if (lookedCountdownTicks <= 0) {
            vanishSilently(sl);
        }
    }

    private void vanishSilently(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.1, this.getZ(), 18, 0.32, 0.85, 0.32, 0.015);
        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 0.9, this.getZ(), 10, 0.28, 0.7, 0.28, 0.01);
        this.discard();
    }

    @Override
    protected void onPlayerStruck(ServerPlayer player) {
        if (distantOverworldStalker && this.level() instanceof ServerLevel sl) {
            vanishSilently(sl);
            return;
        }
        super.onPlayerStruck(player);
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
