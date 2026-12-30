package com.itmecasey.arcturrets.fabric;

import com.itmecasey.arcturrets.ArcTurrets;
import net.fabricmc.api.ModInitializer;

public final class FabricEntry implements ModInitializer {
    @Override
    public void onInitialize() {
        ArcTurrets.init();
    }
}
