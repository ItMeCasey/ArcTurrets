package com.itmecasey.arcturrets.compat.smwti;

import com.itmecasey.arcturrets.BarrelType;
import com.itmecasey.arcturrets.TurretUpgrades;
import com.itmecasey.arcturrets.block.SiegeCannonBlockEntity;
import com.itmecasey.arcturrets.block.TurretMountBlockEntity;
import com.itmecasey.smwti.api.CommonRegistration;
import com.itmecasey.smwti.api.ISmwtiPlugin;
import com.itmecasey.smwti.api.SmwtiPlugin;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/** Show Me What This Is integration: displays energy bar, installed barrel head, and range for turrets and Siege Cannons. */
@SmwtiPlugin
public class ArcTurretsSmwtiPlugin implements ISmwtiPlugin {
    @Override
    public void register(CommonRegistration registration) {
        registration.serverBlock((tooltip, level, pos, entity, detailed) -> {
            if (entity instanceof SiegeCannonBlockEntity cannon) {
                int energy = cannon.energy();
                int cap = SiegeCannonBlockEntity.CAPACITY;
                float frac = net.minecraft.util.Mth.clamp((float) energy / cap, 0.0F, 1.0F);
                tooltip.bar(Component.literal(String.format(Locale.US, "%,d / %,d FE", energy, cap)),
                        frac, cannon.color());
                tooltip.add(Component.literal("Range: " + (int) SiegeCannonBlockEntity.RANGE
                        + " blocks | Muffler: " + cannon.mufflerLevel() + "/5"));
                return;
            }
            if (!(entity instanceof TurretMountBlockEntity turret)) {
                return;
            }
            int energy = turret.energy();
            int cap = turret.capacity();
            float frac = cap > 0 ? net.minecraft.util.Mth.clamp((float) energy / cap, 0.0F, 1.0F) : 0.0F;
            tooltip.bar(Component.literal(String.format(Locale.US, "%,d / %,d FE", energy, cap)),
                    frac, turret.settings().color());
            BarrelType barrel = turret.barrel();
            if (barrel != null) {
                double range = TurretUpgrades.range(barrel, turret.chipMap());
                tooltip.add(Component.translatable("tooltip.arcturrets.smwti.barrel",
                        Component.translatable("item.arcturrets." + barrel.id()),
                        String.format(Locale.US, "%.0f", range)));
            } else {
                tooltip.add(Component.translatable("tooltip.arcturrets.mount.empty"));
            }
        });
    }
}
