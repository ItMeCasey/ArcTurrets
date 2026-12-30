package com.itmecasey.arcturrets.item;

import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.ModContent;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

/** Turret Mount BlockItem displaying preserved energy, barrel head, and upgrade chips in its tooltip. */
public class TurretMountItem extends BlockItem {
    public TurretMountItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    @SuppressWarnings("deprecation")
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        String barrelId = stack.get(ModContent.BARREL);
        BarrelType barrel = BarrelType.byId(barrelId);
        if (barrel != null) {
            tooltip.accept(Component.translatable("tooltip.arcturrets.mount.barrel",
                    Component.translatable("item.arcturrets." + barrel.id())).withStyle(ChatFormatting.AQUA));
        } else {
            tooltip.accept(Component.translatable("tooltip.arcturrets.mount.empty").withStyle(ChatFormatting.GRAY));
        }
        int energy = stack.getOrDefault(ModContent.ENERGY, 0);
        if (energy > 0) {
            tooltip.accept(Component.translatable("tooltip.arcturrets.mount.energy",
                    String.format(Locale.US, "%,d", energy)).withStyle(ChatFormatting.GREEN));
        }
        Map<String, Integer> chips = stack.get(ModContent.CHIPS);
        if (chips != null && !chips.isEmpty()) {
            tooltip.accept(Component.translatable("tooltip.arcturrets.mount.chips", chips.size())
                    .withStyle(ChatFormatting.YELLOW));
        }
    }
}
