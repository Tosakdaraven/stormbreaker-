package com.tosak.stormbreaker;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public class MjolnirEvents {
    @SubscribeEvent
    public void commands(RegisterCommandsEvent event) {
        // "/locate mjolnir" (precisa de cheats) e "/mjolnir" (qualquer jogador)
        event.getDispatcher().register(Commands.literal("locate")
                .then(Commands.literal("mjolnir").executes(c -> locate(c.getSource()))));
        event.getDispatcher().register(Commands.literal("mjolnir")
                .executes(c -> locate(c.getSource()))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2)).executes(c -> {
                    MjolnirData.get(c.getSource().getLevel()).choose(c.getSource().getServer().overworld());
                    return locate(c.getSource());
                })));
    }

    private static int locate(CommandSourceStack source) {
        MjolnirData data = MjolnirData.get(source.getLevel());
        String height = data.placed || data.taken ? String.valueOf(data.y) : "~";
        String key = data.taken ? "message.stormbreaker.last_seen" : "message.stormbreaker.locate";
        source.sendSuccess(() -> Component.translatable(key, data.x, height, data.z, data.dimension), false);
        return 1;
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.getServer().getTickCount() % 20 != 0) return;
        MjolnirData.get(event.getServer().overworld()).placeIfNear(event.getServer().overworld());
    }

    @SubscribeEvent
    public void pickup(EntityItemPickupEvent event) {
        if (event.getItem().getItem().is(StormbreakerMod.MJOLNIR.get())
                && event.getEntity() instanceof ServerPlayer player && !Worthiness.isWorthy(player)) {
            player.displayClientMessage(Component.translatable("message.stormbreaker.unworthy"), true);
            event.setCanceled(true);
        }
    }

    /** Se um indigno receber o martelo (baú, comando de outro), ele cai no chão. */
    @SubscribeEvent
    public void playerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)
                || player.tickCount % 5 != 0 || !player.isAlive()) return;
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(StormbreakerMod.MJOLNIR.get())) continue;
            if (!Worthiness.isWorthy(player)) {
                inventory.setItem(i, ItemStack.EMPTY);
                player.drop(stack, false);
                player.displayClientMessage(Component.translatable("message.stormbreaker.unworthy"), true);
            } else if (player.tickCount % 100 == 0) {
                MjolnirData.remember(player.level(), player.blockPosition());
            }
        }
    }
}
