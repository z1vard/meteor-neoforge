/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 *
 * Unofficial NeoForge port.
 *
 * Replaces Meteor's PacketInflaterTransformer ASM transformer. On Fabric that transformer removed the
 * {@code throw new DecoderException(...)} for oversized packets from {@code CompressionDecoder.decode}
 * while AntiPacketKick is active. The same effect is achieved here by temporarily disabling the
 * decompressed-size validation, which is the branch that contains that throw.
 */

package meteordevelopment.meteorclient.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.AntiPacketKick;
import net.minecraft.network.CompressionDecoder;
import net.minecraft.network.VarInt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

@Mixin(CompressionDecoder.class)
public abstract class CompressionDecoderMixin {
    @Shadow
    private boolean validateDecompressed;

    @WrapMethod(method = "decode")
    private void meteor$skipOversizedPacketCheck(ChannelHandlerContext context, ByteBuf in, List<Object> out, Operation<Void> original) throws Exception {
        Modules modules = Modules.get();

        if (modules == null || !modules.isActive(AntiPacketKick.class) || !in.isReadable()) {
            original.call(context, in, out);
            return;
        }

        in.markReaderIndex();
        int size = VarInt.read(in);
        in.resetReaderIndex();

        if (size > CompressionDecoder.MAXIMUM_UNCOMPRESSED_LENGTH) {
            boolean previous = validateDecompressed;
            validateDecompressed = false;

            try {
                original.call(context, in, out);
            } finally {
                validateDecompressed = previous;
            }
        } else {
            original.call(context, in, out);
        }
    }
}
