package com.forgottenguardian.entity;

import com.forgottenguardian.*;
import com.forgottenguardian.net.Net;
import com.forgottenguardian.util.Say;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/** Phase 2 – the colossal legendary sheep, bigger than an Ender Dragon. */
public class AncientGuardianEntity extends BossBase {
    private final Set<UUID> hitSet = new HashSet<>();
    private int swingCd;

    public AncientGuardianEntity(EntityType<? extends AncientGuardianEntity> t, Level l) { super(t, l); setMaxUpStep(4.0f); }
    @Override public int phase() { return 2; }
    @Override public String modelId() { return "ancient_guardian"; }
    @Override protected int introLength() { return 150; }
    @Override protected int deathLength() { return 100; }
    @Override protected float regenPerSecond() { return 1.5f; }
    @Override protected double terrainMax() { return 36; }
    @Override public Component bossName() { return Say.gradient("✦ ผู้พิทักษ์โบราณ ✦", 0xFF9A9A, 0xC22A3C, true); }

    @Override protected void onIntroTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) { Net.fx(l, p, 100, 2, 0, 150); Net.fx(l, p, 100, 1, 0.8f, 20); Vfx.sound(l, ModSounds.GONG.get(), p, 10f, 0.5f); }
        if (t % 4 == 0) Vfx.ring(l, ModParticles.GLOW_RED.get(), p.add(0, 0.2, 0), 2 + t * 0.08, 36, 0.05);
        if (t % 5 == 0) Vfx.p(l, ModParticles.GLOW_WHITE.get(), p.x, p.y + 10, p.z, 4, 3, 5, 3, 0.02);
        if (t == 30) Say.title(l, p, 100, Say.gradient("ผู้พิทักษ์โบราณ", 0xFF9A9A, 0xC22A3C, true), Component.literal("ป่าทั้งผืน กำลังลืมตา").withStyle(net.minecraft.ChatFormatting.DARK_RED), 10, 60, 20);
        if (t == 50) say("เจ้าได้ฆ่าร่างเล็กของข้า… แต่ข้าคือป่าทั้งผืน!");
        if (t == 90) { Vfx.sound(l, ModSounds.ROAR.get(), p, 10f, 0.5f); Net.fx(l, p, 100, 0, 2f, 50); Vfx.ring(l, ModParticles.SPARK_RED.get(), p, 2, 60, 0.9); smash(l, getBoundingBox().inflate(2, -0.5, 2), 300); }
        if (t == 120) {
            LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
            if (b != null) { b.moveTo(p); b.setVisualOnly(true); l.addFreshEntity(b); }
            l.setWeatherParameters(0, 6000, true, false);
            say("จงคุกเข่า… ต่อหน้าผู้พิทักษ์โบราณ!");
        }
    }

    @Override protected void bossTick(ServerLevel l, LivingEntity t) {
        thresholds(new String[]{"เจ้ายังยืนอยู่ได้… น่าสนใจ", "ขนแกะของข้า… ฉีกขาดแล้ว! แต่ใจข้ายังไม่แตก!", "ร่างจริง… กำลังจะตื่น!"}, new float[]{0.75f, 0.45f, 0.15f});
        if (cooldown > 0) cooldown--;
        if (swingCd > 0) swingCd--;
        Vec3 p = position();
        switch (state) {
            case 0 -> {
                setAction(A_IDLE);
                if (t == null) { setDeltaMovement(0, getDeltaMovement().y, 0); return; }
                double d = hdist(t);
                if (d < 9 && swingCd == 0 && cooldown > 20) { state = 8; stateTicks = 0; return; }
                if (cooldown == 0) {
                    double r = RND.nextDouble();
                    cooldown = 50 + RND.nextInt(30);
                    stateTicks = 0;
                    if (d > 16) state = r < 0.3 ? 1 : r < 0.55 ? 6 : r < 0.7 ? 5 : 7;
                    else state = r < 0.3 ? 7 : r < 0.6 ? 4 : r < 0.8 ? 5 : 6;
                    return;
                }
                walkToward(t.position(), 0.42);
            }
            case 1 -> { // charge windup
                stateTicks++; setAction(A_WINDUP);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null && stateTicks < 28) { chargeDir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize(); face(t.position()); }
                if (stateTicks == 1) Vfx.sound(l, ModSounds.DRUM.get(), p, 8f, 0.6f);
                if (stateTicks % 2 == 0) Vfx.line(l, ModParticles.GLOW_RED.get(), p.add(0, 0.2, 0), p.add(chargeDir.scale(45)).add(0, 0.2, 0), 1.2, 0.06);
                if (stateTicks >= 36) { state = 2; stateTicks = 0; hitSet.clear(); }
            }
            case 2 -> {
                stateTicks++; setAction(A_CHARGE);
                setDeltaMovement(chargeDir.x * 1.5, getDeltaMovement().y, chargeDir.z * 1.5);
                face(p.add(chargeDir));
                var box = getBoundingBox().inflate(1.0, 0, 1.0);
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, this::isFoe)) if (hitSet.add(e.getUUID())) hurtTarget(e, 45, 3.0, 1.0);
                smash(l, box, 400);
                if (stateTicks % 2 == 0) Net.fx(l, p, 50, 0, 0.4f, 4);
                Vfx.p(l, ParticleTypes.CLOUD, p.x, p.y + 0.3, p.z, 8, 3, 0.1, 3, 0.05);
                if (stateTicks >= 34) { state = 3; stateTicks = 0; }
            }
            case 3 -> { stateTicks++; setAction(A_IDLE); setDeltaMovement(0, getDeltaMovement().y, 0); if (stateTicks >= 36) { state = 0; stateTicks = 0; } }
            case 4 -> { // stomp: low shockwave – jump!
                stateTicks++; setAction(A_STOMP);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null) face(t.position());
                if (stateTicks == 1) Vfx.sound(l, ModSounds.DRUM.get(), p, 8f, 0.5f);
                if (stateTicks == 26) {
                    Net.fx(l, p, 90, 0, 1.4f, 22);
                    Powers.shockwave(l, p, p.y, 38, 1.2, true, 38f * damageMul(), this::isFoe, this, true);
                    smash(l, getBoundingBox().inflate(1, -1, 1).move(0, -0.5, 0), 200);
                }
                if (stateTicks >= 50) { state = 0; stateTicks = 0; }
            }
            case 5 -> { // roar & summon
                stateTicks++; setAction(A_ROAR);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null) face(t.position());
                if (stateTicks == 12) { Vfx.sound(l, ModSounds.ROAR.get(), p, 10f, 0.6f); Net.fx(l, p, 90, 0, 1.6f, 40); Vfx.ring(l, ModParticles.SPARK_RED.get(), p.add(0, 1, 0), 3, 60, 0.8); }
                if (stateTicks == 22) {
                    Powers.cast(11, this, this::isFoe, 20f, 1.6f, t, true);
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(20, 8, 20), this::isFoe)) { Powers.knock(e, p, 2.2, 0.6); }
                }
                if (stateTicks >= 70) { state = 0; stateTicks = 0; }
            }
            case 6 -> { // eye beam
                stateTicks++; setAction(A_CAST);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null) face(t.position());
                Vec3 eye = p.add(0, 12, 0).add(Vec3.directionFromRotation(0, getYRot()).scale(3));
                if (stateTicks < 16) Vfx.p(l, ModParticles.GLOW_WHITE.get(), eye.x, eye.y, eye.z, 4, 0.6, 0.6, 0.6, 0.05);
                if (stateTicks == 16 && t != null) Powers.cast(10, this, this::isFoe, 14f * damageMul(), 1.0f, t, true);
                if (stateTicks >= 62) { state = 0; stateTicks = 0; }
            }
            case 7 -> { // leaping slam
                stateTicks++; setAction(A_SLAM);
                if (stateTicks == 12 && t != null) {
                    Vec3 d = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ());
                    double dist = Math.min(d.length(), 34);
                    d = d.normalize().scale(dist / 18.0);
                    setDeltaMovement(d.x, 1.15, d.z);
                    Vfx.sound(l, ModSounds.WHOOSH.get(), p, 8f, 0.5f);
                } else if (stateTicks < 12) { setDeltaMovement(0, getDeltaMovement().y, 0); if (t != null) face(t.position()); }
                if (stateTicks > 16 && onGround()) {
                    Net.fx(l, p, 90, 0, 1.8f, 24);
                    Vfx.sound(l, ModSounds.BOOM.get(), p, 10f, 0.7f);
                    Vfx.ring(l, ParticleTypes.CLOUD, p, 4, 50, 0.7);
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(9, 3, 9), this::isFoe)) hurtTarget(e, 50, 1.8, 1.0);
                    Powers.shockwave(l, p, p.y, 24, 1.2, true, 30f * damageMul(), this::isFoe, this, true);
                    smash(l, getBoundingBox().inflate(2, -2, 2).move(0, -1, 0), 300);
                    state = 0; stateTicks = 0;
                }
                if (stateTicks > 90) { state = 0; stateTicks = 0; }
            }
            case 8 -> { // melee swing
                stateTicks++; setAction(A_SWING);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null) face(t.position());
                if (stateTicks == 10) {
                    Vec3 f = Vec3.directionFromRotation(0, getYRot());
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(7, 6, 7), this::isFoe)) {
                        Vec3 to = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
                        if (to.length() < 3 || to.normalize().dot(f) > 0.1) hurtTarget(e, 36, 2.2, 0.8);
                    }
                    smash(l, getBoundingBox().inflate(2, -3, 2).move(f.scale(5)), 200);
                    Vfx.sound(l, ModSounds.BOOM.get(), p, 8f, 1.2f);
                    Vfx.ring(l, ParticleTypes.CLOUD, p.add(f.scale(6)), 2, 20, 0.2);
                }
                if (stateTicks >= 22) { state = 0; swingCd = 40; }
            }
            default -> state = 0;
        }
    }

    @Override protected void onDeathTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) { say("ร่างจริงของข้า… จะลืมตา… จงดูให้ดี!"); Net.fx(l, p, 100, 0, 1.5f, 60); Vfx.sound(l, ModSounds.ROAR.get(), p, 10f, 0.4f); Net.fx(l, p, 100, 2, 0, 100); }
        if (t % 2 == 0) { Vfx.p(l, ModParticles.GLOW_RED.get(), p.x, p.y + 7, p.z, 14, 3, 6, 3, 0.15); Vfx.p(l, ModParticles.GLOW_WHITE.get(), p.x, p.y + 7, p.z, 6, 3, 6, 3, 0.3); }
        if (t == 80) Net.fx(l, p, 100, 1, 1f, 25);
    }
    @Override protected void onDeathEnd(ServerLevel l) {
        Companion.spawnBoss(l, ModEntities.TRUE_GUARDIAN.get(), position(), isWrath());
    }
}
