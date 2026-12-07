package com.forgottenguardian;

import com.forgottenguardian.entity.BossBase;
import com.forgottenguardian.entity.GreatSheepEntity;
import com.forgottenguardian.entity.WoolSpiritEntity;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Say;
import com.forgottenguardian.util.Scheduler;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.*;
import java.util.function.Predicate;

/** The Twelve Hands. Used by the relic (players) and by the True Guardian (boss). */
public final class Powers {
    public static final String[] NAMES = {
            "เปลวสุริยา", "สายฟ้าฟาด", "น้ำแข็งนิรันดร์", "พสุธาคำราม", "สายลมพิฆาต", "แสงศักดิ์สิทธิ์",
            "เงาลวง", "ป่าพิทักษ์", "กาลเวลาหยุดนิ่ง", "ฝนดาวตก", "ทำลายล้าง", "เรียกวิญญาณ"};
    public static final int[] COOLDOWN = {120, 100, 140, 120, 60, 400, 80, 240, 300, 300, 160, 400};
    private static final Map<UUID, long[]> CD = new HashMap<>();
    private static final Random RND = new Random();

    /* ───────── helpers ───────── */
    public static DamageSource src(LivingEntity c) {
        return new DamageSource(c.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(GuardianMod.POWER_DAMAGE), c, c);
    }
    public static void hurt(LivingEntity c, LivingEntity t, float d) { t.invulnerableTime = 0; t.hurt(src(c), d); }
    public static boolean playerFoe(LivingEntity caster, LivingEntity e) {
        if (e == caster || !e.isAlive() || e instanceof Player || e instanceof GreatSheepEntity) return false;
        if (e instanceof TamableAnimal t && t.getOwnerUUID() != null) return false;
        if (e instanceof WoolSpiritEntity w && w.isAllied()) return false;
        return e instanceof Enemy || e instanceof BossBase || (e instanceof Mob m && m.getTarget() == caster);
    }
    public static boolean isModWeapon(DamageSource s) {
        if (s.is(GuardianMod.POWER_DAMAGE)) return true;
        var d = s.getDirectEntity();
        if (d != null && d.getPersistentData().getBoolean("fg_chosen")) return true;
        if (d instanceof LivingEntity le && d == s.getEntity()) {
            var i = le.getMainHandItem().getItem();
            return i == ModItems.CHOSEN_SWORD.get() || i == ModItems.FUTURE_BLADE.get();
        }
        return false;
    }
    public static List<LivingEntity> foes(ServerLevel l, LivingEntity c, Vec3 ctr, double r, Predicate<LivingEntity> f) {
        List<LivingEntity> list = l.getEntitiesOfClass(LivingEntity.class, new AABB(ctr, ctr).inflate(r, Math.max(r, 6), r),
                e -> e != c && e.isAlive() && e.position().distanceToSqr(ctr) <= r * r && f.test(e));
        list.sort(Comparator.comparingDouble(e -> e.distanceToSqr(ctr)));
        return list;
    }
    public static void knock(LivingEntity t, Vec3 from, double h, double v) {
        Vec3 d = t.position().subtract(from); d = new Vec3(d.x, 0, d.z);
        d = d.lengthSqr() < 1e-4 ? new Vec3(RND.nextDouble() - .5, 0, RND.nextDouble() - .5).normalize() : d.normalize();
        t.setDeltaMovement(d.x * h, v, d.z * h); t.hurtMarked = true;
    }
    public static boolean grief(ServerLevel l) { return l.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING); }
    public static void destroy(ServerLevel l, Vec3 c, double r, boolean doIt) {
        if (!doIt || !grief(l)) return;
        int n = 0, ri = (int) Math.ceil(r);
        BlockPos b = BlockPos.containing(c);
        for (int x = -ri; x <= ri; x++) for (int y = -ri; y <= ri; y++) for (int z = -ri; z <= ri; z++) {
            if (x * x + y * y + z * z > r * r || n > 500) continue;
            BlockPos p = b.offset(x, y, z);
            BlockState s = l.getBlockState(p);
            if (s.isAir() || s.getDestroySpeed(l, p) < 0 || s.getDestroySpeed(l, p) > 60 || s.getFluidState().isSource()) continue;
            l.destroyBlock(p, false); n++;
        }
    }
    static Vec3 aimDir(LivingEntity c, LivingEntity aim) {
        if (c instanceof Player || aim == null) return c.getLookAngle();
        return aim.position().add(0, aim.getBbHeight() * 0.5, 0).subtract(c.getEyePosition()).normalize();
    }
    static void pillar(ServerLevel l, Vec3 base, double h, ParticleOptions o, ParticleOptions o2) {
        for (double y = 0; y < h; y += 1.0) { Vfx.p(l, o, base.x, base.y + y, base.z, 2, 0.4, 0.2, 0.4, 0.02); if (y % 3 < 1) Vfx.p(l, o2, base.x, base.y + y, base.z, 1, 0.3, 0.1, 0.3, 0.05); }
    }
    static void ringExpand(ServerLevel l, Vec3 c, double maxR, int ticks, ParticleOptions a, ParticleOptions b) {
        int[] k = {0};
        Scheduler.repeat(0, () -> {
            double r = maxR * (++k[0]) / ticks;
            Vfx.ring(l, a, c.add(0, 0.2, 0), r, Math.min(90, (int) (r * 5) + 12), 0.04);
            Vfx.ring(l, b, c.add(0, 0.4, 0), r * 0.9, Math.min(40, (int) (r * 2) + 6), 0.02);
            return k[0] >= ticks;
        });
    }

    /* ───────── player entry points ───────── */
    public static void playerPress(ServerPlayer p, int id) {
        if (id < 0 || id > 12) return;
        ServerLevel l = p.serverLevel();
        long now = l.getGameTime();
        long[] cd = CD.computeIfAbsent(p.getUUID(), k -> new long[13]);
        if (id == 12) {
            if (!ModItems.wears(p, false)) return;
            if (now < cd[12]) return;
            cd[12] = now + 14;
            armorBlast(l, p);
            return;
        }
        boolean holds = p.getMainHandItem().is(ModItems.TWELVE_HANDS.get()) || p.getOffhandItem().is(ModItems.TWELVE_HANDS.get());
        if (!holds) { Say.bar(p, Component.literal("ต้องถือพลังแห่งสิบสองกรไว้ในมือ").withStyle(ChatFormatting.RED)); return; }
        if (now < cd[id]) { Say.bar(p, Component.literal("มือที่ " + (id + 1) + " · " + NAMES[id] + " — รออีก " + (cd[id] - now) / 20 + " วินาที").withStyle(ChatFormatting.GRAY)); return; }
        cd[id] = now + COOLDOWN[id] / (p.getAbilities().instabuild ? 4 : 1);
        Say.bar(p, Say.gradient("✦ มือที่ " + (id + 1) + " · " + NAMES[id] + " ✦", 0xFFE08A, 0xFF6A8A, true));
        cast(id, p, e -> playerFoe(p, e), 45f, 1f, null, false);
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
    }

    public static void armorBlast(ServerLevel l, ServerPlayer p) {
        Vec3 o = p.getEyePosition(), d = p.getLookAngle();
        Vec3 end = o.add(d.scale(60));
        HitResult hr = l.clip(new ClipContext(o, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hr.getType() != HitResult.Type.MISS) end = hr.getLocation();
        Vfx.line(l, ModParticles.GLOW_CYAN.get(), o.add(d), end, 0.6, 0.12);
        Vfx.line(l, ModParticles.SPARK_CYAN.get(), o.add(d), end, 1.4, 0.2);
        Vfx.line(l, ModParticles.GLOW_WHITE.get(), o.add(d), end, 0.5, 0.0);
        Vfx.p(l, ModParticles.GLOW_CYAN.get(), end.x, end.y, end.z, 30, 1, 1, 1, 0.3);
        Vfx.ring(l, ModParticles.SPARK_CYAN.get(), end, 2, 20, 0.2);
        Vfx.sound(l, ModSounds.WHOOSH.get(), p.position(), 1.5f, 1.6f);
        Vfx.sound(l, SoundEvents.GENERIC_EXPLODE, end, 1f, 1.5f);
        Vec3 fo = o, fe = end;
        for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, new AABB(o, end).inflate(3), x -> playerFoe(p, x))) {
            if (e.getBoundingBox().inflate(1.2).clip(fo, fe).isPresent()) hurt(p, e, 70);
        }
    }

    public static void judgmentWave(ServerLevel l, Player p) {
        Vec3 o = p.position().add(0, 1.0, 0);
        Vec3 d = p.getLookAngle(); Vec3 flat = new Vec3(d.x, 0, d.z).normalize();
        Vec3 side = new Vec3(-flat.z, 0, flat.x);
        for (int k = 1; k <= 24; k += 1) {
            double w = 1.5 + k * 0.28;
            for (int j = -8; j <= 8; j++) {
                double t = j / 8.0;
                Vec3 q = o.add(flat.scale(k + (1 - t * t) * 2.5)).add(side.scale(t * w));
                int delay = k / 2;
                final Vec3 qq = q; final int kk = k; final double tt = t;
                Scheduler.later(delay, () -> {
                    Vfx.p(l, ModParticles.GLOW_CYAN.get(), qq.x, qq.y, qq.z, 1, 0.05, 0.05, 0.05, 0.0);
                    if (Math.abs(tt) > 0.8 || kk % 5 == 0) Vfx.p(l, ModParticles.SPARK_GOLD.get(), qq.x, qq.y, qq.z, 1, 0.1, 0.1, 0.1, 0.02);
                });
            }
        }
        Vfx.sound(l, ModSounds.WHOOSH.get(), p.position(), 1.6f, 0.8f);
        Vfx.sound(l, ModSounds.GONG.get(), p.position(), 1.0f, 1.6f);
        for (LivingEntity e : foes(l, p, p.position(), 26, x -> playerFoe(p, x))) {
            Vec3 to = e.position().subtract(p.position()); Vec3 th = new Vec3(to.x, 0, to.z);
            if (th.length() < 2 || th.normalize().dot(flat) > 0.8) { hurt(p, e, 80); knock(e, p.position(), 1.6, 0.4); }
        }
    }

    /* ───────── The Twelve Hands ───────── */
    public static void cast(int hand, LivingEntity c, Predicate<LivingEntity> foe, float dmg, float sc, LivingEntity aim, boolean grief) {
        ServerLevel l = (ServerLevel) c.level();
        boolean boss = c instanceof BossBase;
        Vec3 pos = c.position();
        Vec3 mid = pos.add(0, c.getBbHeight() * (boss ? 0.45 : 0.5), 0);
        switch (hand) {
            case 0 -> { // Solar flame
                double R = 12 * sc;
                if (boss) {
                    for (LivingEntity t : foes(l, c, pos, 70, foe).stream().limit(6).toList()) {
                        Vec3 b = t.position();
                        int[] k = {0};
                        Scheduler.repeat(0, () -> {
                            if (k[0]++ < 24) { Vfx.ring(l, ModParticles.GLOW_RED.get(), b, 3.5 * (1 - k[0] / 26.0) + 0.5, 14, 0); return false; }
                            pillar(l, b, 18, ModParticles.GLOW_GOLD.get(), ParticleTypes.FLAME);
                            Vfx.ring(l, ModParticles.SPARK_GOLD.get(), b, 1, 16, 0.4);
                            Vfx.sound(l, SoundEvents.FIRECHARGE_USE, b, 2f, 0.6f);
                            for (LivingEntity v : foes(l, c, b, 4, foe)) { hurt(c, v, dmg * 1.3f); v.setSecondsOnFire(8); }
                            destroy(l, b, 2, grief);
                            return true;
                        });
                    }
                } else {
                    ringExpand(l, pos, R, 8, ModParticles.GLOW_GOLD.get(), ModParticles.GLOW_RED.get());
                    Vfx.p(l, ParticleTypes.FLAME, mid.x, mid.y, mid.z, 80, R * 0.4, 1, R * 0.4, 0.1);
                    for (LivingEntity t : foes(l, c, pos, R, foe)) { hurt(c, t, dmg); t.setSecondsOnFire(10); knock(t, pos, 1.0, 0.3); }
                }
                Vfx.sound(l, SoundEvents.BLAZE_SHOOT, pos, 2f * sc, 0.6f);
                Vfx.sound(l, ModSounds.GONG.get(), pos, 1.5f * sc, 1.3f);
            }
            case 1 -> { // Thunder
                for (LivingEntity t : foes(l, c, pos, 32 * sc, foe).stream().limit(boss ? 9 : 8).toList()) {
                    Vec3 b = t.position();
                    Scheduler.later(RND.nextInt(10), () -> {
                        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(l);
                        if (bolt != null) { bolt.moveTo(b.x, b.y, b.z); bolt.setVisualOnly(true); l.addFreshEntity(bolt); }
                        pillar(l, b, 24, ModParticles.GLOW_VIOLET.get(), ModParticles.SPARK_CYAN.get());
                        if (t.isAlive()) { hurt(c, t, dmg * 1.4f); t.setSecondsOnFire(3); }
                        for (LivingEntity v : foes(l, c, b, 3.5, foe)) if (v != t) hurt(c, v, dmg * 0.8f);
                    });
                }
                Vfx.sound(l, SoundEvents.LIGHTNING_BOLT_THUNDER, pos, 4f, 1f);
            }
            case 2 -> { // Frost
                double R = 14 * sc;
                ringExpand(l, pos, R, 10, ModParticles.GLOW_CYAN.get(), ModParticles.GLOW_WHITE.get());
                Vfx.p(l, ParticleTypes.SNOWFLAKE, mid.x, mid.y, mid.z, 150, R * 0.5, 2, R * 0.5, 0.05);
                for (LivingEntity t : foes(l, c, pos, R, foe)) {
                    hurt(c, t, dmg * 0.8f);
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 140, 4));
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 140, 1));
                    t.setTicksFrozen(t.getTicksRequiredToFreeze() + 200);
                }
                Vfx.sound(l, SoundEvents.GLASS_BREAK, pos, 3f, 0.5f);
                Vfx.sound(l, ModSounds.CHIME.get(), pos, 2f, 0.7f);
            }
            case 3 -> { // Earth
                double R = 10 * sc;
                ringExpand(l, pos, R, 8, ModParticles.GLOW_GOLD.get(), ModParticles.GLOW_GREEN.get());
                BlockState below = l.getBlockState(BlockPos.containing(pos).below());
                ParticleOptions bp = new BlockParticleOption(ParticleTypes.BLOCK, below.isAir() ? Blocks.DIRT.defaultBlockState() : below);
                Vfx.p(l, bp, pos.x, pos.y + 0.3, pos.z, 120, R * 0.4, 0.4, R * 0.4, 0.4);
                Vfx.sound(l, ModSounds.BOOM.get(), pos, 3f, 1f);
                if (c instanceof Player) Net.fx(l, pos, 40, 0, 0.5f, 10);
                for (LivingEntity t : foes(l, c, pos, R, foe)) { hurt(c, t, dmg); knock(t, pos, 0.8, 1.1); }
                destroy(l, pos.add(0, -1, 0), 3 * sc, grief);
            }
            case 4 -> { // Wind dash
                Vec3 dir = aimDir(c, aim); Vec3 flat = boss ? dir : new Vec3(dir.x, Math.max(-0.2, Math.min(0.4, dir.y)), dir.z).normalize();
                int[] k = {0};
                if (c instanceof Player p) p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 14, 4, false, false));
                Vfx.sound(l, ModSounds.WHOOSH.get(), pos, 2f, 1.3f);
                Set<UUID> hit = new HashSet<>();
                Scheduler.repeat(0, () -> {
                    if (!c.isAlive() || k[0]++ >= (boss ? 10 : 6)) return true;
                    c.setDeltaMovement(flat.scale(boss ? 3.2 : 2.6)); c.hurtMarked = true; c.fallDistance = 0;
                    Vec3 q = c.position().add(0, c.getBbHeight() * 0.5, 0);
                    Vfx.p(l, ModParticles.GLOW_CYAN.get(), q.x, q.y, q.z, 8, 0.4 * sc, 0.6 * sc, 0.4 * sc, 0.02);
                    Vfx.p(l, ParticleTypes.CLOUD, q.x, q.y, q.z, 6, 0.4 * sc, 0.4 * sc, 0.4 * sc, 0.05);
                    Vfx.p(l, ModParticles.SPARK_CYAN.get(), q.x, q.y, q.z, 4, 0.5 * sc, 0.5 * sc, 0.5 * sc, 0.2);
                    for (LivingEntity t : foes(l, c, q, 3.5 * sc, foe)) if (hit.add(t.getUUID())) { hurt(c, t, dmg); knock(t, q, 1.2, 0.5); }
                    destroy(l, q, 2.0 * sc, grief);
                    return false;
                });
            }
            case 5 -> { // Light
                if (c instanceof Player p) {
                    p.setHealth(p.getMaxHealth()); p.getFoodData().setFoodLevel(20);
                    for (MobEffectInstance e : new ArrayList<>(p.getActiveEffects())) if (!e.getEffect().isBeneficial()) p.removeEffect(e.getEffect());
                    p.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 9));
                    for (Player o : l.players()) if (o != p && o.distanceToSqr(p) < 400) { o.heal(40); o.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 3)); }
                } else c.heal(c.getMaxHealth() * 0.02f);
                pillar(l, pos, 14 * sc, ModParticles.GLOW_WHITE.get(), ModParticles.SPARK_GOLD.get());
                ringExpand(l, pos, 14 * sc, 10, ModParticles.GLOW_WHITE.get(), ModParticles.GLOW_GOLD.get());
                Vfx.sound(l, ModSounds.CHIME.get(), pos, 3f, 1.0f);
                for (LivingEntity t : foes(l, c, pos, 26 * sc, foe).stream().limit(8).toList()) {
                    Vec3 b = t.position();
                    int[] k = {0};
                    Scheduler.repeat(0, () -> {
                        if (k[0]++ < 16) { Vfx.ring(l, ModParticles.GLOW_WHITE.get(), b, 2.6 * (1 - k[0] / 18.0) + .3, 10, 0); return false; }
                        pillar(l, b, 22, ModParticles.GLOW_WHITE.get(), ModParticles.SPARK_GOLD.get());
                        for (LivingEntity v : foes(l, c, b, 3, foe)) hurt(c, v, dmg * 1.2f);
                        return true;
                    });
                }
            }
            case 6 -> { // Shadow
                Vec3 to;
                Vfx.p(l, ModParticles.GLOW_VIOLET.get(), mid.x, mid.y, mid.z, 50, 0.6 * sc, 1 * sc, 0.6 * sc, 0.1);
                for (LivingEntity t : foes(l, c, pos, 10 * sc, foe)) t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                if (boss && aim != null) {
                    Vec3 back = aim.getLookAngle().multiply(1, 0, 1).normalize().scale(-4 * sc);
                    to = aim.position().add(back);
                } else {
                    Vec3 o = c.getEyePosition(), d = c.getLookAngle();
                    HitResult hr = l.clip(new ClipContext(o, o.add(d.scale(40)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, c));
                    to = hr.getType() == HitResult.Type.MISS ? o.add(d.scale(40)) : hr.getLocation().subtract(d.scale(1.2));
                    to = to.subtract(0, c.getEyeHeight(), 0);
                }
                if (c instanceof ServerPlayer sp) sp.connection.teleport(to.x, to.y, to.z, sp.getYRot(), sp.getXRot());
                else c.teleportTo(to.x, to.y, to.z);
                Vfx.line(l, ModParticles.GLOW_VIOLET.get(), mid, to.add(0, c.getBbHeight() * 0.5, 0), 0.8, 0.1);
                Vfx.p(l, ModParticles.GLOW_VIOLET.get(), to.x, to.y + c.getBbHeight() * .5, to.z, 50, 0.6 * sc, 1 * sc, 0.6 * sc, 0.1);
                Vfx.sound(l, SoundEvents.ENDERMAN_TELEPORT, to, 2f, 0.6f);
                for (LivingEntity t : foes(l, c, to, 6 * sc, foe)) { hurt(c, t, dmg); knock(t, to, 1.0, 0.4); }
                if (c instanceof Player p) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 60, 0, false, false));
            }
            case 7 -> { // Forest
                double R = 14 * sc;
                Vfx.p(l, ModParticles.GLOW_GREEN.get(), mid.x, mid.y, mid.z, 80, R * 0.3, 1.5, R * 0.3, 0.05);
                Vfx.p(l, ModParticles.PETAL.get(), mid.x, mid.y + 3, mid.z, 80, R * 0.4, 3, R * 0.4, 0.02);
                ringExpand(l, pos, R, 10, ModParticles.GLOW_GREEN.get(), ModParticles.PETAL.get());
                for (LivingEntity t : foes(l, c, pos, R, foe)) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 120, 9));
                    t.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 2));
                    hurt(c, t, dmg * 0.6f);
                    Vec3 b = t.position(); pillar(l, b, 5, ModParticles.GLOW_GREEN.get(), ParticleTypes.COMPOSTER);
                }
                if (c instanceof Player) {
                    ((LivingEntity) c).heal(20);
                    BlockPos bp = c.blockPosition();
                    for (int i = 0; i < 30; i++) BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), l, bp.offset(RND.nextInt(25) - 12, RND.nextInt(3) - 1, RND.nextInt(25) - 12));
                }
                Vfx.sound(l, SoundEvents.AZALEA_LEAVES_BREAK, pos, 3f, 0.6f);
            }
            case 8 -> { // Time
                double R = 26 * sc;
                ringExpand(l, pos, R, 14, ModParticles.GLOW_VIOLET.get(), ModParticles.SPARK_GOLD.get());
                Vfx.p(l, ParticleTypes.ENCHANT, mid.x, mid.y, mid.z, 150, R * 0.3, 2, R * 0.3, 0.8);
                for (LivingEntity t : foes(l, c, pos, R, foe)) {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 160, 7));
                    t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 3));
                    t.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 160, 3));
                    t.addEffect(new MobEffectInstance(MobEffects.GLOWING, 160, 0));
                    t.setDeltaMovement(0, 0, 0); t.hurtMarked = true;
                }
                if (c instanceof Player p) { p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 5)); p.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, 200, 5)); }
                Vfx.sound(l, ModSounds.GONG.get(), pos, 3f, 0.5f);
                Vfx.sound(l, SoundEvents.BELL_RESONATE, pos, 3f, 0.5f);
            }
            case 9 -> { // Star rain
                List<LivingEntity> list = foes(l, c, pos, 40 * sc, foe);
                int n = boss ? 16 : 14;
                for (int i = 0; i < n; i++) {
                    Vec3 P;
                    if (!list.isEmpty() && i % 3 != 2) P = list.get(i % list.size()).position().add(RND.nextGaussian() * 1.5, 0, RND.nextGaussian() * 1.5);
                    else P = pos.add((RND.nextDouble() - .5) * 36 * sc, 0, (RND.nextDouble() - .5) * 36 * sc);
                    Vec3 target = new Vec3(P.x, l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, (int) P.x, (int) P.z), P.z);
                    if (Math.abs(target.y - pos.y) > 20) target = new Vec3(P.x, pos.y, P.z);
                    final Vec3 T = target;
                    int[] k = {0};
                    Scheduler.repeat(i * 3, () -> {
                        double f = 1 - k[0] / 14.0;
                        Vec3 q = T.add(14 * f, 34 * f, 8 * f);
                        Vfx.p(l, ModParticles.GLOW_RED.get(), q.x, q.y, q.z, 3, 0.2, 0.2, 0.2, 0.02);
                        Vfx.p(l, ParticleTypes.FLAME, q.x, q.y, q.z, 2, 0.2, 0.2, 0.2, 0.02);
                        Vfx.p(l, ModParticles.SPARK_GOLD.get(), q.x, q.y, q.z, 1, 0.2, 0.2, 0.2, 0.05);
                        if (++k[0] <= 14) return false;
                        Vfx.p(l, ParticleTypes.EXPLOSION, T.x, T.y + 1, T.z, 4, 1.5, 0.5, 1.5, 0);
                        Vfx.ring(l, ModParticles.GLOW_GOLD.get(), T.add(0, .3, 0), 2, 20, 0.35);
                        Vfx.p(l, ModParticles.SPARK_RED.get(), T.x, T.y + 1, T.z, 25, 0.3, 0.3, 0.3, 0.5);
                        Vfx.sound(l, SoundEvents.GENERIC_EXPLODE, T, 2.5f, 0.7f);
                        for (LivingEntity v : foes(l, c, T, 5.5 * Math.min(sc, 1.5f), foe)) { hurt(c, v, dmg * 1.1f); knock(v, T, 0.9, 0.6); v.setSecondsOnFire(4); }
                        destroy(l, T, 3, grief);
                        return true;
                    });
                }
            }
            case 10 -> { // Annihilation beam
                Vec3 o0 = boss ? mid : c.getEyePosition().subtract(0, 0.3, 0);
                Vec3 d0 = aimDir(c, aim);
                int N = boss ? 40 : 22;
                double len = 60 * sc;
                int[] k = {0};
                Vfx.sound(l, ModSounds.ROAR.get(), pos, 3f, 1.4f);
                Scheduler.repeat(0, () -> {
                    if (!c.isAlive() || k[0] >= N) return true;
                    Vec3 d = boss ? d0.yRot((float) (-0.7 + 1.4 * k[0] / N)) : c.getLookAngle();
                    Vec3 o = boss ? o0 : c.getEyePosition().subtract(0, 0.3, 0);
                    Vec3 end = o.add(d.scale(len));
                    for (double t = 1; t < len; t += 1.1) {
                        Vec3 q = o.add(d.scale(t));
                        Vfx.p(l, ModParticles.GLOW_RED.get(), q.x, q.y, q.z, 1, 0.3 * sc, 0.3 * sc, 0.3 * sc, 0);
                        Vfx.p(l, ModParticles.GLOW_WHITE.get(), q.x, q.y, q.z, 1, 0.1, 0.1, 0.1, 0);
                        if (t % 4 < 1.2) Vfx.p(l, ModParticles.SPARK_RED.get(), q.x, q.y, q.z, 1, 0.5 * sc, 0.5 * sc, 0.5 * sc, 0.1);
                    }
                    if (k[0] % 4 == 0) {
                        for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(o, end).inflate(3 * sc), x -> x != c && foe.test(x)))
                            if (t.getBoundingBox().inflate(1.2 * sc).clip(o, end).isPresent()) hurt(c, t, dmg * 0.55f);
                        if (boss) for (double t = 3; t < len; t += 6) destroy(l, o.add(d.scale(t)), 2.4, grief);
                    }
                    k[0]++;
                    return false;
                });
            }
            case 11 -> { // Summon spirits
                int n = boss ? 5 : 4;
                for (int i = 0; i < n; i++) {
                    double a = i * Math.PI * 2 / n;
                    Vec3 sp = pos.add(Math.cos(a) * 4 * Math.min(sc, 1.6f), 0, Math.sin(a) * 4 * Math.min(sc, 1.6f));
                    WoolSpiritEntity s = ModEntities.WOOL_SPIRIT.get().create(l);
                    if (s == null) continue;
                    s.moveTo(sp.x, sp.y, sp.z, (float) (a * 57.3), 0);
                    s.setOwner(c.getUUID(), c instanceof Player);
                    l.addFreshEntity(s);
                    Vfx.p(l, ModParticles.GLOW_CYAN.get(), sp.x, sp.y + 1, sp.z, 30, 0.5, 1, 0.5, 0.1);
                    Vfx.ring(l, ModParticles.SPARK_CYAN.get(), sp, 1.5, 16, 0.2);
                }
                Vfx.sound(l, ModSounds.CHIME.get(), pos, 3f, 0.5f);
                Vfx.sound(l, SoundEvents.EVOKER_PREPARE_SUMMON, pos, 3f, 0.8f);
            }
            default -> {}
        }
    }

    /* ───────── Shockwave used by the ultimate ───────── */
    public static void shockwave(ServerLevel l, Vec3 c, double baseY, double maxR, double speed, boolean low, float dmg, Predicate<LivingEntity> foe, LivingEntity caster, boolean grief) {
        double[] r = {2};
        Set<UUID> hit = new HashSet<>();
        ParticleOptions p1 = low ? ModParticles.GLOW_GOLD.get() : ModParticles.GLOW_RED.get();
        ParticleOptions p2 = low ? ModParticles.SPARK_GOLD.get() : ModParticles.SPARK_RED.get();
        Vfx.sound(l, ModSounds.BOOM.get(), c, 8f, low ? 0.8f : 0.6f);
        Scheduler.repeat(0, () -> {
            r[0] += speed;
            int n = (int) Math.min(240, r[0] * 7);
            for (int i = 0; i < n; i++) {
                double a = i * Math.PI * 2 / n;
                double x = c.x + Math.cos(a) * r[0], z = c.z + Math.sin(a) * r[0];
                double y = l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) x, (int) z);
                if (Math.abs(y - baseY) > 12) y = baseY;
                double h = low ? 0.3 : 2.4;
                Vfx.p(l, p1, x, y + h, z, 1, 0.1, low ? 0.5 : 0.3, 0.1, 0);
                if (i % 3 == 0) Vfx.p(l, p2, x, y + h + (low ? 0.6 : 0), z, 0, Math.cos(a) * 0.3, 0.3, Math.sin(a) * 0.3, 1.0);
            }
            for (LivingEntity t : l.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(r[0] + 4, 20, r[0] + 4), e -> e != caster && foe.test(e))) {
                double d = Math.hypot(t.getX() - c.x, t.getZ() - c.z);
                if (Math.abs(d - r[0]) > 2.2 + speed) continue;
                double rel = t.getY() - baseY;
                boolean hits = low ? rel < 1.05 : rel > 1.0 || t.isFallFlying();
                if (hits && hit.add(t.getUUID())) { hurt(caster, t, dmg); knock(t, c, 1.5, 0.7); }
            }
            return r[0] >= maxR;
        });
    }
}
