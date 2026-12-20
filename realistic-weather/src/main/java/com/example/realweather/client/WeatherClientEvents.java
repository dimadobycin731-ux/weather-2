package com.example.realweather.client;

import com.example.realweather.WeatherMod;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = WeatherMod.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class WeatherClientEvents {
    private WeatherClientEvents() {}

    @SubscribeEvent
    public static void onCamera(ViewportEvent.ComputeCameraAngles event) {
        float amp = WeatherClientFX.shake();
        if (amp <= 0.01F) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        double t = (mc.level != null ? mc.level.getGameTime() : 0L) + event.getPartialTick();
        event.setPitch(event.getPitch() + (float) Math.sin(t * 2.9D) * amp * 0.6F);
        event.setYaw(event.getYaw() + (float) Math.sin(t * 3.7D + 1.3D) * amp * 0.6F);
        event.setRoll(event.getRoll() + (float) Math.sin(t * 4.3D + 2.1D) * amp * 0.8F);
    }
}
