package com.example.realweather.item;

import com.example.realweather.entity.TornadoEntity;
import com.example.realweather.event.WeatherEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Creative tool. Sneak + use cycles the preset; use on a block spawns that tornado there. */
public class TornadoSpawnerItem extends Item {
    private static final int[] EF = {0, 1, 2, 3, 4, 5, 2, 4};
    private static final boolean[] MULTI = {false, false, false, false, false, false, true, true};

    public TornadoSpawnerItem(Properties properties) {
        super(properties);
    }

    private static int preset(ItemStack stack) {
        CompoundTag t = stack.getTag();
        return t == null ? 2 : Math.floorMod(t.getInt("Preset"), EF.length);
    }

    private static Component label(int p) {
        return Component.translatable("message.realweather.preset", "EF" + EF[p],
                MULTI[p] ? Component.translatable("message.realweather.multi") : Component.empty());
    }

    private InteractionResult cycle(ItemStack stack, Player player, Level level) {
        if (!level.isClientSide) {
            int next = (preset(stack) + 1) % EF.length;
            stack.getOrCreateTag().putInt("Preset", next);
            player.displayClientMessage(label(next), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isShiftKeyDown()) {
            cycle(stack, player, level);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player != null && player.isShiftKeyDown()) {
            return cycle(ctx.getItemInHand(), player, ctx.getLevel());
        }
        if (!ctx.getLevel().isClientSide && ctx.getLevel() instanceof ServerLevel sl) {
            int p = preset(ctx.getItemInHand());
            Vec3 at = ctx.getClickLocation();
            TornadoEntity.create(sl, at.x, at.z, EF[p], MULTI[p], WeatherEvents.windHeading(sl), null);
            if (player != null) {
                player.displayClientMessage(label(p), true);
            }
        }
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level level, List<Component> tips, TooltipFlag flag) {
        tips.add(label(preset(stack)).copy().withStyle(ChatFormatting.GOLD));
        tips.add(Component.translatable("tooltip.realweather.spawner").withStyle(ChatFormatting.GRAY));
    }
}
