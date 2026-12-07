package com.forgottenguardian;

import com.forgottenguardian.entity.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, GuardianMod.MODID);

    public static final RegistryObject<EntityType<GreatSheepEntity>> GREAT_SHEEP = ENTITIES.register("great_sheep",
            () -> EntityType.Builder.of(GreatSheepEntity::new, MobCategory.CREATURE).sized(0.9f, 1.3f).clientTrackingRange(10).build("great_sheep"));
    public static final RegistryObject<EntityType<WoolSpiritEntity>> WOOL_SPIRIT = ENTITIES.register("wool_spirit",
            () -> EntityType.Builder.of(WoolSpiritEntity::new, MobCategory.MONSTER).sized(0.9f, 1.3f).clientTrackingRange(10).build("wool_spirit"));
    public static final RegistryObject<EntityType<ForgottenOneEntity>> FORGOTTEN_ONE = ENTITIES.register("forgotten_one",
            () -> EntityType.Builder.of(ForgottenOneEntity::new, MobCategory.MONSTER).sized(1.9f, 3.0f).fireImmune().clientTrackingRange(16).build("forgotten_one"));
    public static final RegistryObject<EntityType<AncientGuardianEntity>> ANCIENT_GUARDIAN = ENTITIES.register("ancient_guardian",
            () -> EntityType.Builder.of(AncientGuardianEntity::new, MobCategory.MONSTER).sized(7.0f, 14.0f).fireImmune().clientTrackingRange(24).build("ancient_guardian"));
    public static final RegistryObject<EntityType<TrueGuardianEntity>> TRUE_GUARDIAN = ENTITIES.register("true_guardian",
            () -> EntityType.Builder.of(TrueGuardianEntity::new, MobCategory.MONSTER).sized(5.5f, 13.0f).fireImmune().clientTrackingRange(32).build("true_guardian"));

    public static void attributes(EntityAttributeCreationEvent e) {
        e.put(GREAT_SHEEP.get(), GreatSheepEntity.attrs().build());
        e.put(WOOL_SPIRIT.get(), WoolSpiritEntity.attrs().build());
        e.put(FORGOTTEN_ONE.get(), BossBase.bossAttrs(600, 0.16, 18, 0.9).build());
        e.put(ANCIENT_GUARDIAN.get(), BossBase.bossAttrs(1200, 0.30, 30, 1.0).build());
        e.put(TRUE_GUARDIAN.get(), BossBase.bossAttrs(5000, 0.9, 40, 1.0).build());
    }
}
