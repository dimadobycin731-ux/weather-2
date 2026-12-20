package com.example.realweather.registry;

import com.example.realweather.WeatherMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

public final class ModTabs {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, WeatherMod.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.realweather"))
            .icon(() -> new ItemStack(ModItems.STORM_RADAR.get()))
            .displayItems((params, out) -> {
                out.accept(ModItems.STORM_RADAR.get());
                out.accept(ModItems.TORNADO_SPAWNER.get());
            })
            .build());

    private ModTabs() {}
}
