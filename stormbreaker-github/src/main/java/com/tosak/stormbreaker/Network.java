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

    public record State(int entityId, boolean hasWeapon, boolean cape, boolean flying) {
    }

    public record PowerKey() {
    }

    public record CapeClick() {
    }

    public record Impact() {
    }

    public record Effect(int type, double x, double y, double z) {
    }

    public static final int SHOCKWAVE = 0, SLAM = 1, STRIKE = 2, BIFROST = 3, BIFROST_END = 4, BIFROST_ARRIVE = 5;

    public record BifrostKey() {
    }

    public record StormKey() {
    }

    public record SlamAnim(int entityId) {
    }

    public record BifrostOpen() {
    }

    public record BifrostChoice(int destination) {
    }

    public static void register() {
        CHANNEL.registerMessage(0, ThrowKey.class, (msg, buf) -> {
        }, buf -> new ThrowKey(), Network::handleThrow, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, State.class, Network::encode, Network::decode, Network::handleState,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, PowerKey.class, (msg, buf) -> {
        }, buf -> new PowerKey(), (msg, context) -> onServer(context, Powers::use),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(3, CapeClick.class, (msg, buf) -> {
        }, buf -> new CapeClick(), (msg, context) -> onServer(context, CapeSlot::click),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(5, Impact.class, (msg, buf) -> {
        }, buf -> new Impact(), (msg, context) -> onServer(context, Dash::impact),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(6, BifrostKey.class, (msg, buf) -> {
        }, buf -> new BifrostKey(), (msg, context) -> onServer(context, Bifrost::start),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(7, BifrostOpen.class, (msg, buf) -> {
        }, buf -> new BifrostOpen(), (msg, context) -> {
            context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                    () -> () -> com.tosak.stormbreaker.client.BifrostClient.open()));
            context.get().setPacketHandled(true);
        }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(8, BifrostChoice.class, (msg, buf) -> buf.writeVarInt(msg.destination()),
                buf -> new BifrostChoice(buf.readVarInt()),
                (msg, context) -> onServer(context, player -> Bifrost.choose(player, msg.destination())),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(9, StormKey.class, (msg, buf) -> {
        }, buf -> new StormKey(), (msg, context) -> onServer(context, Powers::storm),
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(10, SlamAnim.class, (msg, buf) -> buf.writeVarInt(msg.entityId()),
                buf -> new SlamAnim(buf.readVarInt()), (msg, context) -> {
                    context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientState.slam(msg.entityId())));
                    context.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(4, Effect.class, (msg, buf) -> {
            buf.writeVarInt(msg.type());
            buf.writeDouble(msg.x());
            buf.writeDouble(msg.y());
            buf.writeDouble(msg.z());
        }, buf -> new Effect(buf.readVarInt(), buf.readDouble(), buf.readDouble(), buf.readDouble()),
                (msg, context) -> {
                    context.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientState.addEffect(msg.type(), msg.x(), msg.y(), msg.z())));
                    context.get().setPacketHandled(true);
                }, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static void encode(State msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId());
        buf.writeBoolean(msg.hasWeapon());
        buf.writeBoolean(msg.cape());
        buf.writeBoolean(msg.flying());
    }

    private static State decode(FriendlyByteBuf buf) {
        return new State(buf.readVarInt(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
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
                () -> () -> ClientState.update(msg.entityId(), msg.hasWeapon(), msg.cape(), msg.flying())));
        context.get().setPacketHandled(true);
    }

    private static void onServer(Supplier<NetworkEvent.Context> context, java.util.function.Consumer<ServerPlayer> action) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = context.get().getSender();
            if (player != null) action.accept(player);
        });
        context.get().setPacketHandled(true);
    }

    public static void sendState(ServerPlayer player, boolean hasWeapon, boolean cape, boolean flying) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new State(player.getId(), hasWeapon, cape, flying));
    }

    public static void openBifrost(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new BifrostOpen());
    }

    public static void sendSlam(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new SlamAnim(player.getId()));
    }

    public static void sendEffect(ServerPlayer player, int type, net.minecraft.world.phys.Vec3 at) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new Effect(type, at.x, at.y, at.z));
    }
}
