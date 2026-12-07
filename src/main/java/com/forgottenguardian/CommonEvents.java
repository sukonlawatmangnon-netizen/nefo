package com.forgottenguardian;

import com.forgottenguardian.entity.BossBase;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

public class CommonEvents {
    private static final UUID RELIC = UUID.fromString("5d1b2c10-0000-4000-8000-0000000000a1");
    private static final UUID HERO = UUID.fromString("5d1b2c10-0000-4000-8000-0000000000b2");
    private static final UUID FUTURE = UUID.fromString("5d1b2c10-0000-4000-8000-0000000000c3");
    private int tick;

    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        GuardianData d = GuardianData.get(p.server);
        if (!d.spawned) {
            d.spawned = true; d.owner = p.getUUID(); d.state = GuardianData.COMPANION; d.dirty();
            Companion.spawnFor(p, false);
        }
    }

    @SubscribeEvent public void serverTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (++tick % 20 == 0) Companion.manage(e.getServer());
    }

    @SubscribeEvent public void dragon(LivingDeathEvent e) {
        if (e.getEntity() instanceof EnderDragon && e.getEntity().level() instanceof ServerLevel l) {
            Player killer = e.getSource().getEntity() instanceof Player p ? p : null;
            Companion.endingReward(l, killer);
        }
    }

    private static boolean hasRelic(Player p) {
        for (ItemStack s : p.getInventory().items) if (s.is(ModItems.TWELVE_HANDS.get())) return true;
        return p.getOffhandItem().is(ModItems.TWELVE_HANDS.get());
    }

    private static void mod(Player p, Attribute a, UUID id, String n, double v, AttributeModifier.Operation op, boolean on) {
        AttributeInstance in = p.getAttribute(a);
        if (in == null) return;
        AttributeModifier m = in.getModifier(id);
        if (on && m == null) in.addTransientModifier(new AttributeModifier(id, n, v, op));
        else if (!on && m != null) in.removeModifier(id);
    }
    private static void eff(Player p, MobEffect e, int amp, int dur) { p.addEffect(new MobEffectInstance(e, dur, amp, true, false, false)); }

    @SubscribeEvent public void playerTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.player.level().isClientSide) return;
        Player p = e.player;
        boolean relic = hasRelic(p), hero = ModItems.wears(p, true), future = ModItems.wears(p, false);
        Item hand = p.getMainHandItem().getItem();
        boolean weapon = hand == ModItems.CHOSEN_SWORD.get() || hand == ModItems.CHOSEN_BOW.get() || hand == ModItems.FUTURE_BLADE.get();
        float oldMax = p.getMaxHealth();
        // flight (future armor)
        boolean granted = p.getPersistentData().getBoolean("fg_fly");
        if (future) {
            if (!p.getAbilities().mayfly || !granted) { p.getAbilities().mayfly = true; p.getPersistentData().putBoolean("fg_fly", true); p.getAbilities().setFlyingSpeed(0.14f); p.onUpdateAbilities(); }
            if (p.getAbilities().flying && p.tickCount % 2 == 0 && p.level() instanceof ServerLevel sl) {
                Vfx.p(sl, ModParticles.GLOW_CYAN.get(), p.getX(), p.getY() + 0.1, p.getZ(), 2, 0.25, 0.05, 0.25, 0.0);
                Vfx.p(sl, ModParticles.SPARK_CYAN.get(), p.getX(), p.getY() + 0.1, p.getZ(), 1, 0.25, 0.05, 0.25, 0.05);
            }
        } else if (granted) {
            p.getPersistentData().putBoolean("fg_fly", false);
            if (!p.isCreative() && !p.isSpectator()) { p.getAbilities().mayfly = false; p.getAbilities().flying = false; }
            p.getAbilities().setFlyingSpeed(0.05f);
            p.onUpdateAbilities();
        }
        if (future) p.fallDistance = 0;
        if (p.tickCount % 10 == 0) {
            mod(p, Attributes.MAX_HEALTH, RELIC, "fg_relic", 60, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.ARMOR, RELIC, "fg_relic", 20, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.ARMOR_TOUGHNESS, RELIC, "fg_relic", 10, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.ATTACK_DAMAGE, RELIC, "fg_relic", 30, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.ATTACK_SPEED, RELIC, "fg_relic", 1.5, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.MOVEMENT_SPEED, RELIC, "fg_relic", 0.35, AttributeModifier.Operation.MULTIPLY_BASE, relic);
            mod(p, Attributes.KNOCKBACK_RESISTANCE, RELIC, "fg_relic", 1, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.LUCK, RELIC, "fg_relic", 10, AttributeModifier.Operation.ADDITION, relic);
            mod(p, ForgeMod.SWIM_SPEED.get(), RELIC, "fg_relic", 1.5, AttributeModifier.Operation.MULTIPLY_BASE, relic);
            mod(p, ForgeMod.ENTITY_REACH.get(), RELIC, "fg_relic", 3, AttributeModifier.Operation.ADDITION, relic);
            mod(p, ForgeMod.BLOCK_REACH.get(), RELIC, "fg_relic", 3, AttributeModifier.Operation.ADDITION, relic);
            mod(p, Attributes.MAX_HEALTH, HERO, "fg_hero", 40, AttributeModifier.Operation.ADDITION, hero);
            mod(p, Attributes.KNOCKBACK_RESISTANCE, HERO, "fg_hero", 1, AttributeModifier.Operation.ADDITION, hero);
            mod(p, Attributes.MAX_HEALTH, FUTURE, "fg_future", 60, AttributeModifier.Operation.ADDITION, future);
            mod(p, Attributes.MOVEMENT_SPEED, FUTURE, "fg_future", 0.4, AttributeModifier.Operation.MULTIPLY_BASE, future);
            mod(p, Attributes.ATTACK_DAMAGE, FUTURE, "fg_future", 20, AttributeModifier.Operation.ADDITION, future);
            mod(p, Attributes.ATTACK_SPEED, FUTURE, "fg_future", 1, AttributeModifier.Operation.ADDITION, future);
            mod(p, ForgeMod.SWIM_SPEED.get(), FUTURE, "fg_future", 1.0, AttributeModifier.Operation.MULTIPLY_BASE, future);
            if (p.getMaxHealth() > oldMax) p.heal(p.getMaxHealth() - oldMax);
            if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        if (p.tickCount % 20 == 0) {
            if (relic) {
                eff(p, MobEffects.FIRE_RESISTANCE, 0, 300); eff(p, MobEffects.NIGHT_VISION, 0, 400); eff(p, MobEffects.WATER_BREATHING, 0, 300);
                eff(p, MobEffects.DOLPHINS_GRACE, 0, 300); eff(p, MobEffects.REGENERATION, 2, 100); eff(p, MobEffects.DAMAGE_RESISTANCE, 1, 100);
                eff(p, MobEffects.DAMAGE_BOOST, 2, 100); eff(p, MobEffects.DIG_SPEED, 2, 100); eff(p, MobEffects.JUMP, 1, 100);
                eff(p, MobEffects.SATURATION, 0, 40); eff(p, MobEffects.ABSORPTION, 4, 100); eff(p, MobEffects.LUCK, 3, 300);
            }
            if (hero) {
                eff(p, MobEffects.FIRE_RESISTANCE, 0, 300); eff(p, MobEffects.WATER_BREATHING, 0, 300); eff(p, MobEffects.REGENERATION, 1, 100);
                eff(p, MobEffects.DAMAGE_RESISTANCE, 1, 100); eff(p, MobEffects.DAMAGE_BOOST, 1, 100);
                if (p.level() instanceof ServerLevel sl) Vfx.p(sl, ModParticles.SPARK_GOLD.get(), p.getX(), p.getY() + 1, p.getZ(), 3, 0.4, 0.8, 0.4, 0.05);
            }
            if (future) {
                eff(p, MobEffects.DAMAGE_BOOST, 2, 100); eff(p, MobEffects.MOVEMENT_SPEED, 1, 100); eff(p, MobEffects.NIGHT_VISION, 0, 400);
                eff(p, MobEffects.WATER_BREATHING, 0, 300); eff(p, MobEffects.FIRE_RESISTANCE, 0, 300); eff(p, MobEffects.REGENERATION, 1, 100);
                eff(p, MobEffects.JUMP, 2, 100); eff(p, MobEffects.DAMAGE_RESISTANCE, 1, 100); eff(p, MobEffects.SLOW_FALLING, 0, 100);
                eff(p, MobEffects.SATURATION, 0, 40);
            }
            if (weapon) {
                eff(p, MobEffects.DAMAGE_BOOST, 3, 60); eff(p, MobEffects.MOVEMENT_SPEED, 2, 60); eff(p, MobEffects.DAMAGE_RESISTANCE, 2, 60);
                eff(p, MobEffects.REGENERATION, 1, 60); eff(p, MobEffects.FIRE_RESISTANCE, 0, 100);
            }
        }
    }

    @SubscribeEvent public void hurt(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        boolean relic = hasRelic(p), hero = ModItems.wears(p, true), future = ModItems.wears(p, false);
        if (!relic && !hero && !future) return;
        var s = e.getSource();
        boolean env = s.is(DamageTypeTags.IS_FIRE) || s.is(DamageTypeTags.IS_DROWNING);
        if ((relic || hero) && env) { e.setCanceled(true); return; }
        if ((relic || future) && s.is(DamageTypeTags.IS_FALL)) { e.setCanceled(true); return; }
        float k = 1f;
        if (relic) k *= 0.4f;
        if (hero) k *= 0.7f;
        if (future) k *= 0.55f;
        e.setAmount(e.getAmount() * k);
        if (hero && s.getEntity() instanceof LivingEntity att && att != p && !(att instanceof BossBase)) att.hurt(p.damageSources().thorns(p), 8f);
    }

    @SubscribeEvent public void fall(LivingFallEvent e) {
        if (e.getEntity() instanceof Player p && (hasRelic(p) || ModItems.wears(p, false))) e.setCanceled(true);
    }
}
