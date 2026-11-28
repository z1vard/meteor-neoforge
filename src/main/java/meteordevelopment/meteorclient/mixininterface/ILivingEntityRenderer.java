/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixininterface;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.LivingEntity;

public interface ILivingEntityRenderer {
    void setupTransformsInterface(LivingEntity entity, PoseStack matrices, float animationProgress, float bodyYaw, float tickDelta);
    void scaleInterface(LivingEntity entity, PoseStack matrices, float amount);
    boolean isVisibleInterface(LivingEntity entity);
    float getAnimationCounterInterface(LivingEntity entity, float tickDelta);
}
