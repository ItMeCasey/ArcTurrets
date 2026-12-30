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
        BarelyCoreClient.blockEntityRenderer(() -> ModContent.SIEGE_ENTITY, context -> new SiegeCannonRenderer());
        BarelyCoreClient.hudLayer(net.minecraft.resources.Identifier.fromNamespaceAndPath(com.itmecasey.arcturrets.ModInfo.ID, "siege_reticle"), SiegeHud::render);
        BarelyCoreClient.tick(mc -> {
            SiegeHud.tickShake(mc);
            if (SiegeHud.isPiloting(mc) && mc.gui.screen() == null && mc.options.keyAttack.isDown()) {
                com.itmecasey.barelycore.api.network.BarelyCorePayloads.sendToServer(
                        com.itmecasey.arcturrets.net.SiegeFirePayload.INSTANCE);
            }
        });
        FieldManualItem.openClient = () -> Minecraft.getInstance().gui.setScreen(new FieldManualScreen());
    }
}
