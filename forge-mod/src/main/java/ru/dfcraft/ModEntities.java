package ru.dfcraft;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/// Типы сущностей мода (F23, шаг 2). Реестр регистрируется в конструкторе DFcraft;
/// параметры (размер, дальность трекинга, updateInterval) перенесены без изменений.
public final class ModEntities {
    private ModEntities() { }

    public static final DeferredRegister<EntityType<?>> ENTITIES =
        DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, DFcraft.ID);
    public static final RegistryObject<EntityType<DiEntity>> DI = ENTITIES.register("di", () ->
        EntityType.Builder.of(DiEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f).clientTrackingRange(10).build("di"));
    public static final RegistryObject<EntityType<NazarEntity>> NAZAR = ENTITIES.register("nazar", () ->
        EntityType.Builder.of(NazarEntity::new, MobCategory.MONSTER).sized(1.2f, 3.6f).clientTrackingRange(10).build("nazar"));
    public static final RegistryObject<EntityType<MomoTaxiEntity>> MOMO_TAXI = ENTITIES.register("momo_taxi", () ->
        EntityType.Builder.of(MomoTaxiEntity::new, MobCategory.MISC).sized(2.3f, 1.75f)
            .clientTrackingRange(64).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("momo_taxi"));
    public static final RegistryObject<EntityType<KarinaEntity>> KARINA = ENTITIES.register("karina", () ->
        EntityType.Builder.of(KarinaEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(10).updateInterval(3).build("karina"));
    public static final RegistryObject<EntityType<MomoEntity>> MOMO = ENTITIES.register("momo", () ->
        EntityType.Builder.of(MomoEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(10).updateInterval(3).build("momo"));
    public static final RegistryObject<EntityType<SonEntity>> SON = ENTITIES.register("son", () ->
        EntityType.Builder.of(SonEntity::new, MobCategory.CREATURE).sized(0.3f, 0.75f)
            .clientTrackingRange(8).updateInterval(3).build("son"));
    public static final RegistryObject<EntityType<MamoEntity>> MAMO = ENTITIES.register("mamo", () ->
        EntityType.Builder.of(MamoEntity::new, MobCategory.CREATURE).sized(0.6f, 1.95f)
            .clientTrackingRange(10).updateInterval(3).build("mamo"));
    public static final RegistryObject<EntityType<CyberScooterEntity>> CYBER_SCOOTER = ENTITIES.register("cyber_scooter", () ->
        EntityType.Builder.of(CyberScooterEntity::new, MobCategory.MISC).sized(0.85f, 1.15f)
            .clientTrackingRange(48).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("cyber_scooter"));
    public static final RegistryObject<EntityType<SportsCarEntity>> SPORTS_CAR = ENTITIES.register("sports_car", () ->
        EntityType.Builder.of(SportsCarEntity::new, MobCategory.MISC).sized(2.3f, 1.75f)
            .clientTrackingRange(64).updateInterval(1).setShouldReceiveVelocityUpdates(true).build("sports_car"));
    public static final RegistryObject<EntityType<MathTutorEntity>> MATH_TUTOR = ENTITIES.register("math_tutor", () ->
        EntityType.Builder.of(MathTutorEntity::new, MobCategory.CREATURE).sized(0.6f, 1.9f)
            .clientTrackingRange(16).updateInterval(3).build("math_tutor"));
    public static final RegistryObject<EntityType<DanilaEntity>> DANILA = ENTITIES.register("danila", () ->
        EntityType.Builder.of(DanilaEntity::new, MobCategory.CREATURE).sized(0.6f, 1.8f)
            .clientTrackingRange(16).updateInterval(3).fireImmune().build("danila"));
    public static final RegistryObject<EntityType<SquirrelManEntity>> SQUIRREL_MAN = ENTITIES.register("squirrel_man", () ->
        EntityType.Builder.of(SquirrelManEntity::new, MobCategory.MONSTER).sized(0.75f, 2.05f)
            .clientTrackingRange(24).updateInterval(2).build("squirrel_man"));
}
