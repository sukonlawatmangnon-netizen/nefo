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

/** Phase 1 – the muscular, slow, devastating sheep (golem sized). Only a telegraphed charge. */
public class ForgottenOneEntity extends BossBase {
    private int swingCd;
    private final Set<UUID> hitSet = new HashSet<>();

    public ForgottenOneEntity(EntityType<? extends ForgottenOneEntity> t, Level l) { super(t, l); }
    @Override public int phase() { return 1; }
    @Override public String modelId() { return "forgotten_one"; }
    @Override protected int introLength() { return 90; }
    @Override protected int deathLength() { return 60; }
    @Override protected float regenPerSecond() { return 1.0f; }
    @Override protected double terrainMax() { return 0; }
    @Override public Component bossName() { return Say.gradient("✦ ผู้ยิ่งใหญ่ที่ถูกลืม ✦", 0xF5EBD0, 0xC9A66B, true); }

    @Override protected void onIntroTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) {
            LightningBolt b = EntityType.LIGHTNING_BOLT.create(l);
            if (b != null) { b.moveTo(p); b.setVisualOnly(true); l.addFreshEntity(b); }
            Net.fx(l, p, 80, 2, 0, 90); Net.fx(l, p, 80, 0, 1.2f, 40);
            Vfx.sound(l, ModSounds.GONG.get(), p, 8f, 0.7f);
            Vfx.ring(l, ModParticles.GLOW_WHITE.get(), p, 2, 30, 0.5);
        }
        if (t % 3 == 0) {
            Vfx.p(l, ModParticles.GLOW_GOLD.get(), p.x, p.y + 1.5, p.z, 6, 1.2, 1.4, 1.2, 0.05);
            Vfx.p(l, ModParticles.PETAL.get(), p.x, p.y + 3, p.z, 2, 2, 0.5, 2, 0.01);
        }
        if (t == 20) {
            Say.title(l, p, 80, Say.gradient("ผู้ยิ่งใหญ่ที่ถูกลืม", 0xF5EBD0, 0xC9A66B, true), Component.literal("ผู้พิทักษ์ป่าโบราณ ตื่นขึ้นแล้ว").withStyle(net.minecraft.ChatFormatting.GRAY), 10, 50, 20);
            say("พอแล้ว… ข้าทนมามากพอแล้ว ไอ้พวกผู้บุกรุก!");
        }
        if (t == 60) { Vfx.sound(l, ModSounds.ROAR.get(), p, 8f, 0.8f); Net.fx(l, p, 80, 0, 1.5f, 30); Vfx.ring(l, ModParticles.SPARK_GOLD.get(), p, 1, 40, 0.6); }
    }

    @Override protected void bossTick(ServerLevel l, LivingEntity t) {
        thresholds(new String[]{"ขนแกะนี้… ไม่ใช่เกราะป้องกันอีกแล้ว", "พวกเจ้าลืมไปแล้วหรือ… ว่าใครเฝ้าป่านี้มาตลอด"}, new float[]{0.7f, 0.35f});
        if (cooldown > 0) cooldown--;
        if (swingCd > 0) swingCd--;
        Vec3 p = position();
        switch (state) {
            case 0 -> {
                setAction(A_IDLE);
                if (t == null) { setDeltaMovement(0, getDeltaMovement().y, 0); return; }
                double d = hdist(t);
                if (d < 4.6 && swingCd == 0) { state = 3; stateTicks = 0; return; }
                if (cooldown == 0 && d > 8 && d < 48) { state = 1; stateTicks = 0; cooldown = 110 + RND.nextInt(60); return; }
                walkToward(t.position(), 0.15);
            }
            case 1 -> { // telegraphed wind-up
                stateTicks++; setAction(A_WINDUP);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null && stateTicks < 30) {
                    chargeDir = new Vec3(t.getX() - getX(), 0, t.getZ() - getZ()).normalize();
                    face(t.position());
                }
                if (stateTicks == 1) Vfx.sound(l, ModSounds.DRUM.get(), p, 5f, 0.8f);
                if (stateTicks % 2 == 0) {
                    Vfx.line(l, ModParticles.GLOW_RED.get(), p.add(0, 0.15, 0), p.add(chargeDir.scale(30)).add(0, 0.15, 0), 1.0, 0.04);
                    Vfx.p(l, ParticleTypes.CLOUD, p.x, p.y + 0.2, p.z, 4, 0.8, 0.1, 0.8, 0.02);
                }
                if (stateTicks == 44) Vfx.sound(l, ModSounds.ROAR.get(), p, 5f, 1.2f);
                if (stateTicks >= 46) { state = 2; stateTicks = 0; hitSet.clear(); }
            }
            case 2 -> {
                stateTicks++; setAction(A_CHARGE);
                setDeltaMovement(chargeDir.x * 1.1, getDeltaMovement().y, chargeDir.z * 1.1);
                face(p.add(chargeDir));
                var box = getBoundingBox().inflate(0.9, 0.2, 0.9);
                for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, box, this::isFoe)) if (hitSet.add(e.getUUID())) {
                    hurtTarget(e, 30, 2.4, 0.8);
                    Vfx.p(l, ModParticles.SPARK_RED.get(), e.getX(), e.getY() + 1, e.getZ(), 20, 0.4, 0.4, 0.4, 0.4);
                }
                smash(l, box.inflate(0.4), 80);
                Vfx.p(l, ParticleTypes.CLOUD, p.x, p.y + 0.3, p.z, 5, 1, 0.1, 1, 0.05);
                Vfx.p(l, ModParticles.GLOW_WHITE.get(), p.x - chargeDir.x, p.y + 1, p.z - chargeDir.z, 3, 0.5, 1, 0.5, 0.0);
                if (stateTicks >= 30 || (horizontalCollision && stateTicks > 6)) {
                    if (horizontalCollision) { Net.fx(l, p, 60, 0, 1.0f, 20); Vfx.sound(l, ModSounds.BOOM.get(), p, 6f, 1f); stateTicks = -30; }
                    state = 4; stateTicks = horizontalCollision ? -40 : 0;
                }
            }
            case 3 -> {
                stateTicks++; setAction(A_SWING);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (t != null) face(t.position());
                if (stateTicks == 9) {
                    Vec3 f = Vec3.directionFromRotation(0, getYRot());
                    for (LivingEntity e : l.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(4.5, 1.5, 4.5), this::isFoe)) {
                        Vec3 to = new Vec3(e.getX() - getX(), 0, e.getZ() - getZ());
                        if (to.length() < 1.5 || to.normalize().dot(f) > 0.2) hurtTarget(e, 22, 1.6, 0.5);
                    }
                    Vfx.sound(l, ModSounds.BOOM.get(), p, 3f, 1.5f);
                    Vfx.ring(l, ParticleTypes.CLOUD, p.add(f.scale(2.5)), 1.5, 14, 0.1);
                }
                if (stateTicks >= 18) { state = 0; swingCd = 35; }
            }
            case 4 -> { // recover, vulnerable
                stateTicks++; setAction(A_IDLE);
                setDeltaMovement(0, getDeltaMovement().y, 0);
                if (stateTicks % 6 == 0) Vfx.p(l, ParticleTypes.CLOUD, p.x, p.y + 3, p.z, 3, 0.6, 0.3, 0.6, 0.02);
                if (stateTicks >= 70) { state = 0; stateTicks = 0; }
            }
            default -> state = 0;
        }
    }

    @Override protected void onDeathTick(ServerLevel l, int t) {
        Vec3 p = position();
        if (t == 1) { say("นี่ยังไม่ใช่จุดจบ… ร่างนี้ มันเป็นแค่เปลือก…"); Net.fx(l, p, 80, 0, 1f, 30); Vfx.sound(l, ModSounds.ROAR.get(), p, 6f, 0.6f); }
        if (t % 2 == 0) { Vfx.p(l, ModParticles.GLOW_WHITE.get(), p.x, p.y + 1.5, p.z, 8, 1, 1.5, 1, 0.1); Vfx.p(l, ParticleTypes.CLOUD, p.x, p.y + 1, p.z, 3, 1, 1, 1, 0.05); }
    }
    @Override protected void onDeathEnd(ServerLevel l) {
        Companion.spawnBoss(l, ModEntities.ANCIENT_GUARDIAN.get(), position(), isWrath());
    }
}
