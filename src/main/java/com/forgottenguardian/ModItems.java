package com.forgottenguardian;

import com.forgottenguardian.entity.*;
import com.forgottenguardian.item.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, GuardianMod.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, GuardianMod.MODID);

    public static final RegistryObject<Item> GREAT_SHEEP_EGG = ITEMS.register("great_sheep_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.GREAT_SHEEP, 0x9a9ca4, 0xffc94d, new Item.Properties()));
    public static final RegistryObject<Item> P1_EGG = ITEMS.register("forgotten_one_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.FORGOTTEN_ONE, 0xe8dcc0, 0x3a2a30, new Item.Properties()));
    public static final RegistryObject<Item> P2_EGG = ITEMS.register("ancient_guardian_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.ANCIENT_GUARDIAN, 0x5a4a4e, 0xc22a3c, new Item.Properties()));
    public static final RegistryObject<Item> P3_EGG = ITEMS.register("true_guardian_spawn_egg", () -> new ForgeSpawnEggItem(ModEntities.TRUE_GUARDIAN, 0x15131c, 0xff4a6a, new Item.Properties()));

    public static final RegistryObject<Item> CHOSEN_SWORD = ITEMS.register("chosen_sword", ChosenSword::new);
    public static final RegistryObject<Item> CHOSEN_BOW = ITEMS.register("chosen_bow", ChosenBow::new);
    public static final RegistryObject<Item> TWELVE_HANDS = ITEMS.register("twelve_hands", TwelveHandsItem::new);
    public static final RegistryObject<Item> FUTURE_BLADE = ITEMS.register("future_blade", FutureBlade::new);

    public static final RegistryObject<Item> HERO_HELMET = armor("hero_helmet", GuardianMaterials.HERO, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> HERO_CHEST = armor("hero_chestplate", GuardianMaterials.HERO, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> HERO_LEGS = armor("hero_leggings", GuardianMaterials.HERO, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> HERO_BOOTS = armor("hero_boots", GuardianMaterials.HERO, ArmorItem.Type.BOOTS);
    public static final RegistryObject<Item> FUTURE_HELMET = armor("future_helmet", GuardianMaterials.FUTURE, ArmorItem.Type.HELMET);
    public static final RegistryObject<Item> FUTURE_CHEST = armor("future_chestplate", GuardianMaterials.FUTURE, ArmorItem.Type.CHESTPLATE);
    public static final RegistryObject<Item> FUTURE_LEGS = armor("future_leggings", GuardianMaterials.FUTURE, ArmorItem.Type.LEGGINGS);
    public static final RegistryObject<Item> FUTURE_BOOTS = armor("future_boots", GuardianMaterials.FUTURE, ArmorItem.Type.BOOTS);

    private static RegistryObject<Item> armor(String n, ArmorMaterial m, ArmorItem.Type t) {
        return ITEMS.register(n, () -> new GuardianArmorItem(m, t));
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.forgotten_guardian"))
            .icon(() -> new ItemStack(TWELVE_HANDS.get()))
            .displayItems((p, out) -> ITEMS.getEntries().forEach(r -> out.accept(r.get())))
            .build());

    public static boolean wears(net.minecraft.world.entity.LivingEntity e, boolean hero) {
        var a = hero ? new Item[]{HERO_HELMET.get(), HERO_CHEST.get(), HERO_LEGS.get(), HERO_BOOTS.get()}
                : new Item[]{FUTURE_HELMET.get(), FUTURE_CHEST.get(), FUTURE_LEGS.get(), FUTURE_BOOTS.get()};
        return e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).is(a[0]) && e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST).is(a[1])
                && e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.LEGS).is(a[2]) && e.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.FEET).is(a[3]);
    }
}
