package com.stillhere.entities;

import com.stillhere.core.LethalityEngine;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * Entity #8: UNSEEN — Direct No-Chase Jumpscare Stalker with EXACT Per-UUID Escalating Damage.
 * - NEVER chases or runs after the player — stands eerily rigid at base perimeters, hills, forests, caves.
 * - The instant a player looks directly at it (within ~30 blocks with clear LOS) or walks within ~4 blocks:
 *   slams a full-screen UNSEEN closeup jumpscare straight onto the viewport, applies exact per-UUID escalating HP damage
 *   (1st=0 HP, 2nd=4 HP, 3rd=7 HP, 4th=10 HP, 5th+=13 HP; respects Allow Lethal), then vanishes immediately.
 * - Quietly vanishes with a faint dry snap/dust puff if not looked at for ~7-10s (configurable).
 */
public class UnseenEntity extends AbstractStillHereEntity {
    public static final int STATE_LURK = 0;
    public static final int STATE_SNAP = 1;
    public static final int STATE_JUMPSCARE = 2;

    private int ticksUnseen = 0;
    private boolean triggered = false;

    public UnseenEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createUnseenAttributes() {
        return AbstractStillHereEntity.createBaseAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.FOLLOW_RANGE, 48.0);
    }

    /** EXACT per-encounter escalating HP damage table (1 heart = 2 HP). */
    public static float computeUnseenDamage(int encounterCount) {
        return com.stillhere.core.EntityDamageRules.computeUnseenDamage(encounterCount);
    }

    /** Natural Overworld dry-ground spawn predicate with regional cap. */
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
        long tod = level.getLevel().getDayTime() % 24000L;
        boolean darkOrStorm = tod >= 11500L || !level.canSeeSky(pos) || level.getLevel().isRaining();
        if (!darkOrStorm && rng.nextFloat() > 0.16f) return false;

        // Regional cap: at most 1 UNSEEN within 96 blocks
        AABB area = new AABB(pos).inflate(96.0);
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

        // STRICT NO-CHASE RULE: never move horizontally or pursue!
        this.getNavigation().stop();
        Vec3 curVel = this.getDeltaMovement();
        this.setDeltaMovement(0.0, curVel.y, 0.0);

        ServerPlayer nearest = null;
        double bestDistSq = 48.0 * 48.0;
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
            // Quietly orient rigid gaze toward player only when out of view
            Vec3 toPlayer = nearest.position().subtract(this.position());
            float yaw = (float) (Math.atan2(toPlayer.z, toPlayer.x) * (180.0 / Math.PI)) - 90.0F;
            this.setYRot(yaw);
            this.setYBodyRot(yaw);
            this.setYHeadRot(yaw);

            boolean lookedDirectly = isPlayerLookingDirectlyAt(nearest, 30.0, 0.88);
            boolean tooClose = dist < 4.2 && nearest.hasLineOfSight(this);

            if (lookedDirectly || tooClose) {
                executeDirectJumpscare(sl, nearest);
                return;
            }
        }

        // Disappear quietly if NOT looked at for ~7-10s (configurable, default 170 ticks = 8.5s)
        this.setAnimState(STATE_LURK);
        ticksUnseen++;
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

        // 1. Immediate terrifying full-screen UNSEEN jumpscare + audio explosion + RGB glitch + camera recoil!
        StillHereNetworking.sendClientUi(player, "ENTITY_JUMPSCARE", "unseen", 16);
        StillHereNetworking.syncStateWithTransient(player, data, 10, 2, 1.0f, 22, false, 0, 0, 0, false);
        sl.playSound(null, player.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.35f, 0.82f);
        sl.playSound(null, player.blockPosition(), ModSounds.SFX_SUB_DROP.get(), SoundSource.HOSTILE, 1.35f, 0.72f);
        sl.playSound(null, player.blockPosition(), ModSounds.SFX_GLASS_SHATTER_SCARE.get(), SoundSource.HOSTILE, 1.15f, 0.90f);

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
        // Encounter #1: strictly 0 HP damage, zero knockback (pure psychological shock!)

        if (player.isAlive()) {
            player.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 45, 0, false, false));
        }

        data.addTerror(16.0);
        StillHereNetworking.syncState(player, data);

        // Vanish immediately with pale ash/smoke burst
        sl.sendParticles(ParticleTypes.WHITE_ASH, this.getX(), this.getY() + 1.2, this.getZ(), 32, 0.5, 1.0, 0.5, 0.03);
        sl.sendParticles(ParticleTypes.SMOKE, this.getX(), this.getY() + 1.0, this.getZ(), 18, 0.4, 0.8, 0.4, 0.02);
        this.discard();
    }

    private boolean isPlayerLookingDirectlyAt(ServerPlayer player, double maxDist, double minDot) {
        if (player.distanceTo(this) > maxDist) return false;
        Vec3 look = player.getLookAngle().normalize();
        Vec3 toMid = this.position().add(0, this.getBbHeight() * 0.65, 0).subtract(player.getEyePosition()).normalize();
        Vec3 toEyes = this.getEyePosition().subtract(player.getEyePosition()).normalize();
        double dot = Math.max(look.dot(toMid), look.dot(toEyes));
        return dot >= minDot && player.hasLineOfSight(this);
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
