package com.vigoroushandshake.settlement;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class BuildersWandItem extends Item {
    public BuildersWandItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.settlement_system.builders_wand.copy"));
        tooltip.add(Component.translatable("tooltip.settlement_system.builders_wand.second_corner"));
        tooltip.add(Component.translatable("tooltip.settlement_system.builders_wand.workshop"));
    }
}
