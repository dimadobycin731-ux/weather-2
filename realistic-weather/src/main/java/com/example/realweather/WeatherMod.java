package com.example.realweather;

import com.example.realweather.client.WeatherClientConfig;
import com.example.realweather.registry.ModEntities;
import com.example.realweather.registry.ModItems;
import com.example.realweather.registry.ModSounds;
import com.example.realweather.registry.ModTabs;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(WeatherMod.MODID)
public class WeatherMod {
    public static final String MODID = "realweather";

    public WeatherMod() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModEntities.ENTITIES.register(bus);
        ModItems.ITEMS.register(bus);
        ModSounds.SOUNDS.register(bus);
        ModTabs.TABS.register(bus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, WeatherConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, WeatherClientConfig.SPEC);
    }
}
