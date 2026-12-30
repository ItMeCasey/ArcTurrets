package com.itmecasey.arcturrets.fabric;

import com.itmecasey.arcturrets.client.ArcTurretsClient;
import net.fabricmc.api.ClientModInitializer;

public final class FabricClientEntry implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ArcTurretsClient.init();
    }
}
