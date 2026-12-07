package com.forgottenguardian.entity;

import com.forgottenguardian.*;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Say;
import com.forgottenguardian.util.Scheduler;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Phase 3 – the True Guardian. Twelve hands, floating, fast, extremely durable. */
public class TrueGuardianEntity extends BossBase {
    private int castHand = -1, lastHand = -1, ultDone;
    private static final float[] ULT_AT = {0.75f, 0.5f, 0.25f, 0.1f};
    private static final String[] ULT_LINES = {"พลังทั้งสิบสองกร… จงรวมเป็นหนึ่ง!", "ป่าทั้งผืนเป็นพยาน… ข้าจะไม่ล้ม!", "นี่คือพลังของผู้พิทักษ์ ที่เจ้าไม่เคยได้เห็น!", "ทุกสิ่ง… ทุกลมหายใจ… ข้าจะมอบให้ในครั้งนี้!"};

    public TrueGuardianEntity(EntityType<? extends TrueGuardianEntity> t, Level l) { super(t, l); setNoGravity(true); }
    @Override public int phase() { return 3; }
    @Override public String modelId() { return "true_guardian"; }
    @Override protected int introLength() { return 270; }
    @Override protected int deathLength() { return 260; }
    @Override protected float regenPerSecond() { return 3.0f; }
    @Override protected double terrainMax() { return 52; }
    @Override public Component bossName() { return Say.gradient("❖ ผู้พิทักษ์แท้จริง ❖", 0xFFD7E8, 0xB06CFF, true); }

    @Override protected float adjustDamage(DamageSource s, float a) {
        boolean mod = Powers.isModWeapon(s);
        float e = mod ? a * 0.5f : (a < 4 ? 0.1f : a * 0.08f);
        if (isWrath()) e *= mod ? 0.7f : 0.5f;
        return Math.max(0.1f, Math.min(e, 90f));
    }

    private double groundY(ServerLevel l) {
        double y = l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) getX(), (int) getZ());
        return Math.abs(y - (home != null ? home.y : getY())) > 24 ? (home != null ? home.y : getY()) : y;
    }

    /* ───────── cinematic intro ───────── */
    @Override protected void onIntroTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) {
            Net.fx(l, p, 120, 2, 0, 270); Net.fx(l, p, 120, 0, 0.5f, 60);
            Vfx.sound(l, ModSounds.GONG.get(), p, 12f, 0.5f);
            l.setWeatherParameters(0, 12000, true, true);
        }
        if (t >= 100 && t <= 210 && home != null) setDeltaMovement(0, 0.07, 0); else setDeltaMovement(0, 0, 0);
        double ang = t * 0.25;
        for (int j = 0; j < 3; j++) {
            double a = ang + j * 2.09, r = 14 * (1 - Math.min(1, t / 200.0)) + 3;
            Vfx.p(l, j == 0 ? ModParticles.GLOW_GOLD.get() : j == 1 ? ModParticles.GLOW_RED.get() : ModParticles.GLOW_VIOLET.get(), p.x + Math.cos(a) * r, p.y + 2 + (t % 60) * 0.25, p.z + Math.sin(a) * r, 2, 0.1, 0.1, 0.1, 0);
        }
        if (t % 4 == 0) Vfx.p(l, ModParticles.PETAL.get(), p.x, p.y + 12, p.z, 5, 8, 3, 8, 0.02);
        if (t == 20) { say("ป่า… ยังจำเจ้าได้ ผู้ที่ลืมข้าไปแล้ว"); Vfx.sound(l, ModSounds.CHIME.get(), p, 8f, 0.6f); }
        if (t == 70) say("ร่างแกะ… ร่างยักษ์… ล้วนเป็นแค่เปลือกที่ข้าสวมไว้เพื่อรอเจ้า");
        if (t == 110) {
            Net.fx(l, p, 120, 1, 1f, 40); Vfx.sound(l, ModSounds.BOOM.get(), p, 12f, 0.6f);
            for (int i = 0; i < 12; i++) { double a = i * Math.PI / 6; Vfx.ring(l, ModParticles.SPARK_GOLD.get(), p.add(0, 1 + i * 1.2, 0), 2 + i * 0.5, 24, 0.3); }
        }
        if (t >= 120 && t <= 200 && t % 3 == 0) { // magic circle drawn in the air behind the guardian
            Vec3 f = Vec3.directionFromRotation(0, getYRot()).scale(-6);
            Vec3 cen = p.add(f).add(0, 9, 0);
            Vec3 side = new Vec3(-f.z, 0, f.x).normalize();
            for (int i = 0; i < 40; i++) {
                double a = i * Math.PI * 2 / 40 + t * 0.03;
                Vec3 q = cen.add(side.scale(Math.cos(a) * 8)).add(0, Math.sin(a) * 8, 0);
                Vfx.p(l, ModParticles.GLOW_RED.get(), q.x, q.y, q.z, 1, 0.05, 0.05, 0.05, 0);
            }
        }
        if (t == 150) {
            say("ข้าคือผู้พิทักษ์แท้จริง ผู้ถือสิบสองกรแห่งป่าโบราณ!");
            Say.title(l, p, 120, Say.gradient("ผู้พิทักษ์แท้จริง", 0xFFD7E8, 0xB06CFF, true), Component.literal("สิบสองกรแห่งป่าโบราณ ตื่นแล้ว").withStyle(net.minecraft.ChatFormatting.LIGHT_PURPLE), 10, 70, 30);
        }
        if (t >= 195 && t <= 240 && t % 4 == 0) {
            int k = (t - 195) / 4;
            ParticleOptions[] cols = {ModParticles.GLOW_RED.get(), ModParticles.GLOW_GOLD.get(), ModParticles.GLOW_GREEN.get(), ModParticles.GLOW_CYAN.get(), ModParticles.GLOW_VIOLET.get(), ModParticles.GLOW_WHITE.get()};
            for (int s : new int[]{-1, 1}) {
                double a = k * 0.4;
                Vec3 q = p.add(s * (4 + k * 0.6), 9 + Math.sin(a) * 4, 0);
                Vfx.p(l, cols[k % 6], q.x, q.y, q.z, 14, 0.5, 0.5, 0.5, 0.15);
                Vfx.p(l, ModParticles.SPARK_GOLD.get(), q.x, q.y, q.z, 8, 0.3, 0.3, 0.3, 0.4);
            }
        }
        if (t == 210) { Vfx.sound(l, ModSounds.ROAR.get(), p, 12f, 0.7f); Net.fx(l, p, 120, 0, 2f, 50); Net.fx(l, p, 120, 1, 1f, 30); }
        if (t == 245) say("จงจดจำนามนี้… ก่อนที่เจ้าจะสิ้นลม!");
        if (t == 268) { Vfx.sound(l, ModSounds.GONG.get(), p, 12f, 0.8f); Vfx.ring(l, ModParticles.SPARK_RED.get(), p, 2, 80, 1.0); }
    }

    /* ───────── combat ───────── */
    @Override protected void bossTick(ServerLevel l, LivingEntity t) {
        thresholds(new String[]{"ดีมาก… ข้าไม่ได้เจอคู่ต่อสู้เช่นนี้มานาน", "เจ้าทำให้ข้าต้องจริงจัง!", "ข้าจะไม่ถูกลืมอีก… ไม่มีวัน!", "…ทำไม… ทำไมเจ้าถึงไม่หยุดสักที"}, new float[]{0.85f, 0.6f, 0.35f, 0.12f});
        if (cooldown > 0) cooldown--;
        Vec3 p = position();
        // ambient aura
        if (tickCount % 3 == 0) {
            double a = tickCount * 0.15;
            Vfx.p(l, ModParticles.GLOW_GOLD.get(), p.x + Math.cos(a) * 5, p.y + 6 + Math.sin(a * 2) * 4, p.z + Math.sin(a) * 5, 1, 0.1, 0.1, 0.1, 0);
            Vfx.p(l, ModParticles.PETAL.get(), p.x, p.y + 10, p.z, 1, 5, 4, 5, 0.01);
            if (tickCount % 6 == 0) Vfx.p(l, ModParticles.GLOW_RED.get(), p.x + Math.cos(-a) * 6, p.y + 10 + Math.cos(a) * 3, p.z + Math.sin(-a) * 6, 1, 0.1, 0.1, 0.1, 0);
        }
        float f = getHealth() / getMaxHealth();
        for (int i = 0; i < ULT_AT.length; i++)
            if (f <= ULT_AT[i] && (ultDone & (1 << i)) == 0 && (state == 0 || state == 1)) { ultDone |= 1 << i; state = 2; stateTicks = 0; castHand = i; }
        switch (state) {
            case 0 -> {
                setAction(A_IDLE);
                hover(l, t, 16, 7);
                if (t != null && cooldown == 0) {
                    int h; do { h = RND.nextInt(12); } while (h == lastHand);
                    lastHand = castHand = h; state = 1; stateTicks = 0;
                }
            }
            case 1 -> {
                stateTicks++; setAction(A_CAST);
                if (stateTicks < 18) {
                    setDeltaMovement(getDeltaMovement().scale(0.8));
                    if (t != null) face(t.position());
                    ParticleOptions o = new ParticleOptions[]{ModParticles.GLOW_GOLD.get(), ModParticles.GLOW_RED.get(), ModParticles.GLOW_CYAN.get(), ModParticles.GLOW_VIOLET.get()}[castHand % 4];
                    for (int s : new int[]{-1, 1}) Vfx.p(l, o, p.x + s * 5, p.y + 9, p.z, 4, 0.8, 0.8, 0.8, 0.02);
                    Vfx.p(l, ModParticles.SPARK_GOLD.get(), p.x, p.y + 12, p.z, 2, 2, 1, 2, 0.1);
                }
                if (stateTicks == 18) {
                    if (RND.nextInt(5) == 0) say(handLine(castHand));
                    Vfx.sound(l, ModSounds.GONG.get(), p, 6f, 1.2f);
                    Powers.cast(castHand, this, this::isFoe, 26f * damageMul(), 2.2f, t, true);
                }
                if (stateTicks == 18 && castHand != 4 && castHand != 6) { /* stay */ }
                if (stateTicks > 18 && (castHand == 4)) { /* dash handled by Powers */ }
                else if (stateTicks > 18) setDeltaMovement(getDeltaMovement().scale(0.85));
                if (stateTicks >= 34) { state = 0; cooldown = isWrath() ? 14 : 26; }
            }
            case 2 -> { // gather ALL power
                stateTicks++; setAction(A_ULT_CHARGE);
                setDeltaMovement(getDeltaMovement().scale(0.7));
                if (stateTicks == 1) {
                    say(ULT_LINES[Math.min(castHand, 3)]);
                    Vfx.sound(l, ModSounds.GONG.get(), p, 14f, 0.4f);
                    Net.fx(l, p, 120, 2, 0, 130);
                    Say.title(l, p, 120, Component.literal("☯ ").append(Say.gradient("รวมพลังสิบสองกร", 0xFFE08A, 0xFF4A6A, true)), Component.literal("หลบคลื่นพลัง! กระโดดข้ามคลื่นต่ำ — อยู่ติดพื้นเมื่อคลื่นสูง").withStyle(net.minecraft.ChatFormatting.GRAY), 5, 60, 20);
                }
                if (t != null) face(t.position());
                double prog = Math.min(1.0, stateTicks / 110.0);
                for (int j = 0; j < 14; j++) {
                    double a = stateTicks * 0.32 + j * 0.449;
                    double r = 34 * (1 - prog) + 2;
                    Vec3 q = p.add(Math.cos(a) * r, 8 + Math.sin(a * 0.5 + j) * 5 * (1 - prog) + (j % 4) * 1.2, Math.sin(a) * r);
                    Vec3 v = p.add(0, 9, 0).subtract(q).normalize().scale(0.9 + prog);
                    ParticleOptions o = new ParticleOptions[]{ModParticles.GLOW_GOLD.get(), ModParticles.GLOW_RED.get(), ModParticles.GLOW_VIOLET.get(), ModParticles.SPARK_GOLD.get()}[j % 4];
                    Vfx.p(l, o, q.x, q.y, q.z, 0, v.x, v.y, v.z, 1.0);
                }
                Vfx.p(l, ModParticles.GLOW_WHITE.get(), p.x, p.y + 9, p.z, 3, 1 + prog * 2, 1 + prog * 2, 1 + prog * 2, 0.0);
                if (stateTicks % 10 == 0) Net.fx(l, p, 120, 0, (float) (0.3 + prog * 1.4), 12);
                if (stateTicks % 25 == 0) Vfx.sound(l, ModSounds.DRUM.get(), p, 8f, (float) (0.5 + prog));
                if (stateTicks >= 110) { state = 3; stateTicks = 0; }
            }
            case 3 -> {
                stateTicks++; setAction(A_ULT_RELEASE);
                setDeltaMovement(0, 0, 0);
                if (stateTicks == 1) {
                    Net.fx(l, p, 130, 1, 1f, 40); Net.fx(l, p, 130, 0, 2.5f, 50);
                    Vfx.sound(l, ModSounds.ROAR.get(), p, 14f, 0.6f);
                    double gy = groundY(l);
                    Vec3 c = new Vec3(p.x, gy, p.z);
                    float dmg = 55f * damageMul();
                    Vfx.ring(l, ModParticles.SPARK_GOLD.get(), c, 3, 80, 1.2);
                    Powers.shockwave(l, c, gy, 78, 1.3, true, dmg, this::isFoe, this, true);
                    Scheduler.later(26, () -> { if (isAlive()) Powers.shockwave(l, c, gy, 78, 1.3, false, dmg, this::isFoe, this, true); });
                    Scheduler.later(52, () -> { if (isAlive()) Powers.shockwave(l, c, gy, 78, 1.3, true, dmg, this::isFoe, this, true); });
                    if (isWrath()) Scheduler.later(78, () -> { if (isAlive()) Powers.shockwave(l, c, gy, 78, 1.3, false, dmg, this::isFoe, this, true); });
                    for (int i = 0; i < 6; i++) {
                        final int k = i;
                        Scheduler.later(i * 8, () -> {
                            LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
                            if (b != null) { b.moveTo(c.x + Math.cos(k * 1.05) * 10, c.y, c.z + Math.sin(k * 1.05) * 10); b.setVisualOnly(true); l.addFreshEntity(b); }
                        });
                    }
                }
                if (stateTicks >= (isWrath() ? 100 : 74)) { state = 0; cooldown = 40; }
            }
            default -> state = 0;
        }
    }

    private void hover(ServerLevel l, LivingEntity t, double dist, double height) {
        Vec3 p = position();
        double gy = groundY(l);
        if (t == null) {
            Vec3 d = new Vec3(0, Math.max(0, gy + height - p.y) * 0.1, 0);
            setDeltaMovement(getDeltaMovement().scale(0.8).add(d.scale(0.2)));
            return;
        }
        double th = tickCount * 0.018;
        Vec3 want = new Vec3(t.getX() + Math.cos(th) * dist, Math.max(t.getY() + 3, gy + height), t.getZ() + Math.sin(th) * dist);
        Vec3 diff = want.subtract(p);
        double speed = Math.min(0.95, diff.length() * 0.12);
        Vec3 v = diff.lengthSqr() < 0.01 ? Vec3.ZERO : diff.normalize().scale(speed);
        setDeltaMovement(getDeltaMovement().scale(0.55).add(v.scale(0.45)));
        face(t.position());
    }

    private static String handLine(int h) {
        return new String[]{"เปลวสุริยา — จงมอดไหม้!", "สายฟ้าแห่งป่า — ฟาดลงมา!", "น้ำแข็งนิรันดร์ — หยุดนิ่งเสีย!", "พสุธา — จงคำราม!", "สายลมพิฆาต — เร็วกว่าที่เจ้าคิด!",
                "แสงศักดิ์สิทธิ์ — ชำระล้าง!", "เงาลวง — เจ้าเห็นข้าไหม?", "ป่าพิทักษ์ — จงรัดมัน!", "กาลเวลา — หยุด!", "ดวงดาว — ร่วงหล่น!", "ทำลายล้าง — ไม่เหลือสิ่งใด!", "วิญญาณขนแกะ — มาช่วยข้า!"}[h];
    }

    /* ───────── death & rewards ───────── */
    @Override protected void onDeathTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) {
            say("ข้า… ไม่ได้เกลียดเจ้า… ข้าแค่อยากให้ใครสักคน… จดจำ");
            Net.fx(l, p, 130, 2, 0, 260); Net.fx(l, p, 130, 0, 1.2f, 40);
            Vfx.sound(l, ModSounds.GONG.get(), p, 14f, 0.4f);
        }
        double prog = t / 260.0;
        for (int j = 0; j < 8; j++) {
            double a = t * 0.2 + j * 0.785;
            Vfx.p(l, j % 2 == 0 ? ModParticles.GLOW_GOLD.get() : ModParticles.PETAL.get(), p.x + Math.cos(a) * (8 * (1 - prog) + 1), p.y + (t * 0.08 + j) % 16, p.z + Math.sin(a) * (8 * (1 - prog) + 1), 1, 0.1, 0.1, 0.1, 0.0);
        }
        if (t % 20 == 0) Net.fx(l, p, 130, 0, 0.6f + (float) prog, 10);
        if (t == 90) say("รับพลังสิบสองกรของข้าไป… จงใช้มันปกป้องสิ่งที่ข้าไม่อาจปกป้อง");
        if (t == 160) { Net.fx(l, p, 130, 1, 0.8f, 30); Vfx.sound(l, ModSounds.CHIME.get(), p, 12f, 0.5f); Vfx.ring(l, ModParticles.GLOW_WHITE.get(), p.add(0, 8, 0), 3, 60, 0.9); }
        if (t == 215) say("ลาก่อน… ผู้ที่จดจำข้า");
        if (t >= 225 && t % 3 == 0) {
            Vfx.ring(l, ModParticles.SPARK_GOLD.get(), p.add(0, 9, 0), 1 + (t - 225) * 0.3, 40, 0.8);
        }
        if (t == 255) { Net.fx(l, p, 140, 1, 1f, 60); Vfx.sound(l, ModSounds.BOOM.get(), p, 14f, 0.5f); }
    }
    @Override protected void onDeathEnd(ServerLevel l) {
        Vec3 p = position();
        Item[] drops = {ModItems.TWELVE_HANDS.get(), ModItems.CHOSEN_SWORD.get(), ModItems.CHOSEN_BOW.get(), ModItems.HERO_HELMET.get(), ModItems.HERO_CHEST.get(), ModItems.HERO_LEGS.get(), ModItems.HERO_BOOTS.get()};
        for (int i = 0; i < drops.length; i++) {
            ItemEntity ie = new ItemEntity(l, p.x, p.y + 2, p.z, new ItemStack(drops[i]));
            double a = i * Math.PI * 2 / drops.length;
            ie.setDeltaMovement(Math.cos(a) * 0.25, 0.5, Math.sin(a) * 0.25);
            ie.setGlowingTag(true); ie.setUnlimitedLifetime(); ie.setInvulnerable(true);
            l.addFreshEntity(ie);
            Vfx.p(l, ModParticles.GLOW_GOLD.get(), ie.getX(), ie.getY(), ie.getZ(), 20, 0.4, 0.4, 0.4, 0.1);
        }
        ExperienceOrb.award(l, p, 8000);
        Say.title(l, p, 140, Say.gradient("ผู้ยิ่งใหญ่ ได้รับการจดจำแล้ว", 0xFFF2B0, 0xFFB347, true), Component.literal("ตำนานของผู้พิทักษ์ป่าโบราณ… จบลง").withStyle(net.minecraft.ChatFormatting.GRAY), 10, 90, 40);
        l.setWeatherParameters(6000, 0, false, false);
        if (!isWrath()) { var d = GuardianData.get(l.getServer()); d.state = GuardianData.DEFEATED; d.dirty(); }
    }
}
