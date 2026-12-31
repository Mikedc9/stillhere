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
 * - Stands/wanders eerily until a player looks directly at it (server dot-product + LOS raycast within 48 blocks).
 * - Immediately screeches and sprints EXTREMELY FAST (faster than player sprint, stepping ledges & smashing wooden doors).
 * - On catch: brutal full-screen SEEN entity jumpscare + Corruption-scaled damage (2..16 HP), HARD-CLAMPED >= 1.0F HP (NEVER kills!).
 * - Silently dissolves after ~7-10 seconds (configurable) if not looked at.
 */
public class SeenEntity extends AbstractStillHereEntity {
    public static final int STATE_IDLE = 0;
    public static final int STATE_AGGRO = 1;
    public static final int STATE_CHASE = 2;
    public static final int STATE_JUMPSCARE = 3;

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
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.STEP_HEIGHT, 1.25);
    }

    /** Natural Overworld dry-ground spawn predicate with regional cap so TPS stays silky smooth. */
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
        // Favor dusk/night, caves, or stormy weather; rare eerie daylight sighting (~18%)
        long tod = level.getLevel().getDayTime() % 24000L;
        boolean darkOrStorm = tod >= 11500L || !level.canSeeSky(pos) || level.getLevel().isRaining();
        if (!darkOrStorm && rng.nextFloat() > 0.18f) return false;

        // Regional cap: at most 1 SEEN within 96 blocks
        AABB area = new AABB(pos).inflate(96.0);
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
                    || target.serverLevel() != sl || this.distanceTo(target) > 84.0) {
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
            // Extremely fast pursuit (faster than player sprint ~0.28 b/t) + ledge step + gap leap + door smash!
            this.getNavigation().moveTo(target, 1.45);
            Vec3 delta = target.position().subtract(this.position());
            Vec3 horiz = new Vec3(delta.x, 0.0, delta.z);
            double hDist = horiz.length();
            if (hDist > 0.15) {
                Vec3 dir = horiz.normalize();
                double chaseSpeed = 0.43; // Significantly faster than player sprint!
                double vy = this.getDeltaMovement().y;
                if ((this.horizontalCollision || (delta.y > 0.7 && hDist < 4.5)) && this.onGround()) {
                    vy = 0.50; // Crisp ledge/gap leap
                }
                this.setDeltaMovement(dir.x * chaseSpeed, vy, dir.z * chaseSpeed);
                float yaw = (float) (Math.atan2(dir.z, dir.x) * (180.0 / Math.PI)) - 90.0F;
                this.setYRot(yaw);
                this.setYBodyRot(yaw);
                this.setYHeadRot(yaw);

                // Break/fling open blocking wooden doors during frantic chase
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

            // Catch hitbox -> brutal SEEN full-screen jumpscare + Corruption-scaled STRICTLY NON-LETHAL damage!
            if (this.distanceTo(target) < 2.35) {
                executeCatch(sl, target);
                return;
            }
            // Safety cap if player flew/escaped via elytra for 25s
            if (chaseTicks >= 500) {
                dissolveQuietly(sl);
            }
            return;
        }

        // 2. Idle / Stalking state: check if any nearby player looks directly at SEEN
        this.setAnimState(STATE_IDLE);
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
            this.getLookControl().setLookAt(nearest, 35.0F, 35.0F);
            boolean lookedAt = isPlayerLookingDirectlyAt(nearest, 48.0, 0.88);
            if (lookedAt) {
                StillHereSavedData data = StillHereSavedData.get(sl.getServer());
                long now = sl.getGameTime();
                if (now >= data.getProfile(nearest).getSeenCooldownUntilTick()) {
                    // LOOK-TRIGGERED CHASE ACTIVATION!
                    this.targetUuid = nearest.getUUID();
                    this.aggroDelayTicks = 5;
                    this.chaseTicks = 0;
                    this.ticksUnseen = 0;
                    this.setAnimState(STATE_AGGRO);
                    sl.playSound(null, nearest.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.25f, 1.22f);
                    sl.playSound(null, this.blockPosition(), ModSounds.SFX_NECK_SNAP.get(), SoundSource.HOSTILE, 1.2f, 0.88f);
                    StillHereNetworking.sendClientUi(nearest, "CAMERA_PUNCH", "seen", 8);
                    StillHereNetworking.sendViewport(nearest, "IT SAW YOU LOOK.", 0xFF4444, 0, 50, 4.5f);
                    return;
                }
            }
        }

        // 3. Disappear silently if NOT looked at for ~7-10s (configurable, default 170 ticks = 8.5s)
        ticksUnseen++;
        int maxUnseen = StillHereConfig.COMMON.seenUnseenDespawnTicks.get();
        if (ticksUnseen >= maxUnseen) {
            dissolveQuietly(sl);
        }
    }

    private void executeCatch(ServerLevel sl, ServerPlayer target) {
        this.setAnimState(STATE_JUMPSCARE);
        StillHereSavedData data = StillHereSavedData.get(sl.getServer());
        var prof = data.getProfile(target);

        // 1. Brutal full-screen SEEN entity-face jumpscare + brief camera lock (~0.6s) + audio spike!
        StillHereNetworking.sendClientUi(target, "ENTITY_JUMPSCARE", "seen", 15);
        StillHereNetworking.syncStateWithTransient(target, data, 12, 1, 1.0f, 26, false, 0, 0, 0, false);
        sl.playSound(null, target.blockPosition(), ModSounds.SFX_SUB_DROP.get(), SoundSource.HOSTILE, 1.35f, 0.78f);
        sl.playSound(null, target.blockPosition(), ModSounds.SFX_EAR_CRUNCH.get(), SoundSource.HOSTILE, 1.15f, 0.85f);
        sl.playSound(null, target.blockPosition(), ModSounds.SFX_GLITCH_STATIC.get(), SoundSource.HOSTILE, 1.1f, 0.92f);

        // 2. Corruption-scaled damage (2..16 HP), HARD-CLAMPED so SEEN NEVER KILLS THE PLAYER (>= 1.0F HP)!
        float rawDmg = computeSeenDamage((float) data.getCorruption());
        if (!target.isCreative() && !target.isInvulnerable()) {
            float curHp = target.getHealth();
            float nonLethalApplied = com.stillhere.core.EntityDamageRules.clampSeenNonLethal(rawDmg, curHp);
            if (nonLethalApplied > 0.0F) {
                target.hurt(LethalityEngine.createDamageSource(sl, LethalityEngine.SEEN_CATCH), nonLethalApplied);
            } else {
                // Player already at 0.5 hearts: deliver pure non-lethal knock/ringing feedback without killing!
                target.hurtMarked = true;
            }
            // Absolute ironclad non-lethal floor regardless of config / modifiers!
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

    private boolean isPlayerLookingDirectlyAt(ServerPlayer player, double maxDist, double minDot) {
        if (player.distanceTo(this) > maxDist) return false;
        Vec3 look = player.getLookAngle().normalize();
        Vec3 toMid = this.position().add(0, this.getBbHeight() * 0.65, 0).subtract(player.getEyePosition()).normalize();
        Vec3 toEyes = this.getEyePosition().subtract(player.getEyePosition()).normalize();
        double dot = Math.max(look.dot(toMid), look.dot(toEyes));
        return dot >= minDot && player.hasLineOfSight(this);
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
        // Striking SEEN immediately triggers its frantic chase if not already chasing!
        if (targetUuid == null) {
            targetUuid = player.getUUID();
            aggroDelayTicks = 2;
            setAnimState(STATE_AGGRO);
            player.serverLevel().playSound(null, this.blockPosition(), ModSounds.SFX_STATIC_SNAP.get(), SoundSource.HOSTILE, 1.2f, 1.1f);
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
