package com.forgottenguardian.item;

import com.forgottenguardian.GuardianMod;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.crafting.Ingredient;

public enum GuardianMaterials implements ArmorMaterial {
    HERO("hero", new int[]{6, 14, 12, 6}, 12.0f, 0.5f),
    FUTURE("future", new int[]{8, 16, 14, 8}, 14.0f, 0.8f);

    private final String name; private final int[] def; private final float tough, kb;
    GuardianMaterials(String n, int[] d, float t, float k) { name = n; def = d; tough = t; kb = k; }
    @Override public int getDurabilityForType(ArmorItem.Type t) { return 9999; }
    @Override public int getDefenseForType(ArmorItem.Type t) { return def[t.ordinal()]; }
    @Override public int getEnchantmentValue() { return 30; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_NETHERITE; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    @Override public String getName() { return GuardianMod.MODID + ":" + name; }
    @Override public float getToughness() { return tough; }
    @Override public float getKnockbackResistance() { return kb; }

    public static final Tier CHOSEN_TIER = new Tier() {
        public int getUses() { return 9999; }
        public float getSpeed() { return 12f; }
        public float getAttackDamageBonus() { return 0f; }
        public int getLevel() { return 5; }
        public int getEnchantmentValue() { return 30; }
        public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    };
}
