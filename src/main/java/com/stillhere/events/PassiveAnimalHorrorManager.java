package com.stillhere.events;

import com.stillhere.core.ModAttachments;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereConfig;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;

/**
 * v1.5.0 Passive Animal Horror System:
 * A. Uncanny Animal Staring & Slow Following (Non-Hostile):
 *    - Lightweight StareFollowPlayerGoal injected via EntityJoinLevelEvent into passive land animals
 *      (Sheep, Cow, Pig, Chicken, Horse, untamed Wolf, Rabbit, Goat, and compatible modded passive land animals).
 *    - Capped to 1-3 animals within 32 blocks; locks eyes on player and walks slowly (0.52x) stopping ~2.5-3b away.
 *    - ZERO damage, ZERO knockback, ZERO jumpscare; rare wrong-vocal sound before returning to normal.
 * B. Hit-Triggered Corrupted Animals (Corruption-Scaled, Zombie-Like Hostility):
 *    - Hooked on LivingDamageEvent.Post when hurt by a player.
 *    - 0% chance at 0% Corruption; scales smoothly up to 18% cap at 100% Corruption.
 *    - Persisted & client-synced via ModAttachments.CORRUPTED_ANIMAL (regional cap 3 per 48b).
 *    - Strips panic/flee goals, boosts HP (18-24) and Zombie-like speed, chases & melee-attacks player
 *      (3-5 HP obeying Allow Lethal), emits void/crimson particles + screech, and rolls 55% chance of
 *      non-overlapping viewport message via ViewportTextLayoutManager!
 */
public final class PassiveAnimalHorrorManager {
    private static final Random RNG = new Random();
    private static final DustParticleOptions CRIMSON_STATIC_DUST =
            new DustParticleOptions(new Vector3f(0.58f, 0.04f, 0.08f), 1.15f);
    private static final DustParticleOptions VOID_DARK_DUST =
            new DustParticleOptions(new Vector3f(0.06f, 0.05f, 0.08f), 1.25f);

    private static final String[] CORRUPT_MESSAGES = {
            "WHY DID YOU HIT IT",
            "IT REMEMBERED THAT.",
            "STOP HURTING WHAT'S LEFT.",
            "IT'S LOOKING AT YOU NOW.",
            "YOU SHOULDN'T HAVE TOUCHED IT."
    };

    private static final int MAX_STARING_NEARBY = 3;
    private static final int MAX_CORRUPTED_REGION = 3;

    private PassiveAnimalHorrorManager() {
    }

    public static boolean isEligiblePassiveLandAnimal(LivingEntity entity) {
        if (entity instanceof WaterAnimal) return false;
        if (!(entity instanceof Animal animal)) return false;
        if (animal.isBaby()) return false;
        if (animal instanceof net.minecraft.world.entity.animal.FlyingAnimal) return false;
        if (animal instanceof TamableAnimal tamable && tamable.isTame()) return false;
        if (animal instanceof AbstractHorse horse && horse.isTamed()) return false;
        return true;
    }

    @SubscribeEvent
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        if (!(event.getEntity() instanceof Animal animal)) return;
        if (!isEligiblePassiveLandAnimal(animal)) return;

        // Re-apply Zombie-like hostile AI if loaded from disk already Corrupted!
        if (Boolean.TRUE.equals(animal.getData(ModAttachments.CORRUPTED_ANIMAL))) {
            applyCorruptedHostileAi(animal);
            return;
        }

        // Inject lightweight non-hostile StareFollowPlayerGoal once
        boolean alreadyHas = animal.goalSelector.getAvailableGoals().stream()
                .anyMatch(wg -> wg.getGoal() instanceof StareFollowPlayerGoal);
        if (!alreadyHas) {
            animal.goalSelector.addGoal(1, new StareFollowPlayerGoal(animal));
        }
    }

    @SubscribeEvent
    public static void onLivingDamagePost(LivingDamageEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Animal animal)) return;
        if (!animal.isAlive() || !isEligiblePassiveLandAnimal(animal)) return;
        if (Boolean.TRUE.equals(animal.getData(ModAttachments.CORRUPTED_ANIMAL))) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer attacker)) return;
        if (!StillHereConfig.COMMON.enableCorruptedAnimals.get()) return;
        if (StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return;

        ServerLevel sl = attacker.serverLevel();
        StillHereSavedData data = StillHereSavedData.get(attacker.server);
        if (data.getPhase() >= 5) return;

        double corruption = data.getCorruption();
        if (corruption <= 0.0) return; // Strictly 0% at 0% Corruption!

        // Smoothly scaled 0%..18% cap: ~2-3% Stage 1, ~7-9% Stage 2, ~13% Stage 3, 18% at 100% Stage 4
        double chance = Math.min(0.18, (corruption / 100.0) * 0.18);
        if (RNG.nextDouble() >= chance) return;

        // Regional cap so corrupted animals can never overrun the world
        int nearbyCorrupted = sl.getEntitiesOfClass(Animal.class, animal.getBoundingBox().inflate(48.0),
                a -> Boolean.TRUE.equals(a.getData(ModAttachments.CORRUPTED_ANIMAL))).size();
        if (nearbyCorrupted >= MAX_CORRUPTED_REGION) return;

        corruptAnimal(sl, animal, attacker, data, true);
    }

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (event.getEntity().level().isClientSide()) return;
        if (!(event.getEntity() instanceof Animal animal) || !animal.isAlive()) return;
        if (!Boolean.TRUE.equals(animal.getData(ModAttachments.CORRUPTED_ANIMAL))) return;

        if (animal.level() instanceof ServerLevel sl && animal.tickCount % 4 == 0) {
            sl.sendParticles(VOID_DARK_DUST,
                    animal.getX(), animal.getY() + animal.getBbHeight() * 0.55, animal.getZ(),
                    2, 0.28, 0.25, 0.28, 0.01);
            if (animal.tickCount % 8 == 0) {
                sl.sendParticles(CRIMSON_STATIC_DUST,
                        animal.getX(), animal.getY() + animal.getBbHeight() * 0.72, animal.getZ(),
                        2, 0.22, 0.20, 0.22, 0.01);
            }
            if (animal.tickCount % 20 == 0) {
                sl.sendParticles(ParticleTypes.ASH,
                        animal.getX(), animal.getY() + animal.getBbHeight() * 0.5, animal.getZ(),
                        3, 0.3, 0.3, 0.3, 0.01);
            }
        }
    }

    public static void corruptAnimal(ServerLevel sl, Animal animal, ServerPlayer triggerPlayer,
                                     StillHereSavedData data, boolean rollViewportMsg) {
        animal.setData(ModAttachments.CORRUPTED_ANIMAL, true);
        animal.setData(ModAttachments.STARE_FOLLOW_TICKS, 0);

        // Boost HP (18-24 HP scaled gently by corruption) & Zombie-like movement speed
        double corrNorm = Math.max(0.0, Math.min(1.0, data.getCorruption() / 100.0));
        double targetHp = 18.0 + corrNorm * 6.0;
        AttributeInstance maxHp = animal.getAttribute(Attributes.MAX_HEALTH);
        if (maxHp != null) {
            maxHp.setBaseValue(Math.max(maxHp.getBaseValue(), targetHp));
        }
        animal.setHealth(animal.getMaxHealth());

        AttributeInstance speed = animal.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.setBaseValue(Math.max(speed.getBaseValue(), 0.26));
        }
        AttributeInstance follow = animal.getAttribute(Attributes.FOLLOW_RANGE);
        if (follow != null) {
            follow.setBaseValue(Math.max(follow.getBaseValue(), 32.0));
        }
        AttributeInstance step = animal.getAttribute(Attributes.STEP_HEIGHT);
        if (step != null && step.getBaseValue() < 1.0) {
            step.setBaseValue(1.0);
        }

        applyCorruptedHostileAi(animal);
        if (triggerPlayer != null && !triggerPlayer.isCreative() && !triggerPlayer.isSpectator()) {
            animal.setTarget(triggerPlayer);
        }

        // Conversion visuals & distorted screech
        sl.playSound(null, animal.blockPosition(), ModSounds.SFX_CORRUPTED_ANIMAL_SCREECH.get(), SoundSource.HOSTILE, 1.15f, 0.88f);
        sl.sendParticles(ParticleTypes.SQUID_INK, animal.getX(), animal.getY() + 0.6, animal.getZ(), 18, 0.35, 0.45, 0.35, 0.04);
        sl.sendParticles(CRIMSON_STATIC_DUST, animal.getX(), animal.getY() + 0.7, animal.getZ(), 16, 0.35, 0.45, 0.35, 0.03);

        // ~52% chance of chilling non-overlapping viewport message on conversion!
        if (triggerPlayer != null && (!rollViewportMsg || RNG.nextDouble() < 0.52)) {
            String msg = CORRUPT_MESSAGES[RNG.nextInt(CORRUPT_MESSAGES.length)];
            StillHereNetworking.sendViewport(triggerPlayer, msg, 0xFFCCCC, 0, 75, 2.8f);
        }
        data.addJournalNote("An animal we struck stopped running and turned back toward us.");
        data.addTerror(6.0);
    }

    private static void applyCorruptedHostileAi(Animal animal) {
        // Strip passive flee / panic / tempt / stare goals cleanly
        List<Goal> toRemove = new ArrayList<>();
        for (WrappedGoal wg : animal.goalSelector.getAvailableGoals()) {
            Goal g = wg.getGoal();
            if (g instanceof PanicGoal || g instanceof AvoidEntityGoal<?>
                    || g instanceof TemptGoal || g instanceof StareFollowPlayerGoal
                    || g instanceof CorruptedAnimalMeleeGoal) {
                toRemove.add(g);
            }
        }
        for (Goal g : toRemove) {
            animal.goalSelector.removeGoal(g);
        }

        // Add Zombie-like chase & melee attack goal (safe even when animal has no ATTACK_DAMAGE attribute!)
        animal.goalSelector.addGoal(1, new CorruptedAnimalMeleeGoal(animal, 1.18));

        // Add hostile target selectors cleanly
        boolean hasTarget = animal.targetSelector.getAvailableGoals().stream()
                .anyMatch(wg -> wg.getGoal() instanceof NearestAttackableTargetGoal<?>);
        if (!hasTarget) {
            animal.targetSelector.addGoal(1, new HurtByTargetGoal(animal));
            animal.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(animal, Player.class, true));
        }
    }

    // --- Command Testing Helpers (/stillhere animal stare | corrupt) ---

    public static Optional<String> forceNearestAnimalStare(ServerPlayer player) {
        ServerLevel sl = player.serverLevel();
        List<Animal> candidates = sl.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(28.0),
                a -> a.isAlive() && isEligiblePassiveLandAnimal(a)
                        && !Boolean.TRUE.equals(a.getData(ModAttachments.CORRUPTED_ANIMAL)));
        Optional<Animal> nearest = candidates.stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(player)));
        if (nearest.isEmpty()) return Optional.empty();

        Animal animal = nearest.get();
        StareFollowPlayerGoal goal = null;
        for (WrappedGoal wg : animal.goalSelector.getAvailableGoals()) {
            if (wg.getGoal() instanceof StareFollowPlayerGoal sg) {
                goal = sg;
                break;
            }
        }
        if (goal == null) {
            goal = new StareFollowPlayerGoal(animal);
            animal.goalSelector.addGoal(1, goal);
        }
        goal.forceStart(player, 20 * 18);
        return Optional.of(animal.getType().getDescription().getString());
    }

    public static Optional<String> forceNearestAnimalCorrupt(ServerPlayer player) {
        ServerLevel sl = player.serverLevel();
        List<Animal> candidates = sl.getEntitiesOfClass(Animal.class, player.getBoundingBox().inflate(28.0),
                a -> a.isAlive() && isEligiblePassiveLandAnimal(a)
                        && !Boolean.TRUE.equals(a.getData(ModAttachments.CORRUPTED_ANIMAL)));
        Optional<Animal> nearest = candidates.stream().min(Comparator.comparingDouble(a -> a.distanceToSqr(player)));
        if (nearest.isEmpty()) return Optional.empty();

        Animal animal = nearest.get();
        StillHereSavedData data = StillHereSavedData.get(player.server);
        corruptAnimal(sl, animal, player, data, false);
        return Optional.of(animal.getType().getDescription().getString());
    }

    // =========================================================================
    // GOAL 1: Uncanny Non-Hostile StareFollowPlayerGoal (0 damage, 0 jumpscare)
    // =========================================================================
    public static final class StareFollowPlayerGoal extends Goal {
        private final Animal mob;
        private ServerPlayer target;
        private int remainingTicks = 0;
        private int cooldownTicks = 120;
        private boolean playedWrongVocal = false;
        private boolean forced = false;

        public StareFollowPlayerGoal(Animal mob) {
            this.mob = mob;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        public void forceStart(ServerPlayer player, int ticks) {
            this.target = player;
            this.remainingTicks = Math.max(200, ticks);
            this.playedWrongVocal = false;
            this.forced = true;
            this.cooldownTicks = 0;
        }

        @Override
        public boolean canUse() {
            if (Boolean.TRUE.equals(mob.getData(ModAttachments.CORRUPTED_ANIMAL))) return false;
            if (!(mob.level() instanceof ServerLevel sl)) return false;

            if (forced && target != null && target.isAlive() && !target.isSpectator() && remainingTicks > 0) {
                return true;
            }
            forced = false;

            if (!StillHereConfig.COMMON.enableCreepyPassiveAnimals.get()) return false;
            if (StillHereConfig.pace() == StillHereConfig.PacePreset.MUSEUM_PEACEFUL) return false;
            if (cooldownTicks > 0) {
                cooldownTicks--;
                return false;
            }

            StillHereSavedData data = StillHereSavedData.get(sl.getServer());
            if (data.getPhase() >= 5) return false;

            // Only roll occasionally so idle animals stay mostly natural
            long tod = sl.getDayTime() % 24000L;
            boolean duskOrNight = tod >= 11800L;
            int rollDenom = (duskOrNight || data.getCorruptionStage() >= 1) ? 420 : 900;
            if (mob.getRandom().nextInt(rollDenom) != 0) {
                cooldownTicks = 40;
                return false;
            }

            Player nearest = sl.getNearestPlayer(mob, 24.0);
            if (!(nearest instanceof ServerPlayer sp) || !sp.isAlive() || sp.isSpectator()) return false;

            // Cap to 1-3 animals staring simultaneously within 32 blocks
            int activeStaring = sl.getEntitiesOfClass(Animal.class, sp.getBoundingBox().inflate(32.0),
                    a -> a != mob && a.getData(ModAttachments.STARE_FOLLOW_TICKS) > 0).size();
            if (activeStaring >= MAX_STARING_NEARBY) {
                cooldownTicks = 200;
                return false;
            }

            this.target = sp;
            this.remainingTicks = 200 + mob.getRandom().nextInt(300); // 10-25 seconds
            this.playedWrongVocal = false;
            return true;
        }

        @Override
        public boolean canContinueToUse() {
            if (Boolean.TRUE.equals(mob.getData(ModAttachments.CORRUPTED_ANIMAL))) return false;
            if (target == null || !target.isAlive() || target.isSpectator() || target.level() != mob.level()) return false;
            return remainingTicks > 0 && mob.distanceToSqr(target) <= 30.0 * 30.0;
        }

        @Override
        public void start() {
            mob.getNavigation().stop();
            mob.setData(ModAttachments.STARE_FOLLOW_TICKS, remainingTicks);
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
            mob.setData(ModAttachments.STARE_FOLLOW_TICKS, 0);
            target = null;
            forced = false;
            remainingTicks = 0;
            cooldownTicks = 20 * (45 + mob.getRandom().nextInt(60));
        }

        @Override
        public void tick() {
            if (target == null) return;
            remainingTicks--;
            if (remainingTicks % 10 == 0) {
                mob.setData(ModAttachments.STARE_FOLLOW_TICKS, Math.max(0, remainingTicks));
            }

            // Lock head dead onto the player's eyes
            mob.getLookControl().setLookAt(target, 90.0F, 90.0F);
            double dist = mob.distanceTo(target);
            if (dist > 3.0) {
                // Slow, eerie purposeful walk straight toward the player (~0.52x walk speed)
                mob.getNavigation().moveTo(target, 0.52);
            } else {
                // Stop ~2.5-3 blocks away and stare unblinkingly (zero damage, zero knockback!)
                mob.getNavigation().stop();
            }

            // Rarely emit wrong mob vocal (pitch-bent eerie exhale / distant wooden knock) once before ending
            if (!playedWrongVocal && remainingTicks == 45 && (forced || mob.getRandom().nextFloat() < 0.22f)) {
                playedWrongVocal = true;
                mob.level().playSound(null, mob.blockPosition(),
                        ModSounds.SFX_WRONG_MOB_VOCAL.get(), SoundSource.NEUTRAL, 0.65f, 0.88f + mob.getRandom().nextFloat() * 0.14f);
            }
        }
    }

    // =========================================================================
    // GOAL 2: Zombie-Like CorruptedAnimalMeleeGoal (safe without ATTACK_DAMAGE attr!)
    // =========================================================================
    public static final class CorruptedAnimalMeleeGoal extends Goal {
        private final PathfinderMob mob;
        private final double speedModifier;
        private int attackCooldown = 0;
        private int repathTicks = 0;

        public CorruptedAnimalMeleeGoal(PathfinderMob mob, double speedModifier) {
            this.mob = mob;
            this.speedModifier = speedModifier;
            this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            LivingEntity target = mob.getTarget();
            return target != null && target.isAlive()
                    && (!(target instanceof Player p) || (!p.isCreative() && !p.isSpectator()));
        }

        @Override
        public boolean canContinueToUse() {
            return canUse() && mob.distanceToSqr(mob.getTarget()) <= 36.0 * 36.0;
        }

        @Override
        public void start() {
            repathTicks = 0;
            attackCooldown = 6;
        }

        @Override
        public void stop() {
            mob.getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = mob.getTarget();
            if (target == null) return;

            mob.getLookControl().setLookAt(target, 45.0F, 45.0F);
            if (--repathTicks <= 0) {
                repathTicks = 6;
                mob.getNavigation().moveTo(target, speedModifier);
            }
            if (attackCooldown > 0) attackCooldown--;

            double reach = Math.max(2.05, mob.getBbWidth() * 1.65 + 0.85);
            if (mob.distanceToSqr(target) <= reach * reach && attackCooldown <= 0 && mob.hasLineOfSight(target)) {
                attackCooldown = 20; // Zombie-like 1.0s attack cadence
                mob.swing(InteractionHand.MAIN_HAND);

                float dmg = 3.0F + mob.getRandom().nextFloat() * 2.0F; // 3-5 HP per melee hit
                if (target instanceof ServerPlayer sp && mob.level() instanceof ServerLevel sl) {
                    StillHereSavedData data = StillHereSavedData.get(sl.getServer());
                    boolean allowLethal = StillHereConfig.COMMON.allowLethalEvents.get()
                            && data.getLethalOverrideMode() != -1
                            && StillHereConfig.pace() != StillHereConfig.PacePreset.MUSEUM_PEACEFUL;
                    float applied = allowLethal ? dmg : Math.max(0.0F, Math.min(dmg, sp.getHealth() - 1.0F));
                    if (applied > 0.0F) {
                        sp.hurt(sl.damageSources().mobAttack(mob), applied);
                    }
                    if (!allowLethal && sp.isAlive() && sp.getHealth() < 1.0F) {
                        sp.setHealth(1.0F);
                    }
                } else {
                    target.hurt(mob.damageSources().mobAttack(mob), dmg);
                }
            }
        }
    }
}
