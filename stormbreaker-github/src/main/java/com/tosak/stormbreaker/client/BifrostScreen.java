package com.tosak.stormbreaker.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class BifrostScreen extends Screen {
    public BifrostScreen() {
        super(Component.literal("Bifrost"));
    }

    @Override
    protected void init() {
        String[] names = {"Overworld", "Nether", "The End"};
        for (int i = 0; i < names.length; i++) {
            int destination = i;
            addRenderableWidget(Button.builder(Component.literal(names[i]), button -> {
                BifrostClient.choose(destination);
                onClose();
            }).bounds(width / 2 - 75, height / 2 - 30 + i * 26, 150, 20).build());
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 52, 0xFFFFE066);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** Fechar com Esc cancela a viagem. */
    @Override
    public void removed() {
        BifrostClient.choose(-1);
    }
}
