package com.itmecasey.arcturrets.net;

import com.itmecasey.arcturrets.ModInfo;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** C2S packet sent when the seated Siege Cannon pilot left-clicks to fire manually. */
// core-bypass: BarelyCorePayloads.playToServer requires a CustomPacketPayload record
public record SiegeFirePayload() implements CustomPacketPayload {
    public static final SiegeFirePayload INSTANCE = new SiegeFirePayload();
    public static final Type<SiegeFirePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ModInfo.ID, "siege_fire"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SiegeFirePayload> CODEC = StreamCodec.unit(INSTANCE);

    @Override
    // core-bypass: CustomPacketPayload interface method
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
