package com.itmecasey.arcturrets.client;

import com.itmecasey.arcturrets.Menus;
import com.itmecasey.arcturrets.ModContent;
import com.itmecasey.arcturrets.VersionCompat;
import com.itmecasey.arcturrets.item.FieldManualItem;
import com.itmecasey.barelycore.api.client.BarelyCoreClient;
import net.minecraft.client.Minecraft;

/** Client-only registration for Arc Turrets screens, renderer, and Field Manual opener. */
public final class ArcTurretsClient {
    private ArcTurretsClient() {
    }

    /** Loader hook so NeoForge can return AABB.INFINITE for the oversized Siege Cannon. */
    public static java.util.function.Supplier<SiegeCannonRenderer> siegeRenderer = SiegeCannonRenderer::new;

    public static void init() {
        BarelyCoreClient.screen(Menus.TURRET, TurretScreen::new);
        BarelyCoreClient.blockEntityRenderer(() -> ModContent.TURRET_ENTITY, context -> new TurretRenderer());
        BarelyCoreClient.blockEntityRenderer(() -> ModContent.SIEGE_ENTITY, context -> siegeRenderer.get());
        BarelyCoreClient.hudLayer(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(com.itmecasey.arcturrets.ModInfo.ID, "siege_reticle"), SiegeHud::render);
        final int[] fireDelay = {0};
        BarelyCoreClient.tick(mc -> {
            SiegeHud.tickShake(mc);
            if (fireDelay[0] > 0) {
                fireDelay[0]--;
            }
            if (SiegeHud.isPiloting(mc) && !VersionCompat.hasScreen(mc) && mc.options.keyAttack.isDown() && fireDelay[0] <= 0) {
                com.itmecasey.barelycore.api.network.BarelyCorePayloads.sendToServer(
                        com.itmecasey.arcturrets.net.SiegeFirePayload.INSTANCE);
                fireDelay[0] = 6;
            }
        });
        FieldManualItem.openClient = () -> VersionCompat.openScreen(Minecraft.getInstance(), new FieldManualScreen());
    }
}
