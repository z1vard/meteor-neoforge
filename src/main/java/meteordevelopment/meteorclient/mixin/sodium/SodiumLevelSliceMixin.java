/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixin.sodium;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.render.Xray;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Sodium builds chunk meshes from its own snapshot of the world ({@code LevelSlice}) instead of
 * going through the vanilla {@code SectionCompiler}/{@code ModelBlockRenderer} pipeline, so none of
 * Xray's rendering hooks ever see the blocks it wants to hide.
 *
 * <p>Reporting hidden blocks as air to Sodium's mesh builder makes them disappear completely -
 * including the fluids they contain, which are derived from the same state - and because the
 * neighbour lookups used for face culling go through this snapshot as well, the remaining ores are
 * not culled by the blocks around them. Reporting full brightness keeps those ores lit instead of
 * leaving them as black silhouettes in unlit caves.
 */
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public abstract class SodiumLevelSliceMixin {
    @Unique
    private Xray meteor$xray;

    @Unique
    private final BlockPos.MutableBlockPos meteor$pos = new BlockPos.MutableBlockPos();

    @ModifyReturnValue(method = "getBlockState(III)Lnet/minecraft/world/level/block/state/BlockState;", at = @At("RETURN"))
    private BlockState meteor$hideBlock(BlockState original, int x, int y, int z) {
        if (original.isAir()) return original;

        Xray xray = meteor$xray();
        if (xray == null || !xray.isActive()) return original;

        return xray.isBlocked(original.getBlock(), meteor$pos.set(x, y, z)) ? Blocks.AIR.defaultBlockState() : original;
    }

    @ModifyReturnValue(method = "getBrightness(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/BlockPos;)I", at = @At("RETURN"))
    private int meteor$fullBrightness(int original) {
        Xray xray = meteor$xray();
        return xray != null && xray.isActive() ? 15 : original;
    }

    @Unique
    private Xray meteor$xray() {
        if (meteor$xray == null && Modules.get() != null) meteor$xray = Modules.get().get(Xray.class);
        return meteor$xray;
    }
}
