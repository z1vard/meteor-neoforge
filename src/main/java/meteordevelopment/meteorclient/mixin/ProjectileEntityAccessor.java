/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.UUID;
import net.minecraft.world.entity.projectile.Projectile;

@Mixin(Projectile.class)
public interface ProjectileEntityAccessor {

    @Accessor(value = "ownerUUID")
    UUID getOwnerUuid();
}
