package com.forgottenguardian.entity;

import com.forgottenguardian.Powers;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.UUID;

/** Ghostly wool spirit: a short-lived minion. Allied when summoned by a player, hostile when summoned by the boss. */
public class WoolSpiritEntity extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private UUID ownerUuid;
    private boolean ownerIsPlayer;
    private int life = 700;

    public WoolSpiritEntity(EntityType<? extends WoolSpiritEntity> t, Level l) { super(t, l); xpReward = 0; }
    public static AttributeSupplier.Builder attrs() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.42).add(Attributes.ATTACK_DAMAGE, 12).add(Attributes.FOLLOW_RANGE, 48);
    }
    public void setOwner(UUID u, boolean player) { ownerUuid = u; ownerIsPlayer = player; }
    public boolean isAllied() { return ownerIsPlayer; }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.3, true));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 1.0));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 4, true, false, this::isTarget));
    }
    private boolean isTarget(LivingEntity e) {
        if (e == this || e instanceof WoolSpiritEntity || e instanceof GreatSheepEntity || e instanceof BossBase) return false;
        if (!(level() instanceof ServerLevel sl) || ownerUuid == null) return e instanceof Player;
        Entity o = sl.getEntity(ownerUuid);
        if (ownerIsPlayer) return o instanceof Player p ? Powers.playerFoe(p, e) : e instanceof Enemy;
        if (o instanceof BossBase b) return b.isFoe(e);
        return e instanceof Player pl && !pl.isCreative() && !pl.isSpectator();
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && --life <= 0) {
            if (level() instanceof ServerLevel sl) com.forgottenguardian.Vfx.p(sl, com.forgottenguardian.ModParticles.GLOW_CYAN.get(), getX(), getY() + 0.6, getZ(), 20, 0.4, 0.5, 0.4, 0.05);
            discard();
        }
        if (!level().isClientSide && tickCount % 3 == 0 && level() instanceof ServerLevel sl)
            com.forgottenguardian.Vfx.p(sl, com.forgottenguardian.ModParticles.GLOW_CYAN.get(), getX(), getY() + 0.8, getZ(), 1, 0.3, 0.4, 0.3, 0.01);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean hurt(DamageSource s, float a) {
        if (isAllied() && s.getEntity() instanceof Player) return false;
        return super.hurt(s, a);
    }
    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); if (ownerUuid != null) t.putUUID("o", ownerUuid); t.putBoolean("p", ownerIsPlayer); t.putInt("life", life); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); if (t.hasUUID("o")) ownerUuid = t.getUUID("o"); ownerIsPlayer = t.getBoolean("p"); life = t.getInt("life"); }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "main", 3, st -> st.setAndContinue(RawAnimation.begin().thenLoop(st.isMoving() ? "animation.wool_spirit.walk" : "animation.wool_spirit.idle"))));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
