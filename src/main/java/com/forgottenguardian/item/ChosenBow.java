package com.forgottenguardian.item;

import com.forgottenguardian.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

public class ChosenBow extends BowItem {
    public ChosenBow() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int amount, T e, Consumer<T> onBroken) { return 0; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        p.startUsingItem(h);
        return InteractionResultHolder.consume(p.getItemInHand(h));
    }
    @Override public void releaseUsing(ItemStack st, Level l, LivingEntity e, int timeLeft) {
        if (!(e instanceof Player p)) return;
        int used = getUseDuration(st) - timeLeft;
        if (used < 4) return;
        if (l instanceof ServerLevel sl) {
            for (int i = -2; i <= 2; i++) {
                Arrow a = new Arrow(l, p);
                a.setBaseDamage(34);
                a.setCritArrow(true);
                a.setPierceLevel((byte) 8);
                a.setNoGravity(true);
                a.pickup = AbstractArrow.Pickup.DISALLOWED;
                a.setSecondsOnFire(10);
                a.getPersistentData().putBoolean("fg_chosen", true);
                a.shootFromRotation(p, p.getXRot(), p.getYRot() + i * 4.5f, 0, 5.5f, 0.1f);
                l.addFreshEntity(a);
                track(sl, a, p);
            }
            Vec3 eye = p.getEyePosition().add(p.getLookAngle());
            Vfx.p(sl, ModParticles.GLOW_VIOLET.get(), eye.x, eye.y, eye.z, 14, 0.3, 0.3, 0.3, 0.1);
            Vfx.p(sl, ModParticles.SPARK_GOLD.get(), eye.x, eye.y, eye.z, 12, 0.3, 0.3, 0.3, 0.3);
        }
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.PLAYERS, 0.8f, 1.8f);
    }

    private static void track(ServerLevel sl, Arrow a, Player p) {
        int[] life = {0};
        com.forgottenguardian.util.Scheduler.repeat(0, () -> {
            if (!a.isAlive() || a.isNoPhysics() == false && a.onGround() || ++life[0] > 70) { if (a.isAlive()) a.discard(); return true; }
            Vfx.p(sl, ModParticles.GLOW_VIOLET.get(), a.getX(), a.getY(), a.getZ(), 2, 0.05, 0.05, 0.05, 0.01);
            Vfx.p(sl, ModParticles.SPARK_CYAN.get(), a.getX(), a.getY(), a.getZ(), 1, 0.1, 0.1, 0.1, 0.02);
            Vec3 v = a.getDeltaMovement();
            LivingEntity best = sl.getEntitiesOfClass(LivingEntity.class, a.getBoundingBox().inflate(22), x -> x.isAlive() && Powers.playerFoe(p, x))
                    .stream().filter(x -> {
                        Vec3 d = x.position().add(0, x.getBbHeight() / 2, 0).subtract(a.position()).normalize();
                        return d.dot(v.normalize()) > 0.8;
                    }).min(Comparator.comparingDouble(x -> x.distanceToSqr(a))).orElse(null);
            if (best != null) {
                Vec3 want = best.position().add(0, best.getBbHeight() / 2, 0).subtract(a.position()).normalize().scale(v.length());
                a.setDeltaMovement(v.lerp(want, 0.3));
                a.hurtMarked = true;
            }
            return false;
        });
    }

    @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("ธนูของผู้ถูกเลือก").withStyle(ChatFormatting.LIGHT_PURPLE));
        t.add(Component.literal("• ไม่ต้องใช้ลูกธนู ง้างเร็ว ยิง 5 ดอกพร้อมกัน").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("• ลูกธนูทะลุ ติดตามเป้าหมาย และเผาไหม้").withStyle(ChatFormatting.GRAY));
    }
}
