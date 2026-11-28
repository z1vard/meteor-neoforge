/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.render.Freecam;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.item.CompassItemPropertyFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import static meteordevelopment.meteorclient.MeteorClient.mc;

@Mixin(CompassItemPropertyFunction.class)
public abstract class CompassAnglePredicateProviderMixin {

    @ModifyExpressionValue(method = "getWrappedVisualRotationY", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;getVisualRotationYInDegrees()F"))
    private float callLivingEntityGetYaw(float original) {
        if (Modules.get().isActive(Freecam.class))
            return mc.gameRenderer.getMainCamera().getYRot();
        return original;
    }

    @ModifyReturnValue(method = "getAngleFromEntityToPos(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/BlockPos;)D", at = @At("RETURN"))
    private double modifyGetAngleTo(double original, Entity entity, BlockPos pos) {
        if (Modules.get().isActive(Freecam.class)) {
            Vec3 vec3d = Vec3.atCenterOf(pos);
            Camera camera = mc.gameRenderer.getMainCamera();
            return Math.atan2(vec3d.z() - camera.getPosition().z, vec3d.x() - camera.getPosition().x) / (float) (Math.PI * 2);
        }
        return original;
    }
}
