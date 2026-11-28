/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.tooltip;

import static meteordevelopment.meteorclient.MeteorClient.mc;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

public class BannerTooltipComponent implements MeteorTooltipData, ClientTooltipComponent {
    private final DyeColor color;
    private final BannerPatternLayers patterns;
    private final ModelPart bannerField;

    // should only be used when the ItemStack is a banner
    public BannerTooltipComponent(ItemStack banner) {
        this.color = ((BannerItem) banner.getItem()).getColor();
        this.patterns = banner.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
        this.bannerField = mc.getEntityModels().bakeLayer(ModelLayers.BANNER).getChild("flag");
    }

    public BannerTooltipComponent(DyeColor color, BannerPatternLayers patterns) {
        this.color = color;
        this.patterns = patterns;
        this.bannerField = mc.getEntityModels().bakeLayer(ModelLayers.BANNER).getChild("flag");
    }

    @Override
    public ClientTooltipComponent getComponent() {
        return this;
    }

    @Override
    public int getHeight() {
        return 32 * 5 - 2;
    }

    @Override
    public int getWidth(Font textRenderer) {
        return 16 * 5;
    }

    @Override
    public void renderImage(Font textRenderer, int x, int y, GuiGraphics context) {
        Lighting.setupForFlatItems();
        PoseStack matrices = context.pose();
        matrices.pushPose();
        matrices.translate(x + 8, y + 8, 0);

        matrices.pushPose();
        matrices.translate(0.5, 16, 0);
        matrices.scale(6, -6, 1);
        matrices.scale(2, -2, -2);
        matrices.pushPose();
        matrices.translate(2.5, 8.5, 0);
        matrices.scale(5, 5, 5);
        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
        bannerField.xRot = 0f;
        bannerField.y = -32f;
        BannerRenderer.renderPatterns(
            matrices,
            immediate,
            0xF000F0,
            OverlayTexture.NO_OVERLAY,
            bannerField,
            ModelBakery.BANNER_BASE,
            true,
            color,
            patterns
        );
        matrices.popPose();
        matrices.popPose();
        immediate.endBatch();
        matrices.popPose();
        Lighting.setupFor3DItems();
    }
}
