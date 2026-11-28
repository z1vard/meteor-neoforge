/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.events.entity;

import net.minecraft.world.entity.vehicle.Boat;

public class BoatMoveEvent {
    private static final BoatMoveEvent INSTANCE = new BoatMoveEvent();

    public Boat boat;

    public static BoatMoveEvent get(Boat entity) {
        INSTANCE.boat = entity;
        return INSTANCE;
    }
}
