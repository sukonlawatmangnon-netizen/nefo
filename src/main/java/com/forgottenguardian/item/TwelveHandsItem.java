package com.forgottenguardian.item;

import com.forgottenguardian.Powers;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class TwelveHandsItem extends Item {
    public TwelveHandsItem() { super(new Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()); }
    @Override public boolean isFoil(ItemStack s) { return true; }
    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        if (!l.isClientSide) p.displayClientMessage(Component.literal("ตั้งค่าปุ่มได้ที่ Controls › สิบสองกร"), true);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), l.isClientSide);
    }
    @Override public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> t, TooltipFlag f) {
        t.add(Component.literal("พลังแห่งสิบสองกรของผู้พิทักษ์").withStyle(ChatFormatting.LIGHT_PURPLE));
        t.add(Component.literal("ในช่องเก็บของ: บัฟโกงถาวร (เลือด/เกราะ/ความเร็ว/มองกลางคืน/กันไฟ/ดำน้ำ/โจมตี...)").withStyle(ChatFormatting.GRAY));
        t.add(Component.literal("เมื่อถือ: กดปุ่ม 1–12 (ตั้งค่าได้) เพื่อปลดปล่อยแต่ละกร").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < 12; i++) t.add(Component.literal(" " + (i + 1) + ". " + Powers.NAMES[i]).withStyle(ChatFormatting.DARK_GRAY));
    }
}
