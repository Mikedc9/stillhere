package com.stillhere.entities;

import com.stillhere.audio.SoundDirector;
import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * NULL_CHUNK: Matte-black void horror monolith with piercing glowing eyes & twitching jagged limbs.
 * v1.7.0 Overhaul:
 * - Uses genuine PathfinderMob navigation & solid-block collision (NEVER walks/clips through walls!).
 * - Zero Light hunter mode relentlessly stalks around maze corners & junctions with terrifying stride animation.
 * - Plays loud metallic/neck-crack/heavy-step cues as it closes in through the dark corridors.
 */
public class NullChunkEntity extends AbstractStillHereEntity {
    public static final int STATE_VOID_HUM = 0;
    public static final int STATE_UNFOLD = 1;
    public static final int STATE_CEILING = 2;
    public static final int STATE_BLINK_RUSH = 3;

    private boolean zeroLightHunter = false;
    private int repathTicks = 0;
    private int burstTicks = 0;

    public NullChunkEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createNullChunkAttributes() {
        return AbstractStillHereEntity.createBaseAttributes()
                .add(Attributes.MOVEMENT_SPEED, 0.34)
                .add(Attributes.FOLLOW_RANGE, 72.0)
                .add(Attributes.STEP_HEIGHT, 1.15);
    }

    public void setZeroLightHunter(boolean hunter) {
        this.zeroLightHunter = hunter;
        if (hunter) {
            this.setAnimState(STATE_UNFOLD);
        }
    }

    public boolean isZeroLightHunter() {
        return this.zeroLightHunter;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide() || !(this.level() instanceof ServerLevel sl)) return;

        // In bright Overworld light (outside zero_light), stay frozen in eerie hum state
        int light = this.level().getMaxLocalRawBrightness(this.blockPosition());
        if (!zeroLightHunter && light >= 11 && getAnimState() != STATE_CEILING) {
            this.getNavigation().stop();
            setAnimState(STATE_VOID_HUM);
            return;
        }

        if (getAnimState() == STATE_VOID_HUM) {
            setAnimState(STATE_UNFOLD);
        }

        double scanRange = zeroLightHunter ? 96.0 : 40.0;
        Player nearest = this.level().getNearestPlayer(this, scanRange);
        if (!(nearest instanceof ServerPlayer sp) || sp.isSpectator()) {
            this.getNavigation().stop();
            return;
        }

        this.getLookControl().setLookAt(sp, 90.0F, 90.0F);
        double dist = this.distanceTo(sp);

        // Catch check (only if not blocked by a solid wall — visual line of sight!)
        if (dist <= 2.15 && GazeLockHelper.hasClearVisualLine(sp, sp.getEyePosition(), this.getEyePosition())) {
            if (!zeroLightHunter) {
                StillHereSavedData data = StillHereSavedData.get(sp.server);
                data.addTerror(18.0);
                SoundDirector.playJumpscareSignature(sp, "null_chunk");
                StillHereNetworking.sendClientUi(sp, "ENTITY_JUMPSCARE", "null_chunk", 22);
                StillHereNetworking.sendClientUi(sp, "CAMERA_PUNCH", "null_chunk", 10);
                boolean killed = com.stillhere.core.LethalityEngine.resolveCatch(
                        sp,
                        com.stillhere.core.LethalityEngine.LEFT_IN_DARK,
                        false,
                        false,
                        "IT REACHED YOU IN THE DARK."
                );
                if (!killed) {
                    StillHereNetworking.sendFakeSubtitle(sp, "Breathing (same room)", 0, 0, -1, 60);
                }
                this.discard();
            }
            return;
        }

        // Collision-respecting PathfinderMob navigation around corners & walls (NEVER calls setPos through solid blocks!)
        if (getAnimState() != STATE_CEILING) {
            boolean shouldMove = zeroLightHunter || (this.tickCount % 36 < 22);
            if (shouldMove) {
                setAnimState(STATE_BLINK_RUSH);
                repathTicks--;
                if (repathTicks <= 0 || this.getNavigation().isDone()) {
                    repathTicks = zeroLightHunter ? 8 : 12;
                    double navSpeed = zeroLightHunter ? 1.24 : 1.12;
                    this.getNavigation().moveTo(sp, navSpeed);
                }

                // Face movement direction cleanly & fling open any closed wooden door blocking its corridor path
                Vec3 vel = this.getDeltaMovement();
                if (vel.horizontalDistanceSqr() > 0.002) {
                    float yaw = (float) (Math.atan2(vel.z, vel.x) * (180.0 / Math.PI)) - 90.0F;
                    this.setYRot(yaw);
                    this.setYBodyRot(yaw);
                    this.setYHeadRot(yaw);
                    if (this.tickCount % 6 == 0) {
                        Vec3 hDir = new Vec3(vel.x, 0.0, vel.z).normalize();
                        BlockPos front = BlockPos.containing(this.getX() + hDir.x * 1.1, this.getY() + 0.8, this.getZ() + hDir.z * 1.1);
                        BlockState fst = sl.getBlockState(front);
                        if (fst.getBlock() instanceof DoorBlock door && !fst.getValue(DoorBlock.OPEN)) {
                            door.setOpen(this, sl, fst, front, true);
                            sl.playSound(null, front, ModSounds.SFX_HEAVY_DOOR_SLAM.get(), SoundSource.HOSTILE, 1.25f, 0.78f);
                        }
                    }
                }

                // Terrifying corridor footsteps, ash trails & eerie neck-crack stings while stalking
                if (this.tickCount % 8 == 0 && vel.horizontalDistanceSqr() > 0.001) {
                    sl.playSound(null, this.blockPosition(), ModSounds.SFX_SPRINT_STEPS.get(), SoundSource.HOSTILE, 1.05f, 0.76f);
                    sl.sendParticles(ParticleTypes.ASH, this.getX(), this.getY() + 1.1, this.getZ(), 4, 0.25, 0.6, 0.25, 0.02);
                }
                if (zeroLightHunter && this.tickCount % 65 == 25 && dist < 24.0) {
                    sl.playSound(null, this.blockPosition(), ModSounds.SFX_NECK_CRACK_LUNGE.get(), SoundSource.HOSTILE, 1.45f, 0.88f);
                }
                if (zeroLightHunter && this.tickCount % 130 == 60 && dist < 34.0) {
                    sl.playSound(null, this.blockPosition(), ModSounds.SFX_CORRIDOR_ROAR_STINGER.get(), SoundSource.HOSTILE, 1.55f, 0.92f);
                }
            } else {
                this.getNavigation().stop();
                setAnimState(STATE_UNFOLD);
            }
        }

        if (this.tickCount % 70 == 0) {
            sl.playSound(null, this.blockPosition(), ModSounds.SFX_VOID_HUM.get(), SoundSource.HOSTILE, 0.75f, 0.82f);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 1, state -> {
            return switch (getAnimState()) {
                case STATE_UNFOLD -> state.setAndContinue(RawAnimation.begin().thenLoop("unfold_corridor"));
                case STATE_CEILING -> state.setAndContinue(RawAnimation.begin().thenPlayAndHold("ceiling_compress"));
                case STATE_BLINK_RUSH -> state.setAndContinue(RawAnimation.begin().thenLoop("blink_rush"));
                default -> state.setAndContinue(RawAnimation.begin().thenLoop("void_hum"));
            };
        }));
    }
}
