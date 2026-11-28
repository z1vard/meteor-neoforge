/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.LastSeenMessagesTracker;
import net.minecraft.network.chat.SignedMessageChain;
import net.minecraft.world.flag.FeatureFlagSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPacketListener.class)
public interface ClientPlayNetworkHandlerAccessor {

    @Accessor("serverChunkRadius")
    int getChunkLoadDistance();

    @Accessor("signedMessageEncoder")
    SignedMessageChain.Encoder getMessagePacker();

    @Accessor("lastSeenMessages")
    LastSeenMessagesTracker getLastSeenMessagesCollector();

    @Accessor("registryAccess")
    RegistryAccess.Frozen getCombinedDynamicRegistries();

    @Accessor("enabledFeatures")
    FeatureFlagSet getEnabledFeatures();
}
