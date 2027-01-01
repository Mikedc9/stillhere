package com.stillhere.entities;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import com.stillhere.world.SafePlacementHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.UUID;

/**
 * Entity #7: SEEN — Fast Look-Triggered Chaser (NON-LETHAL, Corruption-Scaled Damage).
 * v1.5.0 upgrades:
 * - Natural spawns pushed back to 32-64 blocks in open Overworld (18-32 blocks in caves/corridors),
 *   strictly out-of-FOV on solid dry ground with 2+ headroom.
 * - Strict 1.5-second (30-tick) direct gaze lock (dot >= 0.965 + ClipContext.Block.VISUAL + 3-tick grace)
 *   with escalating dread feedback before snapping into its ultra-fast chase.
 * - Supports partial-body peeking & smooth ducking back behind cover if glanced at without completing the 1.5s lock.
 * - Remastered loud, terrifying SEEN jumpscare audio signature on catch.
 */
public class SeenEntity extends AbstractStillHereEntity {
    public static final int STATE_IDLE = 0;
    public static final int STATE_AGGRO = 1;
    public static final int STATE_CHASE = 2;
    public static final int STATE_JUMPSCARE = 3;

    private final GazeLockHelper.GazeLockTracker gazeTracker = new GazeLockHelper.GazeLockTracker();
    private UUID targetUuid = null;
    private int aggroDelayTicks = 0;
    private int chaseTicks = 0;
    private int ticksUnseen = 0;

    public SeenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createSeenAttributes() {
        return AbstractStillHereEntity.createBaseAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.52)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.STEP_HEIGHT, 1.25);
    }

    /** Natural Overworld dry-ground spawn predicate with distant radius & out-of-FOV checks. */
    public static boolean canSpawnSeen(EntityType<SeenEntity> type, ServerLevelAccessor level,
                                       MobSpawnType reason, BlockPos pos, RandomSource rng) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) return false;
        if (StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return false;
        if (!level.getBlockState(pos.below()).blocksMotion() || !level.getBlockState(pos.below()).getFluidState().isEmpty()) {
            return false;
        }
        if (!level.getBlockState(pos).getFluidState().isEmpty() || !level.getBlockState(pos.above()).getFluidState().isEmpty()) {
            return false;
        }
        if (level.getBlockState(pos).blocksMotion() || level.getBlockState(pos.above()).blocksMotion()) {
            return false;
        }

        // Enforce distant spawn radii: 32-64 blocks in open sky, 18-32 blocks inside caves/corridors
        ServerLevel sl = level.getLevel();
        Player nearest = sl.getNearestPlayer(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 96.0, false);
        if (nearest != null) {
            double dist = Math.sqrt(nearest.distanceToSqr(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
            boolean openSky = level.canSeeSky(pos);
            double minD = openSky ? 32.0 : 18.0;
            double maxD = openSky ? 64.0 : 32.0;
            if (dist < minD || dist > maxD) return false;
            if (!SafePlacementHelper.isOutOfPlayerFov(sl, pos, 0.52)) return false;
        }

        long tod = sl.getDayTime() % 24000L;
        boolean darkOrStorm = tod >= 11500L || !level.canSeeSky(pos) || sl.isRaining();
        if (!darkOrStorm && rng.nextFloat() > 0.08f) return false;
        // v1.6.0: Combined with lowered biome modifier weight (14 -> 4), SEEN spawns ~4x less often overall
        if (rng.nextFloat() > 0.85f) return false;

        // Regional cap: at most 1 SEEN within 128 blocks
        AABB area = new AABB(pos).inflate(128.0);
        return level.getEntitiesOfClass(SeenEntity.class, area).isEmpty();
    }

    public static float computeSeenDamage(float corruptionPercent) {
        float base = StillHereConfig.COMMON.seenBaseDamage.get().floatValue();
        float bonus = StillHereConfig.COMMON.seenMaxCorruptionBonusDamage.get().floatValue();
        return com.stillhere.core.EntityDamageRules.computeSeenRawDamage(corruptionPercent, base, bonus);
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return dist > 112.0 * 112.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

        // 1. Active extremely fast look-triggered chase
        if (targetUuid != null) {
            Player raw = sl.getPlayerByUUID(targetUuid);
            if (!(raw instanceof ServerPlayer target) || !target.isAlive() || target.isSpectator()
                    || target.serverLevel() != sl || this.distanceTo(target) > 96.0) {
                dissolveQuietly(sl);
                return;
            }

            this.getLookControl().setLookAt(target, 90.0F, 90.0F);
            chaseTicks++;

            if (aggroDelayTicks > 0) {
                aggroDelayTicks--;
                this.setAnimState(STATE_AGGRO);
                if (aggroDelayTicks == 0) {
                    this.setAnimState(STATE_CHASE);
                }
                return;
            }

            this.setAnimState(STATE_CHASE);
            this.getNavigation().moveTo(target, 1.45);
            Vec3 delta = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(delta.x, 0.0, delta.z);
            double hDist = horiz.length();
            if (hDist > 0.15) {
                Vec3 dir = horiz.normalize();
                double chaseSpeed = 0.43;
                double vy = this.getDeltaMovement().y;
                if ((this.horizontalCollision || (delta.y > 0.7 && hDist < 4.5)) && this.onGround()) {
                    vy = 0.50;
                }
                this.setDeltaMovement(dir.x * chaseSpeed, vy, dir.z * chaseSpeed);
                float yaw = (float) (Math.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90.0F;
                this.setYRot(yaw);
                this.setYBodyRot(yaw);
                this.setYHeadRot(yaw);

                if (chaseTicks % 4 == 0) {
                    BlockPos frontPos = BlockPos.containing(this.getX() + dir.x * 1.15, this.getY() + 0.8, this.getZ() + dir.z * 1.15);
                    tryOpenBlockingDoor(sl, frontPos, target);
                    tryOpenBlockingDoor(sl, frontPos.above(), target);
                }
            }

            if (chaseTicks % 3 == 0) {
                sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.1, this.getZ(), 4, 0.25, 0.5, 0.25, 0.02);
            }
            if (chaseTicks % 9 == 0) {
                sl.playSound(null, this.blockPosition(), ModSounds.SFX_SPRINT_STEPS.get(), SoundSource.HOSTILE, 0.95f, 1.12f);
            }

            if (this.distanceTo(target) < 2.35) {
                executeCatch(sl, target);
                return;
            }
            if (chaseTicks >= 500) {
                dissolveQuietly(sl);
            }
            return;
        }

        // 2. Idle / Stalking state: strict 1.5s (30-tick) direct gaze lock
        this.setAnimState(STATE_IDLE);
        ServerPlayer nearest = null;
        double bestDistSq = 68.0 * 68.0;
        for (ServerPlayer sp : sl.players()) {
            if (!sp.isAlive() || sp.isSpectator()) continue;
            double dSq = sp.distanceToSqr(this);
            if (dSq < bestDistSq) {
                bestDistSq = dSq;
                nearest = sp;
            }
        }

        if (nearest != null) {
            this.getLookControl().setLookAt(nearest, 35.0F, 35.0F);
            gazeTracker.decayOthers(nearest.getUUID());
            boolean locked = gazeTracker.updateAndCheckTriggered(sl, this, nearest, 64.0, true);
            int curLock = gazeTracker.getLockTicks(nearest.getUUID());

            // Partial-body peeking & smooth ducking back behind cover if glanced at without completing lock
            if (!locked && tickPeekCoverDuck(sl, nearest, curLock)) {
                return;
            }

            if (locked) {
                StillHereSavedData data = StillHereSavedData.get(sl.getServer());
                long now = sl.getGameTime();
                if (now >= data.getProfile(nearest).getSeenCooldownUntilTick()) {
                    this.targetUuid = nearest.getUUID();
                    this.aggroDelayTicks = 5;
                    this.chaseTicks = 0;
                    this.ticksUnseen = 0;
                    this.setAnimState(STATE_AGGRO);
                    sl.playSound(null, nearest.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.3f, 1.18f);
                    sl.playSound(null, this.blockPosition(), ModSounds.SFX_NECK_SNAP.get(), SoundSource.HOSTILE, 1.25f, 0.88f);
                    StillHereNetworking.sendClientUi(nearest, "CAMERA_PUNCH", "seen", 8);
                    StillHereNetworking.sendViewport(nearest, "IT SAW YOU LOOK.", 0xFF4444, 0, 50, 4.5f);
                    return;
                }
            }
        } else {
            gazeTracker.decayOthers(null);
        }

        // 3. Disappear silently if NOT looked at (paused while actively locking gaze!)
        if (!gazeTracker.isAnyPlayerLocking()) {
            ticksUnseen++;
        }
        int maxUnseen = StillHereConfig.COMMON.seenUnseenDespawnTicks.get();
        if (ticksUnseen >= maxUnseen) {
            dissolveQuietly(sl);
        }
    }

    private void executeCatch(ServerLevel sl, ServerPlayer target) {
        this.setAnimState(STATE_JUMPSCARE);
        StillHereSavedData data = StillHereSavedData.get(sl.getServer());
        var prof = data.getProfile(target);

        // 1. Brutal full-screen SEEN entity-face jumpscare + remastered terrifying SEEN audio signature!
        StillHereNetworking.sendClientUi(target, "ENTITY_JUMPSCARE", "seen", 16);
        StillHereNetworking.syncStateWithTransient(target, data, 12, 1, 1.0f, 26, false, 0, 0, 0, false);
        SoundDirector.playJumpscareSignature(target, "seen");

        // 2. Corruption-scaled damage (2..16 HP), HARD-CLAMPED so SEEN NEVER KILLS THE PLAYER (>= 1.0F HP)!
        float rawDmg = computeSeenDamage((float) data.getCorruption());
        if (!target.isCreative() && !target.isInvulnerable()) {
            float curHp = target.getHealth();
            float nonLethalApplied = com.stillhere.core.EntityDamageRules.clampSeenNonLethal(rawDmg, curHp);
            if (nonLethalApplied > 0.0F) {
                target.hurt(LethalityEngine.createDamageSource(sl, LethalityEngine.SEEN_CATCH), nonLethalApplied);
            } else {
                target.hurtMarked = true;
            }
            if (target.isAlive() && target.getHealth() < 1.0F) {
                target.setHealth(1.0F);
            }
        }

        // 3. Disorienting recovery effects, personal cooldown, ash/static burst & immediate vanish
        target.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 75, 0, false, false));
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, false, false));
        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.2, this.getZ(), 28, 0.45, 0.9, 0.45, 0.04);
        sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.0, this.getZ(), 32, 0.6, 0.9, 0.6, 0.03);

        prof.setSeenCooldownUntilTick(sl.getGameTime() + 20L * 15L);
        data.addTerror(14.0);
        data.setDirty();
        StillHereNetworking.syncState(target, data);
        this.discard();
    }

    private void tryOpenBlockingDoor(ServerLevel sl, BlockPos pos, ServerPlayer target) {
        BlockState st = sl.getBlockState(pos);
        if (st.getBlock() instanceof DoorBlock door && !st.getValue(DoorBlock.OPEN)) {
            door.setOpen(this, sl, st, pos, true);
            sl.playSound(null, pos, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), SoundSource.HOSTILE, 1.15f, 0.85f);
            StillHereNetworking.sendFakeSubtitle(target, "Door violently forced open behind you", 0, 0, -1, 40);
        }
    }

    private void dissolveQuietly(ServerLevel sl) {
        sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.1, this.getZ(), 20, 0.35, 0.85, 0.35, 0.015);
        sl.playSound(null, this.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.AMBIENT, 0.35f, 1.15f);
        this.discard();
    }

    @Override
    protected void onPlayerStruck(ServerPlayer player) {
        if (targetUuid == null) {
            targetUuid = player.getUUID();
            aggroDelayTicks = 2;
            setAnimState(STATE_AGGRO);
            player.serverLevel().playSound(null, this.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.25f, 1.1f);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state -> switch (getAnimState()) {
            case STATE_AGGRO -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("aggro_snap"));
            case STATE_CHASE -> state.setAndContinue(RawAnimation.begin().thenLoop("sprint_chase_fast"));
            case STATE_JUMPSCARE -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("jumpscare_lunge"));
            default -> state.setAndContinue(RawAnimation.begin().thenLoop("idle_stare"));
        }));
    }
}
