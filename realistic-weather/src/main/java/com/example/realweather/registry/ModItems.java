package com.example.realweather.registry;

import com.example.realweather.WeatherMod;
import com.example.realweather.item.StormRadarItem;
import com.example.realweather.item.TornadoSpawnerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, WeatherMod.MODID);

    public static final RegistryObject<Item> STORM_RADAR = ITEMS.register("storm_radar",
            () -> new StormRadarItem(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> TORNADO_SPAWNER = ITEMS.register("tornado_spawner",
            () -> new TornadoSpawnerItem(new Item.Properties().stacksTo(1).rarity(Rarity.EPIC)));

    private ModItems() {}
}
