package com.hearthclimate;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.server.level.ServerPlayer;

public record ClimateSync(int temperature, int hydration, int fatigue) implements CustomPacketPayload {
    public static final Type<ClimateSync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(HearthClimate.ID, "status"));
    public static volatile ClimateSync latest;
    public static final StreamCodec<RegistryFriendlyByteBuf, ClimateSync> CODEC = new StreamCodec<>() {
        public ClimateSync decode(RegistryFriendlyByteBuf b) {
            return new ClimateSync(b.readVarInt(), b.readVarInt(), b.readVarInt());
        }
        public void encode(RegistryFriendlyByteBuf b, ClimateSync s) {
            b.writeVarInt(s.temperature);
            b.writeVarInt(s.hydration);
            b.writeVarInt(s.fatigue);
        }
    };
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (payload, context) ->
            context.enqueueWork(() -> latest = payload));
    }

    static void send(ServerPlayer player, int temperature, int hydration, int fatigue) {
        PacketDistributor.sendToPlayer(player, new ClimateSync(temperature, hydration, fatigue));
    }
}
