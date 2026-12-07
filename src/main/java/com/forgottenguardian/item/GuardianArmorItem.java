package com.forgottenguardian.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.ChatFormatting;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.Consumer;

public class GuardianArmorItem extends ArmorItem {
    private final boolean future;
    public GuardianArmorItem(ArmorMaterial m, Type t) {
        super(m, t, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
        this.future = m == GuardianMaterials.FUTURE;
    }
    @Override public <T extends LivingEntity> int damageItem(ItemStack s, int amount, T e, Consumer<T> onBroken) { return 0; }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        if (future) {
            t.add(Component.literal("เกราะจากอนาคต — สวมครบชุด").withStyle(ChatFormatting.AQUA));
            t.add(Component.literal("• บินได้ตามใจชอบ  • ไม่เจ็บจากการตก  • พลังชีวิต/ความเร็ว/พลังโจมตีมหาศาล").withStyle(ChatFormatting.GRAY));
            t.add(Component.literal("• กดปุ่ม 'ปล่อยพลัง' เพื่อยิงคลื่นพลังงาน").withStyle(ChatFormatting.GRAY));
        } else {
            t.add(Component.literal("เกราะของวีรบุรุษ — สวมครบชุด").withStyle(ChatFormatting.GOLD));
            t.add(Component.literal("• เลือด +60  • เกราะ/ความทนทานสูง  • ตีกลับศัตรู  • ฟื้นฟูเร็ว").withStyle(ChatFormatting.GRAY));
            t.add(Component.literal("• อมตะต่อไฟ ลาวา และการจมน้ำ").withStyle(ChatFormatting.GRAY));
        }
    }
}
