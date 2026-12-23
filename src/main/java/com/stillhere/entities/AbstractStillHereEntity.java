package com.stillhere.entities;

import com.stillhere.core.ModSounds;
import com.stillhere.core.StillHereNetworking;
import com.stillhere.core.StillHereSavedData;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * Base class for all 6 non-killable GeckoLib 4.8.4 entities in stillhere.
 * Attacking them with swords never kills them — instead it raises Guilt/Corruption or triggers a Snap/vanish.
 */
public abstract class AbstractStillHereEntity extends PathfinderMob implements GeoEntity {
    protected static final EntityDataAccessor<Integer> ANIM_STATE =
            SynchedEntityData.defineId(AbstractStillHereEntity.class, EntityDataSerializers.INT);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private int lifetimeTicks = -1;

    protected AbstractStillHereEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.noCulling = true;
    }

    public static AttributeSupplier.Builder createBaseAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 200.0)
                .add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ANIM_STATE, 0);
    }

    public int getAnimState() {
        return this.entityData.get(ANIM_STATE);
    }

    public void setAnimState(int state) {
        this.entityData.set(ANIM_STATE, state);
    }

    public void setLifetimeTicks(int ticks) {
        this.lifetimeTicks = ticks;
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && lifetimeTicks > 0) {
            lifetimeTicks--;
            if (lifetimeTicks == 0) {
                this.discard();
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (!this.level().isClientSide() && source.getEntity() instanceof ServerPlayer sp) {
            onPlayerStruck(sp);
        }
        return false; // Cannot be killed with swords
    }

    protected void onPlayerStruck(ServerPlayer player) {
        StillHereSavedData data = StillHereSavedData.get(player.server);
        data.getProfile(player).incrementEntityAttackCount();
        data.getProfile(player).addGuilt(6.0, "swung at " + getType().getDescription().getString());
        data.incrementEntityAttackCount();
        data.addGuilt(6.0, "swung at " + getType().getDescription().getString());
        data.addTerror(12.0);
        StillHereNetworking.sendViewport(player, "YOU CAN'T DELETE WHAT YOU LEFT BEHIND.", 0xFFD0D0, 0, 70, 2.8f);
        player.level().playSound(null, player.blockPosition(), ModSounds.SFX_SNAP_BOOM.get(), SoundSource.HOSTILE, 0.95f, 0.8f);
        // Direct provoked attacks on BLANK_PLAYER or NULL_CHUNK can roll conditional lethality!
        if (this instanceof BlankPlayerEntity || this instanceof NullChunkEntity) {
            com.stillhere.core.LethalityEngine.resolveCatch(
                    player,
                    this instanceof BlankPlayerEntity
                            ? com.stillhere.core.LethalityEngine.WORE_FACE
                            : com.stillhere.core.LethalityEngine.LEFT_IN_DARK,
                    true,
                    false,
                    "STOP SWINGING AT IT."
            );
        }
        StillHereNetworking.syncState(player, data);
        this.discard();
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double dist) {
        return false;
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
