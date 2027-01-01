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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Entity #8: UNSEEN — Direct No-Chase Jumpscare Stalker with EXACT Per-UUID Escalating Damage.
 * v1.5.0 upgrades:
 * - Natural spawns pushed back to 32-64 blocks in open Overworld (18-32 blocks in caves/corridors),
 *   strictly out-of-FOV on solid dry ground with 2+ headroom.
 * - Strict 1.5-second (30-tick) direct gaze lock (dot >= 0.965 + ClipContext.Block.VISUAL + 3-tick grace)
 *   with escalating dread feedback before slamming its full-screen jumpscare.
 * - Supports partial-body cover peeking & smooth ducking if glanced at without completing the 1.5s lock.
 * - Remastered loud, horrifying UNSEEN jumpscare audio signature.
 */
public class UnseenEntity extends AbstractStillHereEntity {
    public static final int STATE_LURK = 0;
    public static final int STATE_SNAP = 1;
    public static final int STATE_JUMPSCARE = 2;

    private final GazeLockHelper.GazeLockTracker gazeTracker = new GazeLockHelper.GazeLockTracker();
    private int ticksUnseen = 0;
    private boolean triggered = false;

    public UnseenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createUnseenAttributes() {
        return AbstractStillHereEntity.createBaseAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    /** EXACT per-encounter escalating HP damage table (1 heart = 2 HP). */
    public static float computeUnseenDamage(int encounterCount) {
        return com.stillhere.core.EntityDamageRules.computeUnseenDamage(encounterCount);
    }

    /** Natural Overworld dry-ground spawn predicate with distant radius & out-of-FOV checks. */
    public static boolean canSpawnUnseen(EntityType<UnseenEntity> type, ServerLevelAccessor level,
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
        if (!darkOrStorm && rng.nextFloat() > 0.07f) return false;
        // v1.6.0: Combined with lowered biome modifier weight (12 -> 3), UNSEEN spawns ~4x less often overall
        if (rng.nextFloat() > 0.85f) return false;

        // Regional cap: at most 1 UNSEEN within 128 blocks
        AABB area = new AABB(pos).inflate(128.0);
        return level.getEntitiesOfClass(UnseenEntity.class, area).isEmpty();
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return dist > 112.0 * 112.0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl) || triggered) return;

        // STRICT NO-CHASE RULE: never move horizontally or pursue (except smooth cover-duck slide)!
        this.getNavigation().stop();
        Vec3 curVel = this.getDeltaMovement();
        this.setDeltaMovement(0.0, curVel.y, 0.0);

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
            double dist = Math.sqrt(bestDistSq);
            Vec3 toPlayer = nearest.position().subtract(this.position());
            float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);

            gazeTracker.decayOthers(nearest.getUUID());
            boolean lockedDirectly = gazeTracker.updateAndCheckTriggered(sl, this, nearest, 56.0, true);
            int curLock = gazeTracker.getLockTicks(nearest.getUUID());

            // Subtle head snap anticipation during late gaze lock
            if (curLock >= 18) {
                this.setAnimState(STATE_SNAP);
            } else {
                this.setAnimState(STATE_LURK);
            }

            if (!lockedDirectly && tickPeekCoverDuck(sl, nearest, curLock)) {
                return;
            }

            boolean walkedIntoIt = dist < 3.0 && GazeLockHelper.hasClearVisualLine(nearest, nearest.getEyePosition(), this.getEyePosition());
            if (lockedDirectly || walkedIntoIt) {
                executeDirectJumpscare(sl, nearest);
                return;
            }
        } else {
            gazeTracker.decayOthers(null);
            this.setAnimState(STATE_LURK);
        }

        if (!gazeTracker.isAnyPlayerLocking()) {
            ticksUnseen++;
        }
        int maxUnseen = StillHereConfig.COMMON.unseenUnseenDespawnTicks.get();
        if (ticksUnseen >= maxUnseen) {
            sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.2, this.getZ(), 18, 0.35, 0.9, 0.35, 0.015);
            sl.playSound(null, this.blockPosition(), ModSounds.SFX_WOOD_KNOCK.get(), SoundSource.AMBIENT, 0.30f, 0.58f);
            this.discard();
        }
    }

    private void executeDirectJumpscare(ServerLevel sl, ServerPlayer player) {
        this.triggered = true;
        this.setAnimState(STATE_JUMPSCARE);

        StillHereSavedData data = StillHereSavedData.get(sl.getServer());
        var prof = data.getProfile(player);
        int encounterNum = prof.incrementUnseenEncounterCount();
        data.setDirty();

        // 1. Terrifying full-screen UNSEEN jumpscare + remastered horrifying UNSEEN audio signature!
        StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", "unseen", 17);
        StillHereNetworking.syncStateWithTransient(player, data, 10, 2, 1.0f, 22, false, 0, 0, 0, false);
        SoundDirector.playJumpscareSignature(player, "unseen");

        // 2. EXACT Per-UUID Escalating Direct HP Damage: 1st=0, 2nd=4, 3rd=7, 4th=10, 5th+=13 HP
        float exactDmg = computeUnseenDamage(encounterNum);
        if (exactDmg > 0.0F && !player.isCreative() && !player.isInvulnerable()) {
            boolean allowLethal = StillHereConfig.COMMON.allowLethalEvents.get()
                    && data.getLethalOverrideMode() != -1
                    && StillHereConfig.pace() != StillHereConfig.PacePreset.MUSEUM_PEACEFUL;
            float preHp = player.getHealth();
            float applied = allowLethal ? exactDmg : Math.max(0.0F, Math.min(exactDmg, preHp - 1.0F));
            boolean lethalHit = allowLethal && preHp <= applied;
            if (lethalHit) {
                LethalityEngine.markPendingModDeath(player);
            }
            if (applied > 0.0F) {
                player.hurt(LethalityEngine.createDamageSource(sl, LethalityEngine.UNSEEN_STARE), applied);
                if (lethalHit && player.isAlive()) {
                    LethalityEngine.clearPendingModDeath(player);
                }
            }
            if (!allowLethal && player.isAlive() && player.getHealth() < 1.0F) {
                player.setHealth(1.0F);
            }
        }

        if (player.isAlive()) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false));
        }

        data.addTerror(16.0);
        StillHereNetworking.syncState(player, data);

        sl.sendParticles(ParticleTypes.WHITE_ASH, this.getX(), this.getY() + 1.2, this.getZ(), 32, 0.5, 1.0, 0.5, 0.03);
        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 18, 0.4, 0.8, 0.4, 0.02);
        this.discard();
    }

    @Override
    protected void onPlayerStruck(ServerPlayer player) {
        if (!triggered && this.level() instanceof ServerLevel sl) {
            executeDirectJumpscare(sl, player);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 2, state -> switch (getAnimState()) {
            case STATE_SNAP -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("head_snap_lock"));
            case STATE_JUMPSCARE -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("direct_jumpscare_face"));
            default -> state.setAndContinue(RawAnimation.begin().thenLoop("idle_lurk"));
        }));
    }
}
