package com.example.realweather;

import net.minecraft.util.Mth;

/** Enhanced Fujita scale, gameplay-scaled. Radii/heights are in blocks, speeds in blocks per tick. */
public enum EfScale {
    //   core  height wind  hardness scour travel seconds
    EF0(3F, 45, 0.30F, 0.4F, 0, 0.40F, 70),
    EF1(5F, 58, 0.42F, 0.9F, 0, 0.42F, 100),
    EF2(8F, 72, 0.58F, 2.1F, 0, 0.45F, 140),
    EF3(12F, 88, 0.76F, 3.0F, 1, 0.45F, 180),
    EF4(18F, 100, 0.98F, 5.0F, 2, 0.50F, 230),
    EF5(26F, 115, 1.25F, 10.0F, 3, 0.50F, 290);

    /** Radius of peak wind (the damage swath is ~1.35x this). */
    public final float coreRadius;
    public final int height;
    /** Peak tangential wind that entities are pushed towards. */
    public final float windSpeed;
    /** Blocks with a destroy time up to this value can be ripped out. */
    public final float hardness;
    /** How many layers of natural ground can be scoured away. */
    public final int scour;
    public final float travel;
    public final int seconds;

    EfScale(float coreRadius, int height, float windSpeed, float hardness, int scour, float travel, int seconds) {
        this.coreRadius = coreRadius;
        this.height = height;
        this.windSpeed = windSpeed;
        this.hardness = hardness;
        this.scour = scour;
        this.travel = travel;
        this.seconds = seconds;
    }

    public static EfScale of(int ef) {
        EfScale[] v = values();
        return v[Mth.clamp(ef, 0, v.length - 1)];
    }
}
