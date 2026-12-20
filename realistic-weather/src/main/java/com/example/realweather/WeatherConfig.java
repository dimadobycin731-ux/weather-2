package com.example.realweather;

import net.minecraftforge.common.ForgeConfigSpec;

/** Common config: config/realweather-common.toml */
public final class WeatherConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue STORMS_ENABLED;
    public static final ForgeConfigSpec.DoubleValue STORM_CHANCE;
    public static final ForgeConfigSpec.DoubleValue TORNADO_CHANCE;
    public static final ForgeConfigSpec.IntValue MAX_EF;
    public static final ForgeConfigSpec.BooleanValue BLOCK_DAMAGE;
    public static final ForgeConfigSpec.BooleanValue ENTITY_EFFECTS;
    public static final ForgeConfigSpec.BooleanValue DEBRIS;
    public static final ForgeConfigSpec.DoubleValue MULTI_VORTEX;
    public static final ForgeConfigSpec.DoubleValue SPEED;
    public static final ForgeConfigSpec.DoubleValue LIFETIME;
    public static final ForgeConfigSpec.IntValue WARNING_RADIUS;
    public static final ForgeConfigSpec.BooleanValue SIREN;
    public static final ForgeConfigSpec.BooleanValue LIGHTNING;
    public static final ForgeConfigSpec.BooleanValue GUSTS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("storms");
        STORMS_ENABLED = b.comment("Supercell storm cells appear by themselves during thunderstorms in the Overworld")
                .define("naturalStorms", true);
        STORM_CHANCE = b.comment("Chance that a new storm cell forms (checked every 5 s near a random player while it thunders)")
                .defineInRange("stormChance", 0.12D, 0.0D, 1.0D);
        TORNADO_CHANCE = b.comment("Chance per second that a mature supercell drops a tornado (multiplied by storm intensity)")
                .defineInRange("tornadoChancePerSecond", 0.012D, 0.0D, 1.0D);
        LIGHTNING = b.comment("Storm cells strike lightning (can start fires)")
                .define("lightning", true);
        GUSTS = b.comment("Storm cells push exposed players with wind gusts")
                .define("gusts", true);
        b.pop();

        b.push("tornado");
        MAX_EF = b.comment("Highest Enhanced Fujita rating a natural tornado can get (0-5)")
                .defineInRange("maxEF", 5, 0, 5);
        BLOCK_DAMAGE = b.comment("Tornadoes destroy blocks (weak blocks first, stronger with higher EF)")
                .define("blockDamage", true);
        ENTITY_EFFECTS = b.comment("Tornadoes suck up and throw entities")
                .define("entityEffects", true);
        DEBRIS = b.comment("Destroyed blocks become flying debris (falling blocks) that rain down over the area")
                .define("debris", true);
        MULTI_VORTEX = b.comment("Multiplier for the chance of multi-vortex tornadoes (0 = never, 2 = twice as often)")
                .defineInRange("multiVortexChance", 1.0D, 0.0D, 2.0D);
        SPEED = b.comment("Forward speed multiplier")
                .defineInRange("speedMultiplier", 1.0D, 0.1D, 3.0D);
        LIFETIME = b.comment("Lifetime multiplier")
                .defineInRange("lifetimeMultiplier", 1.0D, 0.2D, 5.0D);
        b.pop();

        b.push("warnings");
        WARNING_RADIUS = b.comment("Players within this many blocks of a touching tornado get warnings")
                .defineInRange("warningRadius", 500, 50, 2000);
        SIREN = b.comment("Play the tornado siren near warned players")
                .define("siren", true);
        b.pop();
        SPEC = b.build();
    }

    private WeatherConfig() {}
}
