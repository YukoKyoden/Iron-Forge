package com.hearthclimate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record ThirstReading(int value) implements CustomPacketPayload {
    public static final Type<ThirstReading> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HearthClimate.ID, "thirst"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ThirstReading> CODEC = new StreamCodec<>() {
        @Override public ThirstReading decode(RegistryFriendlyByteBuf buffer) { return new ThirstReading(buffer.readVarInt()); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ThirstReading value) { buffer.writeVarInt(value.value); }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
