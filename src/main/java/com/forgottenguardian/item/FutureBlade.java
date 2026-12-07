package com.forgottenguardian.item;

import com.forgottenguardian.*;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class FutureBlade extends SwordItem {
    public FutureBlade() { super(GuardianMaterials.CHOSEN_TIER, 49, -1.6f, new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int amount, T e, Consumer<T> onBroken) { return 0; }
    @Override public boolean hurtEnemy(ItemStack s, LivingEntity t, LivingEntity a) {
        if (a.level() instanceof ServerLevel sl) {
            Vec3 c = t.position().add(0, t.getBbHeight() / 2, 0);
            Vfx.p(sl, ModParticles.SPARK_CYAN.get(), c.x, c.y, c.z, 14, 0.4, 0.5, 0.4, 0.25);
            Vfx.p(sl, ModParticles.GLOW_WHITE.get(), c.x, c.y, c.z, 6, 0.3, 0.4, 0.3, 0.1);
        }
        return super.hurtEnemy(s, t, a);
    }
    @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("ดาบพลังงานจากอนาคต — ของขวัญจากแกะผู้ซื่อสัตย์").withStyle(ChatFormatting.AQUA));
    }
}
