package com.example.realweather.item;

import com.example.realweather.entity.StormCellEntity;
import com.example.realweather.entity.TornadoEntity;
import com.example.realweather.event.WeatherEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Right-click: shows the nearest tornado (rating, distance, bearing) and the number of storm cells around. */
public class StormRadarItem extends Item {
    public StormRadarItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && level instanceof ServerLevel sl) {
            Vec3 me = player.position();
            List<TornadoEntity> tornadoes = sl.getEntitiesOfClass(TornadoEntity.class, AABB.ofSize(me, 2400D, 600D, 2400D));
            List<StormCellEntity> cells = sl.getEntitiesOfClass(StormCellEntity.class, AABB.ofSize(me, 3000D, 600D, 3000D));
            TornadoEntity nearest = null;
            double best = Double.MAX_VALUE;
            for (TornadoEntity t : tornadoes) {
                double d = t.distanceToSqr(me);
                if (d < best) {
                    best = d;
                    nearest = t;
                }
            }
            if (nearest == null) {
                player.displayClientMessage(Component.translatable("message.realweather.radar_clear", cells.size()), true);
            } else {
                double dx = nearest.getX() - me.x;
                double dz = nearest.getZ() - me.z;
                player.displayClientMessage(Component.translatable("message.realweather.radar_tornado",
                        "EF" + nearest.getEf(), Math.round(Math.sqrt(best)), Component.translatable(WeatherEvents.bearingKey(dx, dz)),
                        nearest.getSubs() > 0 ? Component.translatable("message.realweather.multi") : Component.empty(), cells.size()), true);
            }
            player.getCooldowns().addCooldown(this, 20);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
