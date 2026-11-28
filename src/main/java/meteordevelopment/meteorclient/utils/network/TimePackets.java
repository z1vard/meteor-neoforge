/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.network;

import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.neoforged.neoforge.network.payload.ClientboundCustomSetTimePayload;

/**
 * NeoForge's {@code MinecraftServer.synchronizeTime} sends {@code ClientboundCustomSetTimePayload}
 * instead of the vanilla {@code ClientboundSetTimePacket} whenever the client advertises the
 * channel (which a NeoForge client always does). Anything that used to look at the vanilla packet
 * has to accept the payload as well, otherwise time updates are silently missed.
 */
public final class TimePackets {
    private TimePackets() {
    }

    public static boolean isTimeUpdate(Packet<?> packet) {
        if (packet instanceof ClientboundSetTimePacket) return true;
        return packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof ClientboundCustomSetTimePayload;
    }

    public static long gameTime(Packet<?> packet) {
        if (packet instanceof ClientboundSetTimePacket setTime) return setTime.getGameTime();
        if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof ClientboundCustomSetTimePayload setTime) return setTime.gameTime();

        return 0;
    }
}
