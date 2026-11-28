/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixininterface;

import net.minecraft.world.phys.Vec3;

public interface IExplosion {
    void set(Vec3 pos, float power, boolean createFire);
}
