package com.example.realweather.event;

import com.example.realweather.entity.StormCellEntity;
import com.example.realweather.entity.TornadoEntity;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** /tornado spawn <ef 0-5> [multi] | storm | clear | info   (operators only) */
public final class WeatherCommands {
    private WeatherCommands() {}

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tornado")
                .requires(src -> src.hasPermission(2))
                .then(Commands.literal("spawn")
                        .then(Commands.argument("ef", IntegerArgumentType.integer(0, 5))
                                .executes(c -> spawn(c.getSource(), IntegerArgumentType.getInteger(c, "ef"), false))
                                .then(Commands.literal("multi")
                                        .executes(c -> spawn(c.getSource(), IntegerArgumentType.getInteger(c, "ef"), true)))))
                .then(Commands.literal("storm").executes(c -> storm(c.getSource())))
                .then(Commands.literal("clear").executes(c -> clear(c.getSource())))
                .then(Commands.literal("info").executes(c -> info(c.getSource()))));
    }

    private static int spawn(CommandSourceStack src, int ef, boolean multi) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ServerLevel sl = src.getLevel();
        Vec3 look = p.getLookAngle();
        double x = p.getX() + look.x * 45D;
        double z = p.getZ() + look.z * 45D;
        if (!sl.isLoaded(BlockPos.containing(x, 64D, z))) {
            src.sendFailure(Component.literal("That spot is not loaded"));
            return 0;
        }
        float heading = (float) (Math.atan2(-look.z, look.x) + Math.PI / 2D);   // crosses in front of you
        TornadoEntity.create(sl, x, z, ef, multi, heading, null);
        src.sendSuccess(() -> Component.literal("Spawned EF" + ef + (multi ? " multi-vortex" : "") + " tornado"), true);
        return 1;
    }

    private static int storm(CommandSourceStack src) throws CommandSyntaxException {
        ServerPlayer p = src.getPlayerOrException();
        ServerLevel sl = src.getLevel();
        float h = WeatherEvents.windHeading(sl);
        double x = p.getX() - Math.cos(h) * 170D;
        double z = p.getZ() + Math.sin(h) * 170D;
        if (!sl.isLoaded(BlockPos.containing(x, 64D, z))) {
            src.sendFailure(Component.literal("The upwind area is not loaded - stand still for a moment or raise the view distance"));
            return 0;
        }
        StormCellEntity.create(sl, x, z, h, 1.0F, true);
        src.sendSuccess(() -> Component.literal("A supercell forms upwind and drifts towards you; it drops a tornado in about 30 seconds"), true);
        return 1;
    }

    private static int clear(CommandSourceStack src) {
        int n = 0;
        for (Entity e : src.getLevel().getAllEntities()) {
            if (e instanceof TornadoEntity || e instanceof StormCellEntity) {
                e.discard();
                n++;
            }
        }
        final int removed = n;
        src.sendSuccess(() -> Component.literal("Removed " + removed + " tornadoes / storm cells"), true);
        return n;
    }

    private static int info(CommandSourceStack src) {
        int n = 0;
        for (Entity e : src.getLevel().getAllEntities()) {
            if (e instanceof TornadoEntity t) {
                n++;
                String line = "Tornado EF" + t.getEf() + (t.getSubs() > 0 ? " (" + t.getSubs() + " vortices)" : "")
                        + " at " + Math.round(t.getX()) + ", " + Math.round(t.getZ()) + "  age " + t.getAge() / 20 + "s of " + t.getLife() / 20 + "s";
                src.sendSuccess(() -> Component.literal(line), false);
            } else if (e instanceof StormCellEntity c) {
                n++;
                String line = "Storm cell at " + Math.round(c.getX()) + ", " + Math.round(c.getZ()) + "  intensity " + Math.round(c.getIntensity() * 100F) + "%";
                src.sendSuccess(() -> Component.literal(line), false);
            }
        }
        if (n == 0) {
            src.sendSuccess(() -> Component.literal("No tornadoes or storm cells are loaded"), false);
        }
        return n;
    }
}
