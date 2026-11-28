/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.player;

import net.minecraft.client.player.Input;

public class CustomPlayerInput extends Input {
    @Override
    public void tick(boolean slowDown, float f) {
        forwardImpulse = up == down ? 0.0F : (up ? 1.0F : -1.0F);
        leftImpulse = left == right ? 0.0F : (left ? 1.0F : -1.0F);

        if (shiftKeyDown) {
            forwardImpulse *= 0.3;
            leftImpulse *= 0.3;
        }
    }

    public void stop() {
        up = false;
        down = false;
        right = false;
        left = false;
        jumping = false;
        shiftKeyDown = false;
    }
}
