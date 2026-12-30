package com.itmecasey.arcturrets.neoforge;

import com.itmecasey.arcturrets.ArcTurrets;
import com.itmecasey.arcturrets.ModInfo;
import com.itmecasey.arcturrets.client.ArcTurretsClient;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;

@Mod(ModInfo.ID)
public final class NeoForgeEntry {
    public NeoForgeEntry() {
        ArcTurrets.init();
        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            ArcTurretsClient.siegeRenderer = () -> new com.itmecasey.arcturrets.client.SiegeCannonRenderer() {
                @Override
                public net.minecraft.world.phys.AABB getRenderBoundingBox(com.itmecasey.arcturrets.block.SiegeCannonBlockEntity cannon) {
                    return net.minecraft.world.phys.AABB.INFINITE;
                }
            };
            ArcTurretsClient.init();
        }
        if (System.getenv("MOD_SELFTEST") != null) {
            try {
                Class.forName("com.itmecasey.arcturrets.neoforge.dev.SelfTest").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("MOD_SELFTEST is set but the self test is not in this build (run with -PdevTools)", e);
            }
        }
        if (System.getProperty("arcturrets.showcase") != null) {
            try {
                Class.forName("com.itmecasey.arcturrets.neoforge.dev.Showcase").getMethod("install").invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("arcturrets.showcase is set but Showcase is not in this build (run with -PdevTools)", e);
            }
        }
    }
}
