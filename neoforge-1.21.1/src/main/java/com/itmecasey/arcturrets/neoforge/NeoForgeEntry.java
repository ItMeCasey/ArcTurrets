package com.itmecasey.arcturrets.neoforge;

import com.itmecasey.arcturrets.ArcTurrets;
import com.itmecasey.arcturrets.ModInfo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        ArcTurrets.init();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForgeClientInit.init();
        }
    }
}
