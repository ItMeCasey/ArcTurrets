package com.itmecasey.arcturrets.forge;

import com.itmecasey.arcturrets.ArcTurrets;
import com.itmecasey.arcturrets.ModInfo;
import com.itmecasey.arcturrets.client.ArcTurretsClient;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class ForgeEntry {
    public ForgeEntry() {
        ArcTurrets.init();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ArcTurretsClient.init();
        }
    }
}
