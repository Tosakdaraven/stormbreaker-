package com.tosak.stormbreaker;

import com.tosak.stormbreaker.client.ClientState;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Network {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            StormbreakerMod.rl("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private Network() {
    }

    public record ThrowKey() {
    }

    public record State(int entityId, boolean hasAxe, boolean flying) {
    }

    public static void register() {
        CHANNEL.registerMessage(0, ThrowKey.class, (msg, buf) -> {
        }, buf -> new ThrowKey(), Network::handleThrow, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, State.class, Network::encode, Network::decode, Network::handleState,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void encode(State msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId());
        buf.writeBoolean(msg.hasAxe());
        buf.writeBoolean(msg.flying());
    }

    private static State decode(FriendlyByteBuf buf) {
        return new State(buf.readVarInt(), buf.readBoolean(), buf.readBoolean());
    }

    private static void handleThrow(ThrowKey msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) ThrowState.toggle(player);
        });
        context.get().setPacketHandled(true);
    }

    private static void handleState(State msg, Supplier<NetworkEvent.Context> context) {
        context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> ClientState.update(msg.entityId(), msg.hasAxe(), msg.flying())));
        context.get().setPacketHandled(true);
    }

    public static void sendState(ServerPlayer player, boolean hasAxe, boolean flying) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new State(player.getId(), hasAxe, flying));
    }
}
