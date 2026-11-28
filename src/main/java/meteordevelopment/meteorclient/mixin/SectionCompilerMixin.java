/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.render.Xray;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.data.ModelData;
import com.mojang.blaze3d.vertex.VertexConsumer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SectionCompiler.class)
public abstract class SectionCompilerMixin {
    private static final String COMPILE = "compile(Lnet/minecraft/core/SectionPos;Lnet/minecraft/client/renderer/chunk/RenderChunkRegion;Lcom/mojang/blaze3d/vertex/VertexSorting;Lnet/minecraft/client/renderer/SectionBufferBuilderPack;Ljava/util/List;)Lnet/minecraft/client/renderer/chunk/SectionCompiler$Results;";

    /**
     * NeoForge decides the chunk render layers per baked model instead of per block state
     * (vanilla Fabric used {@code RenderLayers.getBlockLayer}). Solid blocks would therefore
     * ignore the vertex alpha set by Xray, so hidden blocks have to be moved to the
     * translucent layer for the alpha to take effect.
     */
    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/BakedModel;getRenderTypes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/util/RandomSource;Lnet/neoforged/neoforge/client/model/data/ModelData;)Lnet/neoforged/neoforge/client/ChunkRenderTypeSet;"))
    private ChunkRenderTypeSet meteor$modifyRenderTypes(BakedModel model, BlockState state, RandomSource random, ModelData modelData, Operation<ChunkRenderTypeSet> original) {
        ChunkRenderTypeSet originalTypes = original.call(model, state, random, modelData);

        if (Modules.get() == null) return originalTypes;

        int alpha = Xray.getAlpha(state, null);
        if (alpha > 0 && alpha < 255) return ChunkRenderTypeSet.of(RenderType.translucent());

        return originalTypes;
    }

    /**
     * Fluids are not block models, so the alpha trick above never reaches them: water and lava
     * are drawn by {@code BlockRenderDispatcher.renderLiquid} and stay fully visible in Xray.
     * Skip the call for fluids whose block is not whitelisted.
     */
    @WrapOperation(method = COMPILE, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/block/BlockRenderDispatcher;renderLiquid(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/BlockAndTintGetter;Lcom/mojang/blaze3d/vertex/VertexConsumer;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/material/FluidState;)V"))
    private void meteor$hideFluids(BlockRenderDispatcher dispatcher, BlockPos pos, BlockAndTintGetter world, VertexConsumer consumer, BlockState state, FluidState fluid, Operation<Void> original) {
        if (Modules.get() != null) {
            Xray xray = Modules.get().get(Xray.class);
            if (xray != null && xray.isActive() && xray.isBlocked(state.getBlock(), pos)) return;
        }

        original.call(dispatcher, pos, world, consumer, state, fluid);
    }
}
