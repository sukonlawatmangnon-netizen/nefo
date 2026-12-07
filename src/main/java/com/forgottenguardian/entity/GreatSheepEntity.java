package com.forgottenguardian.entity;

import com.forgottenguardian.*;
import com.forgottenguardian.util.Say;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/** "อยากยิ่งใหญ่" – the loyal grey sheep. Follows you, guards you, and remembers every blow. */
public class GreatSheepEntity extends TamableAnimal implements GeoEntity {
    private static final EntityDataAccessor<Boolean> HAPPY = SynchedEntityData.defineId(GreatSheepEntity.class, EntityDataSerializers.BOOLEAN);
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    public boolean tracked;
    private int happyTicks;
    private boolean deathHandled;
    private static final String[] PET = {"เมะ~ ♥ มันซุกหัวเข้าหามือเจ้า", "มันกระดิกหางอย่างมีความสุข ✦", "ขนสีเทานุ่มฟูของมันอุ่นมือ… มันดูไว้ใจเจ้ามาก", "มันเอาหัวถูไถเจ้าเบาๆ… เหมือนอยากบอกอะไรบางอย่าง"};

    public GreatSheepEntity(EntityType<? extends GreatSheepEntity> t, Level l) { super(t, l); setTame(true); }
    public static AttributeSupplier.Builder attrs() {
        return net.minecraft.world.entity.Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.FOLLOW_RANGE, 32);
    }
    @Override protected void defineSynchedData() { super.defineSynchedData(); entityData.define(HAPPY, false); }
    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.4, true));
        goalSelector.addGoal(3, new FollowOwnerGoal(this, 1.25, 5.0f, 2.0f, false));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.9));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this));
        targetSelector.addGoal(2, new OwnerHurtTargetGoal(this));
    }
    @Override public boolean wantsToAttack(LivingEntity target, LivingEntity owner) { return !(target instanceof Player) && !(target instanceof GreatSheepEntity) && !(target instanceof BossBase); }
    @Nullable @Override public AgeableMob getBreedOffspring(ServerLevel l, AgeableMob o) { return null; }
    @Override public boolean isFood(ItemStack s) { return s.is(Items.WHEAT); }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SHEEP_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource s) { return SoundEvents.SHEEP_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SHEEP_DEATH; }
    @Override protected void playStepSound(BlockPos p, BlockState s) { playSound(SoundEvents.SHEEP_STEP, 0.15f, 1f); }
    @Override public boolean isPersistenceRequired() { return true; }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override public boolean canBreed() { return false; }

    @Override public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putBoolean("tracked", tracked); }
    @Override public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); tracked = t.getBoolean("tracked"); }

    @Override public InteractionResult mobInteract(Player p, InteractionHand h) {
        ItemStack st = p.getItemInHand(h);
        if (st.is(Items.WHEAT)) {
            if (!level().isClientSide) { heal(10); if (!p.getAbilities().instabuild) st.shrink(1); happy(); }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (st.isEmpty() && h == InteractionHand.MAIN_HAND) {
            if (!level().isClientSide) {
                happy();
                if (p instanceof ServerPlayer sp) Say.bar(sp, Component.literal(PET[random.nextInt(PET.length)]).withStyle(net.minecraft.ChatFormatting.GOLD));
            }
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(p, h);
    }
    private void happy() {
        happyTicks = 30; entityData.set(HAPPY, true);
        if (level() instanceof ServerLevel sl) {
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, getX(), getY() + 1.4, getZ(), 6, 0.4, 0.4, 0.4, 0.02);
            Vfx.p(sl, ModParticles.GLOW_GOLD.get(), getX(), getY() + 1, getZ(), 8, 0.4, 0.4, 0.4, 0.03);
        }
        playSound(SoundEvents.SHEEP_AMBIENT, 1f, 1.5f);
    }

    @Override public boolean hurt(DamageSource s, float a) {
        if (level().isClientSide) return super.hurt(s, a);
        if (s.getEntity() instanceof ServerPlayer p && tracked) {
            Companion.sheepHit(p);
            return super.hurt(s, a);
        }
        if (s.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return super.hurt(s, a);
        if (s.getEntity() instanceof Player) return super.hurt(s, a);
        return false;
    }
    @Override public void die(DamageSource s) {
        super.die(s);
        if (!level().isClientSide && !deathHandled && tracked && level() instanceof ServerLevel sl) { deathHandled = true; Companion.sheepDied(sl, this, s); }
    }
    @Override public void tick() {
        super.tick();
        if (level().isClientSide) { return; }
        if (happyTicks > 0 && --happyTicks == 0) entityData.set(HAPPY, false);
        if (tickCount == 2 && !hasCustomName()) { setCustomName(Say.sheepName()); setCustomNameVisible(true); }
        if (tickCount % 6 == 0 && level() instanceof ServerLevel sl && !isDeadOrDying())
            Vfx.p(sl, ModParticles.GLOW_GOLD.get(), getX(), getY() + 1.6, getZ(), 1, 0.35, 0.2, 0.35, 0.0);
        if (tracked && tickCount % 40 == 0 && level() instanceof ServerLevel sl) {
            GuardianData d = GuardianData.get(sl.getServer());
            if (d.state != GuardianData.COMPANION || (d.sheep != null && !d.sheep.equals(getUUID()) && d.respawnTimer < 0)) discard();
        }
    }

    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "main", 4, st -> {
            if (isDeadOrDying()) return st.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation.great_sheep.death"));
            if (entityData.get(HAPPY)) return st.setAndContinue(RawAnimation.begin().thenLoop("animation.great_sheep.happy"));
            return st.setAndContinue(RawAnimation.begin().thenLoop(st.isMoving() ? "animation.great_sheep.walk" : "animation.great_sheep.idle"));
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
}
