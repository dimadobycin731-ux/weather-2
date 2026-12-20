package com.example.realweather.registry;

import com.example.realweather.WeatherMod;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, WeatherMod.MODID);

    public static final RegistryObject<SoundEvent> TORNADO_LOOP = reg("tornado_loop");
    public static final RegistryObject<SoundEvent> SIREN = reg("siren");

    private static RegistryObject<SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation(WeatherMod.MODID, name)));
    }

    private ModSounds() {}
}
