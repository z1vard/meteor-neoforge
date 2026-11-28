/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.tooltip;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;

public class BookTooltipComponent implements ClientTooltipComponent, MeteorTooltipData {
    private static final ResourceLocation TEXTURE_BOOK_BACKGROUND = ResourceLocation.parse("textures/gui/book.png");

    private final Component page;

    public BookTooltipComponent(Component page) {
        this.page = page;
    }

    @Override
    public ClientTooltipComponent getComponent() {
        return this;
    }

    @Override
    public int getHeight() {
        return 134;
    }

    @Override
    public int getWidth(Font textRenderer) {
        return 112;
    }

    @Override
    public void renderImage(Font textRenderer, int x, int y, GuiGraphics context) {
        // Background
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        context.blit(TEXTURE_BOOK_BACKGROUND, x, y, 0, 12, 0, 112, 134, 179, 179);

        // Content
        PoseStack matrices = context.pose();
        matrices.pushPose();
        matrices.translate(x + 16, y + 12, 1);
        matrices.scale(0.7f, 0.7f, 1f);
        int offset = 0;
        for (FormattedCharSequence line : textRenderer.split(page, 112)) {
            context.drawString(textRenderer, line, 0, offset, 0x000000, false);
            offset += 8;
        }
        matrices.popPose();
    }
}
