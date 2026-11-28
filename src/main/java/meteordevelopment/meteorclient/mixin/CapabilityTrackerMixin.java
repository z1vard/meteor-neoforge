/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import meteordevelopment.meteorclient.mixininterface.ICapabilityTracker;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(targets = "com.mojang.blaze3d.platform.GlStateManager$BooleanState")
public abstract class CapabilityTrackerMixin implements ICapabilityTracker {

    @Shadow
    private boolean enabled;

    @Shadow
    public abstract void setEnabled(boolean state);

    @Override
    public boolean get() {
        return enabled;
    }

    @Override
    public void set(boolean state) {
        setEnabled(state);
    }
}
