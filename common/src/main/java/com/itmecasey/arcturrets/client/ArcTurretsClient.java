package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.Menus;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.item.FieldManualItem;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import net.minecraft.client.Minecraft;

/** Client-only registration for Arc Turrets screens, renderer, and Field Manual opener. */
public final class ArcTurretsClient {
    private ArcTurretsClient() {
    }

    public static void init() {
        BarelyCoreClient.screen(Menus.TURRET, TurretScreen::new);
        BarelyCoreClient.blockEntityRenderer(() -> ModContent.TURRET_ENTITY, context -> new TurretRenderer());
        FieldManualItem.openClient = () -> Minecraft.getInstance().gui.setScreen(new FieldManualScreen());
    }
}
