/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.tooltip;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.render.BetterTooltips;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;

import static meteordevelopment.meteorclient.MeteorClient.mc;

public class MapTooltipComponent implements ClientTooltipComponent, MeteorTooltipData {
    private static final ResourceLocation TEXTURE_MAP_BACKGROUND = ResourceLocation.parse("textures/map/map_background.png");
    private final int mapId;

    public MapTooltipComponent(int mapId) {
        this.mapId = mapId;
    }

    @Override
    public int getHeight() {
        double scale = Modules.get().get(BetterTooltips.class).mapsScale.get();
        return (int) ((128 + 16) * scale) + 2;
    }

    @Override
    public int getWidth(Font textRenderer) {
        double scale = Modules.get().get(BetterTooltips.class).mapsScale.get();
        return (int) ((128 + 16) * scale);
    }

    @Override
    public ClientTooltipComponent getComponent() {
        return this;
    }

    @Override
    public void renderImage(Font textRenderer, int x, int y, GuiGraphics context) {
        double scale = Modules.get().get(BetterTooltips.class).mapsScale.get();

        // Background
        PoseStack matrices = context.pose();
        matrices.pushPose();
        matrices.translate(x, y, 0);
        matrices.scale((float) (scale) * 2, (float) (scale) * 2, 0);
        matrices.scale((64 + 8) / 64f, (64 + 8) / 64f, 0);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        context.blit(TEXTURE_MAP_BACKGROUND, 0, 0, 0, 0, 0, 64, 64, 64, 64);
        matrices.popPose();

        // Contents
        MultiBufferSource.BufferSource consumer = mc.renderBuffers().bufferSource();
        MapItemSavedData mapState = MapItem.getSavedData(new MapId(mapId), mc.level);
        if (mapState == null) return;
        matrices.pushPose();
        matrices.translate(x, y, 0);
        matrices.scale((float) scale, (float) scale, 0);
        matrices.translate(8, 8, 0);
        mc.gameRenderer.getMapRenderer().render(matrices, consumer, new MapId(mapId), mapState, false, 0xF000F0);
        consumer.endBatch();
        matrices.popPose();
    }
}
