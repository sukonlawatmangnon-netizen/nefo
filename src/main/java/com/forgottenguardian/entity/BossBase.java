package com.forgottenguardian.entity;

import com.forgottenguardian.*;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Say;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.*;

public abstract class BossBase extends Monster implements GeoEntity {
    public static final int A_IDLE = 0, A_WINDUP = 1, A_CHARGE = 2, A_SWING = 3, A_STOMP = 4, A_ROAR = 5, A_CAST = 6, A_SLAM = 7,
            A_ULT_CHARGE = 8, A_ULT_RELEASE = 9, A_INTRO = 10, A_DEATH = 11;
    public static final String[] ACT = {"idle", "windup", "charge", "swing", "stomp", "roar", "cast", "slam", "ult_charge", "ult_release", "intro", "death", "happy"};
    protected static final EntityDataAccessor<Integer> ACTION = SynchedEntityData.defineId(BossBase.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Boolean> WRATH = SynchedEntityData.defineId(BossBase.class, EntityDataSerializers.BOOLEAN);
    protected static final Random RND = new Random();

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    protected final Map<UUID, Integer> aggro = new HashMap<>();
    protected int introTicks = -1, state, stateTicks, lastHurt = -1000, cooldown = 60, hitFlags;
    protected Vec3 home, chargeDir = Vec3.ZERO;
    protected double terrainR;
    protected List<Mob> rageList = new ArrayList<>();
    protected boolean deathStarted;

    protected BossBase(EntityType<? extends BossBase> t, Level l) {
        super(t, l);
        this.xpReward = 0;
        setMaxUpStep(3.0f);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder bossAttrs(double hp, double speed, double atk, double kb) {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, hp).add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.ATTACK_DAMAGE, atk).add(Attributes.KNOCKBACK_RESISTANCE, 1.0).add(Attributes.FOLLOW_RANGE, 96)
                .add(Attributes.ARMOR, 8).add(Attributes.ATTACK_KNOCKBACK, 0);
    }

    /* ───────── subclass contract ───────── */
    public abstract int phase();
    public abstract String modelId();
    protected abstract int introLength();
    protected abstract void onIntroTick(ServerLevel l, int t);
    protected abstract void bossTick(ServerLevel l, LivingEntity target);
    protected abstract int deathLength();
    protected abstract void onDeathTick(ServerLevel l, int t);
    protected abstract void onDeathEnd(ServerLevel l);
    public abstract Component bossName();
    protected abstract float regenPerSecond();
    protected abstract double terrainMax();

    protected float damageMul() { return isWrath() ? 2.5f : 1f; }
    protected float adjustDamage(DamageSource s, float a) { return Math.min(a, 150f); }

    /* ───────── data ───────── */
    @Override protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(ACTION, 0);
        entityData.define(WRATH, false);
    }
    public int getAction() { return entityData.get(ACTION); }
    public void setAction(int a) { entityData.set(ACTION, a); }
    public boolean isWrath() { return entityData.get(WRATH); }
    public void setWrath(boolean w) {
        entityData.set(WRATH, w);
        if (w) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(getAttributeBaseValue(Attributes.MAX_HEALTH) * 2.0);
            setHealth(getMaxHealth());
        }
    }
    @Override public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putInt("intro", introTicks); t.putInt("flags", hitFlags); t.putBoolean("wrath", isWrath()); t.putDouble("terrain", terrainR);
        if (home != null) { t.putDouble("hx", home.x); t.putDouble("hy", home.y); t.putDouble("hz", home.z); }
    }
    @Override public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        introTicks = t.contains("intro") ? t.getInt("intro") : -1; hitFlags = t.getInt("flags"); terrainR = t.getDouble("terrain");
        if (t.getBoolean("wrath")) entityData.set(WRATH, true);
        if (t.contains("hx")) home = new Vec3(t.getDouble("hx"), t.getDouble("hy"), t.getDouble("hz"));
    }
    @Override public boolean removeWhenFarAway(double d) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canChangeDimensions() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity e) {}
    @Override public boolean causeFallDamage(float f, float m, DamageSource s) { return false; }
    @Override public boolean addEffect(net.minecraft.world.effect.MobEffectInstance e, @org.jetbrains.annotations.Nullable Entity src) { return false; }
    @Override public boolean canBeLeashed(Player p) { return false; }
    @Override public boolean isOnFire() { return false; }
    @Override public boolean fireImmune() { return true; }
    @Override protected void dropAllDeathLoot(DamageSource s) {}
    @Override public boolean shouldShowName() { return false; }

    public boolean isFoe(LivingEntity e) {
        if (e == this || !e.isAlive() || e instanceof BossBase || e instanceof GreatSheepEntity) return false;
        if (e instanceof WoolSpiritEntity w && !w.isAllied()) return false;
        if (aggro.containsKey(e.getUUID())) return true;
        if (isWrath()) return false;
        return e instanceof Player p && !p.isCreative() && !p.isSpectator();
    }

    /* ───────── damage ───────── */
    @Override public boolean hurt(DamageSource src, float amt) {
        if (level().isClientSide) return super.hurt(src, amt);
        if (isDeadOrDying()) return false;
        if (introTicks >= 0 && introTicks < introLength()) return false;
        Entity att = src.getEntity();
        boolean bypass = src.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY);
        if (att == null && !bypass) return false;
        if (att instanceof BossBase) return false;
        if (att instanceof LivingEntity le && !(att instanceof WoolSpiritEntity w && !w.isAllied())) aggro.put(le.getUUID(), tickCount);
        float a = bypass && att == null ? amt : adjustDamage(src, amt);
        lastHurt = tickCount;
        boolean r = super.hurt(src, a);
        this.invulnerableTime = 0;
        if (r && tickCount % 3 == 0 && level() instanceof ServerLevel sl)
            Vfx.p(sl, ModParticles.SPARK_RED.get(), getX(), getY() + getBbHeight() * 0.5, getZ(), 6, getBbWidth() * 0.3, getBbHeight() * 0.25, getBbWidth() * 0.3, 0.2);
        return r;
    }

    /* ───────── main tick ───────── */
    @Override public void tick() {
        super.tick();
        if (level().isClientSide || !(level() instanceof ServerLevel sl)) return;
        if (isDeadOrDying()) return;
        if (home == null) home = position();
        if (introTicks < 0) introTicks = 0;
        if (introTicks < introLength()) {
            introTicks++;
            setAction(A_INTRO);
            setDeltaMovement(0, getDeltaMovement().y, 0);
            onIntroTick(sl, introTicks);
            if (introTicks >= introLength()) setAction(A_IDLE);
            return;
        }
        if (tickCount % 20 == 0 && tickCount - lastHurt > 100) heal(regenPerSecond());
        if (tickCount % 10 == 0) {
            LivingEntity best = null; double bd = 1e18;
            for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(90, 50, 90), this::isFoe)) {
                double d = distanceToSqr(e); if (d < bd) { bd = d; best = e; }
            }
            setTarget(best);
            aggro.entrySet().removeIf(en -> tickCount - en.getValue() > 900);
        }
        terrainTick(sl);
        rageTick(sl);
        bossTick(sl, getTarget());
        if (getTarget() != null && state == 0) face(getTarget().position());
    }

    /* ───────── movement helpers ───────── */
    protected void face(Vec3 p) {
        double yaw = Math.toDegrees(Math.atan2(-(p.x - getX()), p.z - getZ()));
        float y = Mth.approachDegrees(getYRot(), (float) yaw, 14f);
        setYRot(y); yBodyRot = y; yHeadRot = y; yBodyRotO = y; yHeadRotO = y;
    }
    protected void walkToward(Vec3 p, double speed) {
        Vec3 d = new Vec3(p.x - getX(), 0, p.z - getZ());
        if (d.lengthSqr() < 0.25) { setDeltaMovement(0, getDeltaMovement().y, 0); return; }
        d = d.normalize().scale(speed);
        setDeltaMovement(d.x, getDeltaMovement().y, d.z);
        face(p);
    }
    protected double hdist(Entity e) { return Math.hypot(e.getX() - getX(), e.getZ() - getZ()); }
    protected void hurtTarget(LivingEntity t, float dmg, double kb, double up) {
        t.invulnerableTime = 0;
        if (t.hurt(damageSources().mobAttack(this), dmg * damageMul())) {
            Vec3 d = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
            t.setDeltaMovement(t.getDeltaMovement().add(d.x * kb, up, d.z * kb)); t.hurtMarked = true;
        }
    }
    protected void smash(ServerLevel l, AABB box, int max) {
        if (!Powers.grief(l)) return;
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ), BlockPos.containing(box.maxX, box.maxY, box.maxZ))) {
            if (n >= max) break;
            BlockState s = l.getBlockState(p);
            float h = s.getDestroySpeed(l, p);
            if (s.isAir() || h < 0 || h > 60 || s.getFluidState().isSource()) continue;
            l.destroyBlock(p, false); n++;
        }
    }
    public void say(String line) {
        if (!(level() instanceof ServerLevel l)) return;
        Say.near(l, position(), 110, Component.empty().append(bossName()).append(Component.literal(" ▸ ").withStyle(net.minecraft.ChatFormatting.DARK_GRAY))
                .append(Component.literal(line).withStyle(net.minecraft.ChatFormatting.ITALIC, net.minecraft.ChatFormatting.WHITE)));
    }
    protected void thresholds(String[] lines, float[] at) {
        float f = getHealth() / getMaxHealth();
        for (int i = 0; i < at.length; i++) if (f <= at[i] && (hitFlags & (1 << i)) == 0) { hitFlags |= 1 << i; say(lines[i]); }
    }

    /* ───────── forest transformation of the land ───────── */
    protected void terrainTick(ServerLevel l) {
        double max = terrainMax();
        if (max <= 0 || home == null) return;
        if (terrainR < max) terrainR += 0.1;
        for (int i = 0; i < 22; i++) {
            double a = RND.nextDouble() * Math.PI * 2, r = Math.sqrt(RND.nextDouble()) * terrainR;
            convert(l, Mth.floor(home.x + Math.cos(a) * r), Mth.floor(home.z + Math.sin(a) * r));
        }
    }
    private static boolean convertible(Block b) {
        return b == Blocks.SAND || b == Blocks.RED_SAND || b == Blocks.SNOW_BLOCK || b == Blocks.GRAVEL || b == Blocks.DIRT || b == Blocks.COARSE_DIRT
                || b == Blocks.GRASS_BLOCK || b == Blocks.PODZOL || b == Blocks.MYCELIUM || b == Blocks.TERRACOTTA || b == Blocks.PACKED_ICE || b == Blocks.ICE
                || b == Blocks.POWDER_SNOW || b == Blocks.ROOTED_DIRT || b == Blocks.SANDSTONE || b == Blocks.RED_SANDSTONE || b == Blocks.STONE || b == Blocks.NETHERRACK;
    }
    protected void convert(ServerLevel l, int x, int z) {
        if (!l.hasChunk(x >> 4, z >> 4)) return;
        int y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        if (Math.abs(y - home.y) > 30) return;
        BlockPos p = new BlockPos(x, y, z);
        BlockState s = l.getBlockState(p);
        if (s.is(Blocks.SNOW)) { l.setBlock(p, Blocks.AIR.defaultBlockState(), 2); p = p.below(); s = l.getBlockState(p); }
        if (!convertible(s.getBlock())) return;
        double f = RND.nextDouble();
        BlockState ground = f < 0.7 ? Blocks.GRASS_BLOCK.defaultBlockState() : f < 0.85 ? Blocks.MOSS_BLOCK.defaultBlockState() : Blocks.PODZOL.defaultBlockState();
        l.setBlock(p, ground, 2);
        BlockPos up = p.above();
        if (!l.getBlockState(up).isAir() && !l.getBlockState(up).canBeReplaced()) return;
        double g = RND.nextDouble();
        BlockState deco = null;
        if (g < 0.004) {
            ResourceKey<ConfiguredFeature<?, ?>> k = RND.nextBoolean() ? TreeFeatures.OAK : (RND.nextBoolean() ? TreeFeatures.BIRCH : TreeFeatures.FANCY_OAK);
            Registry<ConfiguredFeature<?, ?>> reg = l.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
            var cf = reg.get(k);
            if (cf != null) cf.place(l, l.getChunkSource().getGenerator(), l.random, up);
            return;
        }
        if (g < 0.35) deco = Blocks.GRASS.defaultBlockState();
        else if (g < 0.45) deco = Blocks.FERN.defaultBlockState();
        else if (g < 0.50) deco = new Block[]{Blocks.POPPY, Blocks.DANDELION, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER, Blocks.ALLIUM, Blocks.PINK_TULIP}[RND.nextInt(7)].defaultBlockState();
        else if (g < 0.52) deco = Blocks.AZALEA.defaultBlockState();
        if (deco != null) l.setBlock(up, deco, 2);
        if (RND.nextInt(25) == 0) Vfx.p(l, ModParticles.PETAL.get(), x + 0.5, y + 1.5, z + 0.5, 3, 0.5, 0.6, 0.5, 0.01);
    }

    /* ───────── all creatures turn hostile ───────── */
    protected void rageTick(ServerLevel l) {
        if (phase() < 2) return;
        if (tickCount % 20 == 0) {
            rageList.clear();
            for (Mob m : l.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(48, 24, 48), e -> !(e instanceof BossBase) && !(e instanceof WoolSpiritEntity) && !(e instanceof GreatSheepEntity)
                    && !(e instanceof TamableAnimal ta && ta.getOwnerUUID() != null))) rageList.add(m);
        }
        for (Mob m : rageList) {
            if (!m.isAlive()) continue;
            LivingEntity victim = isWrath() ? this : (getTarget() instanceof Player p ? nearestPlayer(l, m) : null);
            if (victim == null) continue;
            if (m instanceof Enemy) { if (m.getTarget() != victim && tickCount % 20 == 0) m.setTarget(victim); continue; }
            if (m.getTarget() != victim && tickCount % 20 == 0 && m.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE)) m.setTarget(victim);
            if (tickCount % 4 == 0) {
                m.getNavigation().moveTo(victim, 1.5);
                m.getLookControl().setLookAt(victim);
                double reach = victim.getBbWidth() * 0.5 + m.getBbWidth() * 0.5 + 1.2;
                if (Math.hypot(victim.getX() - m.getX(), victim.getZ() - m.getZ()) < reach && Math.abs(victim.getY() - m.getY()) < 3 && m.tickCount % 8 == 0) {
                    victim.invulnerableTime = 0;
                    victim.hurt(damageSources().mobAttack(m), 2f);
                    Vfx.p(l, ModParticles.SPARK_RED.get(), m.getX(), m.getY() + 0.8, m.getZ(), 3, 0.2, 0.2, 0.2, 0.1);
                }
            }
        }
    }
    private Player nearestPlayer(ServerLevel l, Mob m) {
        Player best = null; double bd = 1e9;
        for (ServerPlayer p : l.players()) { if (!isFoe(p)) continue; double d = p.distanceToSqr(m); if (d < bd) { bd = d; best = p; } }
        return best;
    }

    /* ───────── death sequence ───────── */
    @Override public void die(DamageSource s) {
        super.die(s);
        if (!level().isClientSide) setAction(A_DEATH);
    }
    @Override protected void tickDeath() {
        deathTime++;
        setDeltaMovement(0, isNoGravity() ? 0 : getDeltaMovement().y, 0);
        if (level().isClientSide || !(level() instanceof ServerLevel sl)) return;
        setAction(A_DEATH);
        onDeathTick(sl, deathTime);
        if (deathTime >= deathLength()) { onDeathEnd(sl); remove(RemovalReason.KILLED); }
    }
    @Override protected float getSoundVolume() { return 4f; }

    /* ───────── GeckoLib ───────── */
    @Override public void registerControllers(AnimatableManager.ControllerRegistrar c) {
        c.add(new AnimationController<>(this, "main", 5, st -> {
            int a = getAction();
            String n;
            if (isDeadOrDying() || a == A_DEATH) return st.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation." + modelId() + ".death"));
            if (a == A_INTRO) return st.setAndContinue(RawAnimation.begin().thenPlayAndHold("animation." + modelId() + ".intro"));
            n = a == 0 ? (st.isMoving() ? "walk" : "idle") : ACT[a];
            return st.setAndContinue(RawAnimation.begin().thenLoop("animation." + modelId() + "." + n));
        }));
    }
    @Override public AnimatableInstanceCache getAnimatableInstanceCache() { return cache; }
    @Override public int getMaxHeadYRot() { return 90; }
}
