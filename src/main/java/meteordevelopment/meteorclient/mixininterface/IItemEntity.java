/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixininterface;

import net.minecraft.world.phys.Vec3;

public interface IItemEntity {
    Vec3 getRotation();
    void setRotation(Vec3 rotation);
}
