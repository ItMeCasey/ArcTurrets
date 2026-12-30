package com.itmecasey.arcturrets.item;

import com.itmecasey.arcturrets.BarrelType;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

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
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.arcturrets.barrel." + barrel.name().toLowerCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.arcturrets.barrel.stats",
                        String.format("%.1f", barrel.baseDamage()),
                        String.format("%.0f", barrel.baseRange()))
                .withStyle(ChatFormatting.DARK_AQUA));
    }
}
