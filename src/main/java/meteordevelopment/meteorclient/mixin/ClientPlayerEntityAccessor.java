/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LocalPlayer.class)
public interface ClientPlayerEntityAccessor {

    @Accessor("jumpRidingScale")
    void setMountJumpStrength(float strength);

    @Accessor("positionReminder")
    void setTicksSinceLastPositionPacketSent(int ticks);

    @Invoker("hasEnoughFoodToStartSprinting")
    boolean invokeCanSprint();
}
