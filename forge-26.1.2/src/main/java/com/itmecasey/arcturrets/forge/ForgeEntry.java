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
        if (System.getenv("MOD_SELFTEST") != null) {
            try {
                Class.forName("com.itmecasey.arcturrets.dev.SelfTest").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MOD_SELFTEST is set but SelfTest is not in this build (run with -PdevTools)", e);
            }
        }
    }
}
