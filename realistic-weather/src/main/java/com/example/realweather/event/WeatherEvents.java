package com.example.realweather.event;

import com.example.realweather.WeatherConfig;
import com.example.realweather.WeatherMod;
import com.example.realweather.entity.StormCellEntity;
import com.example.realweather.entity.TornadoEntity;
import com.example.realweather.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Natural supercell formation during thunderstorms, tornado warnings and the siren. */
@Mod.EventBusSubscriber(modid = WeatherMod.MODID)
public final class WeatherEvents {
    private static final Map<UUID, Set<UUID>> WARNED = new HashMap<>();
    private static long lastSiren = -1000L;

    private WeatherEvents() {}

    /** Prevailing wind of the current day as a math angle (0 = east, PI/2 = north). Storms move along it. */
    public static float windHeading(ServerLevel level) {
        long day = level.getGameTime() / 24000L;
        long h = (day * 2654435761L) % 1000L;
        return (float) (h / 1000D * Math.PI * 2D);
    }

    /** Language key of the 8-point compass direction from the player to the given offset. */
    public static String bearingKey(double dx, double dz) {
        double deg = (Math.toDegrees(Math.atan2(dx, -dz)) + 360D) % 360D;   // 0 = north, clockwise
        int idx = (int) Math.round(deg / 45D) % 8;
        return "dir.realweather." + idx;
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        WeatherCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        long t = level.getGameTime();
        if (t % 100L == 0L && WeatherConfig.STORMS_ENABLED.get()) {
            trySpawnStorm(level);
        }
        if (t % 20L == 0L) {
            warnPlayers(level);
        }
    }

    private static void trySpawnStorm(ServerLevel level) {
        if (!level.isThundering()) {
            return;
        }
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            return;
        }
        RandomSource rnd = level.random;
        if (rnd.nextDouble() > WeatherConfig.STORM_CHANCE.get()) {
            return;
        }
        ServerPlayer p = players.get(rnd.nextInt(players.size()));
        if (p.isSpectator()) {
            return;
        }
        List<StormCellEntity> near = level.getEntitiesOfClass(StormCellEntity.class, AABB.ofSize(p.position(), 1400D, 600D, 1400D));
        if (near.size() >= 2) {
            return;
        }
        int view = level.getServer().getPlayerList().getViewDistance();
        double dist = Mth.clamp(Math.min(300D, view * 16D - 48D), 100D, 300D);
        float h = windHeading(level);
        double x = p.getX() - Math.cos(h) * dist;     // upwind of the player, drifting towards them
        double z = p.getZ() + Math.sin(h) * dist;
        if (!level.isLoaded(BlockPos.containing(x, 64D, z))) {
            return;
        }
        StormCellEntity.create(level, x, z, h, 0.45F + rnd.nextFloat() * 0.55F, false);
    }

    private static void warnPlayers(ServerLevel level) {
        double radius = WeatherConfig.WARNING_RADIUS.get();
        long now = level.getGameTime();
        boolean sirenDue = WeatherConfig.SIREN.get() && now - lastSiren >= 200L;
        boolean sirenPlayed = false;
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator()) {
                continue;
            }
            List<TornadoEntity> list = level.getEntitiesOfClass(TornadoEntity.class, p.getBoundingBox().inflate(radius, 400D, radius));
            TornadoEntity nearest = null;
            double best = radius * radius;
            for (TornadoEntity t : list) {
                if (TornadoEntity.funnelProgress(t.getAge()) < 0.6F) {
                    continue;   // warn once the funnel is actually visible
                }
                double d = t.distanceToSqr(p);
                if (d < best) {
                    best = d;
                    nearest = t;
                }
            }
            if (nearest == null) {
                continue;
            }
            double dx = nearest.getX() - p.getX();
            double dz = nearest.getZ() - p.getZ();
            p.displayClientMessage(Component.translatable("message.realweather.warning", "EF" + nearest.getEf(),
                    Math.round(Math.sqrt(best)), Component.translatable(bearingKey(dx, dz)),
                    nearest.getSubs() > 0 ? Component.translatable("message.realweather.multi") : Component.empty()), true);
            Set<UUID> seen = WARNED.computeIfAbsent(p.getUUID(), k -> new HashSet<>());
            if (seen.size() > 64) {
                seen.clear();
            }
            if (seen.add(nearest.getUUID())) {
                p.sendSystemMessage(Component.translatable("message.realweather.warning_chat").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            }
            if (sirenDue) {
                level.playSound(null, p.getX(), p.getY(), p.getZ(), ModSounds.SIREN.get(), SoundSource.AMBIENT, 3.0F, 1.0F);
                sirenPlayed = true;
            }
        }
        if (sirenPlayed) {
            lastSiren = now;
        }
    }
}
