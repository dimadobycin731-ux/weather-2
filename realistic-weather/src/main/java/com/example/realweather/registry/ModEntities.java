package com.example.realweather.registry;

import com.example.realweather.WeatherMod;
import com.example.realweather.entity.StormCellEntity;
import com.example.realweather.entity.TornadoEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, WeatherMod.MODID);

    public static final RegistryObject<EntityType<TornadoEntity>> TORNADO = ENTITIES.register("tornado",
            () -> EntityType.Builder.<TornadoEntity>of(TornadoEntity::new, MobCategory.MISC)
                    .fireImmune().sized(1.0F, 1.0F).clientTrackingRange(32).updateInterval(1)
                    .build(WeatherMod.MODID + ":tornado"));

    public static final RegistryObject<EntityType<StormCellEntity>> STORM_CELL = ENTITIES.register("storm_cell",
            () -> EntityType.Builder.<StormCellEntity>of(StormCellEntity::new, MobCategory.MISC)
                    .fireImmune().sized(1.0F, 1.0F).clientTrackingRange(32).updateInterval(3)
                    .build(WeatherMod.MODID + ":storm_cell"));

    private ModEntities() {}
}
