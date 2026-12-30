package com.itmecasey.arcturrets.net;

import com.itmecasey.arcturrets.ModInfo;
import com.itmecasey.barelycore.api.network.BarelyCorePayload;
import com.itmecasey.barelycore.api.network.PayloadCodec;
import com.itmecasey.barelycore.api.network.PayloadType;
import net.minecraft.resources.ResourceLocation;

/** Empty C2S packet sent while a seated Siege Cannon pilot holds left click (1.20.1 PayloadCodec). */
public record SiegeFirePayload() implements BarelyCorePayload {
    public static final SiegeFirePayload INSTANCE = new SiegeFirePayload();
    public static final PayloadType<SiegeFirePayload> TYPE = new PayloadType<>(
            ResourceLocation.tryBuild(ModInfo.ID, "siege_fire"));
    public static final PayloadCodec<SiegeFirePayload> CODEC = PayloadCodec.of((buf, p) -> { }, buf -> INSTANCE);

    @Override
    public PayloadType<? extends BarelyCorePayload> type() {
        return TYPE;
    }
}
