package com.itmecasey.arcturrets.neoforge;

import com.itmecasey.arcturrets.block.SiegeCannonBlockEntity;
import com.itmecasey.arcturrets.client.ArcTurretsClient;
import com.itmecasey.arcturrets.client.SiegeCannonRenderer;
import net.minecraft.world.phys.AABB;

/** Client-only NeoForge wiring kept out of NeoForgeEntry so dedicated servers never verify client classes. */
final class NeoForgeClientInit {
    private NeoForgeClientInit() {
    }

    static void init() {
        ArcTurretsClient.siegeRenderer = () -> new SiegeCannonRenderer() {
            @Override
            public AABB getRenderBoundingBox(SiegeCannonBlockEntity cannon) {
                return AABB.INFINITE;
            }
        };
        ArcTurretsClient.init();
    }
}
