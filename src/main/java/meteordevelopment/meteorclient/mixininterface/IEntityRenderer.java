/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixininterface;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public interface IEntityRenderer {
    ResourceLocation getTextureInterface(Entity entity);
}
