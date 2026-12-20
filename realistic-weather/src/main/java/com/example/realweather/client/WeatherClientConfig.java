package com.example.realweather.client;

import net.minecraftforge.common.ForgeConfigSpec;

/** Client config: config/realweather-client.toml (visuals only). */
public final class WeatherClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue QUALITY;
    public static final ForgeConfigSpec.DoubleValue SHAKE;
    public static final ForgeConfigSpec.DoubleValue PARTICLES;
    public static final ForgeConfigSpec.BooleanValue ROAR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("visuals");
        QUALITY = b.comment("Mesh detail of funnels and clouds: 1 = low, 2 = medium, 3 = high")
                .defineInRange("quality", 2, 1, 3);
        SHAKE = b.comment("Camera shake near a tornado (0 = off)")
                .defineInRange("cameraShake", 1.0D, 0.0D, 3.0D);
        PARTICLES = b.comment("Density of dust/debris particles around the tornado base (0.2 for weak PCs)")
                .defineInRange("particleDensity", 1.0D, 0.0D, 3.0D);
        ROAR = b.comment("Play the tornado roar")
                .define("roar", true);
        b.pop();
        SPEC = b.build();
    }

    private WeatherClientConfig() {}
}
