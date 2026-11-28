/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.tooltip;

import org.joml.Quaternionf;

import static meteordevelopment.meteorclient.MeteorClient.mc;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.animal.goat.Goat;

// Thanks to
// https://github.com/Queerbric/Inspecio/blob/1.17/src/main/java/io/github/queerbric/inspecio/tooltip/EntityTooltipComponent.java
public class EntityTooltipComponent implements MeteorTooltipData, ClientTooltipComponent {
    protected final Entity entity;

    public EntityTooltipComponent(Entity entity) {
        this.entity = entity;
    }

    @Override
    public ClientTooltipComponent getComponent() {
        return this;
    }

    @Override
    public int getHeight() {
        return 24;
    }

    @Override
    public int getWidth(Font textRenderer) {
        return 60;
    }

    @Override
    public void renderImage(Font textRenderer, int x, int y, GuiGraphics context) {
        PoseStack matrices = context.pose();
        matrices.pushPose();
        matrices.translate(15, 2, 0);
        entity.setDeltaMovement(1.f, 1.f, 1.f);
        renderEntity(matrices, x, y);
        matrices.popPose();
    }

    protected void renderEntity(PoseStack matrices, int x, int y) {
        if (mc.player == null) return;
        float size = 24;
        if (Math.max(entity.getBbWidth(), entity.getBbHeight()) > 1.0) {
            size /= Math.max(entity.getBbWidth(), entity.getBbHeight());
        }
        Lighting.setupForFlatItems();
        matrices.pushPose();
        int yOffset = 16;

        if (entity instanceof Squid) {
            size = 16;
            yOffset = 2;
        }

        matrices.translate(x + 10, y + yOffset, 1050);
        matrices.scale(1f, 1f, -1);
        matrices.translate(0, 0, 1000);
        matrices.scale(size, size, size);
        Quaternionf quaternion = Axis.ZP.rotationDegrees(180.f);
        Quaternionf quaternion2 = Axis.XP.rotationDegrees(-10.f);
        hamiltonProduct(quaternion, quaternion2);
        matrices.mulPose(quaternion);
        setupAngles();
        EntityRenderDispatcher entityRenderDispatcher = mc.getEntityRenderDispatcher();
        quaternion2.conjugate();
        entityRenderDispatcher.overrideCameraOrientation(quaternion2);
        entityRenderDispatcher.setRenderShadow(false);
        MultiBufferSource.BufferSource immediate = mc.renderBuffers().bufferSource();
        entity.tickCount = mc.player.tickCount;
        entity.setCustomNameVisible(false);
        entityRenderDispatcher.render(entity, 0, 0, 0, 0.f, 1.f, matrices, immediate, 15728880);
        immediate.endBatch();
        entityRenderDispatcher.setRenderShadow(true);
        matrices.popPose();
        Lighting.setupFor3DItems();
    }

    public void hamiltonProduct(Quaternionf q, Quaternionf other) {
        float f = q.x();
        float g = q.y();
        float h = q.z();
        float i = q.w();
        float j = other.x();
        float k = other.y();
        float l = other.z();
        float m = other.w();
        q.x = (((i * j) + (f * m)) + (g * l)) - (h * k);
        q.y = ((i * k) - (f * l)) + (g * m) + (h * j);
        q.z = (((i * l) + (f * k)) - (g * j)) + (h * m);
        q.w = (((i * m) - (f * j)) - (g * k)) - (h * l);
    }

    protected void setupAngles() {
        float yaw = (((float) System.currentTimeMillis() / 10) % 360);
        entity.setYRot(yaw);
        entity.setYHeadRot(yaw);
        entity.setXRot(0.f);
        if (entity instanceof LivingEntity livingEntity) {
            if (entity instanceof Goat) livingEntity.yHeadRot = yaw;
            livingEntity.yBodyRot = yaw;
        }
    }
}
