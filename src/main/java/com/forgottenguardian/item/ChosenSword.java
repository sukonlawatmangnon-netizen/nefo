package com.forgottenguardian.item;

import com.forgottenguardian.*;
import com.forgottenguardian.entity.BossBase;
import com.forgottenguardian.entity.GreatSheepEntity;
import com.forgottenguardian.net.Net;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class ChosenSword extends SwordItem {
    public ChosenSword() { super(GuardianMaterials.CHOSEN_TIER, 119, -1.2f, new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int amount, T e, Consumer<T> onBroken) { return 0; }

    @Override public boolean hurtEnemy(ItemStack s, LivingEntity t, LivingEntity a) {
        if (a.level() instanceof ServerLevel sl) {
            Vec3 c = t.position().add(0, t.getBbHeight() / 2, 0);
            Vfx.p(sl, ModParticles.SPARK_CYAN.get(), c.x, c.y, c.z, 22, 0.5, 0.6, 0.5, 0.3);
            Vfx.p(sl, ModParticles.GLOW_GOLD.get(), c.x, c.y, c.z, 10, 0.4, 0.5, 0.4, 0.15);
            Vfx.sound(sl, ModSounds.CHIME.get(), c, 1.2f, 1.4f);
            boolean immune = t instanceof BossBase || t instanceof GreatSheepEntity || t instanceof Player;
            if (!immune && t.getMaxHealth() <= 2500) { t.invulnerableTime = 0; t.hurt(Powers.src(a), 100000f); }
            for (LivingEntity e : Powers.foes(sl, a, c, 4.5, x -> Powers.playerFoe(a, x))) if (e != t) Powers.hurt(a, e, 45);
            a.heal(2f);
        }
        return super.hurtEnemy(s, t, a);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack st = p.getItemInHand(h);
        if (p.getCooldowns().isOnCooldown(this)) return InteractionResultHolder.pass(st);
        if (!l.isClientSide) {
            ServerLevel sl = (ServerLevel) l;
            Powers.judgmentWave(sl, p);
            Net.fx((ServerLevel) l, p.position(), 30, 0, 0.6f, 8);
        }
        p.getCooldowns().addCooldown(this, 40);
        p.swing(h, true);
        return InteractionResultHolder.sidedSuccess(st, l.isClientSide);
    }

    @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("ดาบของผู้ถูกเลือก").withStyle(ChatFormatting.AQUA));
        t.add(Component.literal("• ฟันทีเดียวสังหารสิ่งมีชีวิตที่ไม่ใช่บอส (วาร์เดนก็ไม่รอด)").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("• คลื่นฟันกวาดรอบตัว + ดูดเลือด").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("• คลิกขวา: คลื่นพิพากษา (ฟันไกล 24 บล็อก)").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("• ถือในมือ: พลัง/ความเร็ว/ฟื้นฟู/ต้านทาน").withStyle(ChatFormatting.GRAY));
    }
}
