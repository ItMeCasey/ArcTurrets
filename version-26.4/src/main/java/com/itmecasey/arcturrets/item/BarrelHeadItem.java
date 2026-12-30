package com.itmecasey.arcturrets.item;

import com.itmecasey.arcturrets.BarrelType;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

/** A swappable turret barrel head item. */
public class BarrelHeadItem extends Item {
    private final BarrelType barrel;

    public BarrelHeadItem(Properties properties, BarrelType barrel) {
        super(properties);
        this.barrel = barrel;
    }

    public BarrelType barrel() {
        return barrel;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.arcturrets.barrel." + barrel.name().toLowerCase(java.util.Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.arcturrets.barrel.stats",
                        String.format("%.1f", barrel.baseDamage()),
                        String.format("%.0f", barrel.baseRange()))
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
