package com.hearthclimate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

public record ClimateReading(int temperature) implements CustomPacketPayload {
    public static final Type<ClimateReading> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HearthClimate.ID, "reading"));
    public static volatile Integer latest;
    public static volatile Integer exhaustion;
    public static volatile Integer thirst;
    public static final StreamCodec<RegistryFriendlyByteBuf, ClimateReading> CODEC = new StreamCodec<>() {
        @Override public ClimateReading decode(RegistryFriendlyByteBuf buffer) { return new ClimateReading(buffer.readVarInt()); }
        @Override public void encode(RegistryFriendlyByteBuf buffer, ClimateReading value) { buffer.writeVarInt(value.temperature); }
    };

    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(TYPE, CODEC, (payload, context) -> context.enqueueWork(() -> latest = payload.temperature));
        registrar.playToClient(Exhaustion.TYPE, Exhaustion.CODEC,
            (payload, context) -> context.enqueueWork(() -> exhaustion = payload.value));
        registrar.playToClient(ThirstReading.TYPE, ThirstReading.CODEC,
            (payload, context) -> context.enqueueWork(() -> thirst = payload.value()));
    }

    static void send(ServerPlayer player, int temperature, int exhaustionValue, int thirstValue) {
        PacketDistributor.sendToPlayer(player, new ClimateReading(temperature));
        PacketDistributor.sendToPlayer(player, new Exhaustion(exhaustionValue));
        PacketDistributor.sendToPlayer(player, new ThirstReading(thirstValue));
    }

    public record Exhaustion(int value) implements CustomPacketPayload {
        public static final Type<Exhaustion> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HearthClimate.ID, "exhaustion"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Exhaustion> CODEC = new StreamCodec<>() {
            @Override public Exhaustion decode(RegistryFriendlyByteBuf buffer) { return new Exhaustion(buffer.readVarInt()); }
            @Override public void encode(RegistryFriendlyByteBuf buffer, Exhaustion value) { buffer.writeVarInt(value.value); }
        };
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }
}
