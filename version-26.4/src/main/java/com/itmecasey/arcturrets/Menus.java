package com.itmecasey.arcturrets;

import com.itmecasey.arcturrets.menu.TurretMenu;
import com.itmecasey.barelycore.api.menu.BarelyCoreMenu;
import net.minecraft.core.BlockPos;

/** Shared menu handles registered during mod startup. */
public final class Menus {
    public static BarelyCoreMenu<TurretMenu, BlockPos> TURRET;

    private Menus() {
    }
}
