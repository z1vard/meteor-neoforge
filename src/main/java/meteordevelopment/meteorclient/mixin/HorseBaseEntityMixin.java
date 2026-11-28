/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import meteordevelopment.meteorclient.mixininterface.IHorseBaseEntity;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(AbstractHorse.class)
public abstract class HorseBaseEntityMixin implements IHorseBaseEntity {

    @Shadow
    protected abstract void setFlag(int bitmask, boolean flag);

    @Override
    public void setSaddled(boolean saddled) {
        setFlag(4, saddled);
    }
}
