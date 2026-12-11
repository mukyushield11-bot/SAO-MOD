package com.example.saomod;

import com.example.saomod.entity.BossEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** SAO boss entity types (10). */
@Mod.EventBusSubscriber(modid = SaoMod.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)
public class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, SaoMod.MOD_ID);
    public static final List<RegistryObject<EntityType<BossEntity>>> ALL = new ArrayList<>();

    public static final RegistryObject<EntityType<BossEntity>> XRPHAN_WHITE_WYRM = register(
            "xrphan_white_wyrm", BossEntity.Kind.XRPHAN, 3.0F, 3.0F);
    public static final RegistryObject<EntityType<BossEntity>> ILLFANG_KOBOLD_LORD = register(
            "illfang_kobold_lord", BossEntity.Kind.ILLFANG, 1.2F, 2.6F);
    public static final RegistryObject<EntityType<BossEntity>> FATAL_SCYTHE = register(
            "fatal_scythe", BossEntity.Kind.FATAL_SCYTHE, 1.4F, 4.0F);
    public static final RegistryObject<EntityType<BossEntity>> INCARNATE_OF_RADIUS = register(
            "incarnate_of_radius", BossEntity.Kind.INCARNATE, 3.0F, 6.0F);
    public static final RegistryObject<EntityType<BossEntity>> SKULL_REAPER = register(
            "skull_reaper", BossEntity.Kind.SKULL_REAPER, 2.4F, 3.0F);
    public static final RegistryObject<EntityType<BossEntity>> GLEAM_EYES = register(
            "gleam_eyes", BossEntity.Kind.GLEAM_EYES, 1.6F, 3.5F);
    public static final RegistryObject<EntityType<BossEntity>> NICHOLAS_RENEGADE = register(
            "nicholas_renegade", BossEntity.Kind.NICHOLAS, 1.2F, 3.0F);
    public static final RegistryObject<EntityType<BossEntity>> KAGACHI_SAMURAI_LORD = register(
            "kagachi_samurai_lord", BossEntity.Kind.KAGACHI, 1.3F, 3.5F);
    public static final RegistryObject<EntityType<BossEntity>> ABYSSAL_HORROR = register(
            "abyssal_horror", BossEntity.Kind.ABYSSAL_HORROR, 4.0F, 4.0F);
    public static final RegistryObject<EntityType<BossEntity>> SWORD_GOLEM = register(
            "sword_golem", BossEntity.Kind.SWORD_GOLEM, 2.0F, 5.0F);

    private static RegistryObject<EntityType<BossEntity>> register(String id,
            BossEntity.Kind kind, float width, float height) {
        RegistryObject<EntityType<BossEntity>> obj = ENTITIES.register(id, () ->
                EntityType.Builder.<BossEntity>of(
                                (type, level) -> new BossEntity(type, level, kind),
                                MobCategory.MONSTER)
                        .sized(width, height).fireImmune().build(id));
        ALL.add(obj);
        return obj;
    }

    @SubscribeEvent
    public static void onAttributes(EntityAttributeCreationEvent event) {
        event.put(XRPHAN_WHITE_WYRM.get(), BossEntity.attributes(400.0, 18.0, 0.32).build());
        event.put(ILLFANG_KOBOLD_LORD.get(), BossEntity.attributes(300.0, 16.0, 0.3).build());
        event.put(FATAL_SCYTHE.get(), BossEntity.attributes(600.0, 28.0, 0.28).build());
        event.put(INCARNATE_OF_RADIUS.get(), BossEntity.attributes(800.0, 24.0, 0.26).build());
        event.put(SKULL_REAPER.get(), BossEntity.attributes(500.0, 26.0, 0.38).build());
        event.put(GLEAM_EYES.get(), BossEntity.attributes(450.0, 22.0, 0.32).build());
        event.put(NICHOLAS_RENEGADE.get(), BossEntity.attributes(350.0, 20.0, 0.3).build());
        event.put(KAGACHI_SAMURAI_LORD.get(), BossEntity.attributes(420.0, 22.0, 0.34).build());
        event.put(ABYSSAL_HORROR.get(), BossEntity.attributes(700.0, 24.0, 0.24).build());
        event.put(SWORD_GOLEM.get(), BossEntity.attributes(550.0, 24.0, 0.28).build());
    }
}
