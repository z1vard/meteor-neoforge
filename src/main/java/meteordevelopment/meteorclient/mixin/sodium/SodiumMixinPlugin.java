/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixin.sodium;

import net.neoforged.fml.loading.FMLLoader;
import net.neoforged.fml.loading.LoadingModList;
import net.neoforged.fml.loading.moddiscovery.ModInfo;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Applies Sodium compatibility mixins only when Sodium is present at runtime. Sodium is an optional
 * dependency and is never shipped with the mod.
 *
 * <p>Detection must not load any Sodium class: mixin configs are prepared before Sodium's own
 * config, and touching {@code LevelSlice} this early makes Sodium fail with
 * {@code MixinTargetAlreadyLoadedException}. The mod list and a class resource lookup are both
 * side effect free, so they are used instead of {@code Class.forName}.
 */
public class SodiumMixinPlugin implements IMixinConfigPlugin {
    private static final String SODIUM_ID = "sodium";
    private static final String LEVEL_SLICE_RESOURCE = "net/caffeinemc/mods/sodium/client/world/LevelSlice.class";

    private boolean sodiumPresent;

    @Override
    public void onLoad(String mixinPackage) {
        sodiumPresent = isSodiumLoaded();
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return sodiumPresent;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    private static boolean isSodiumLoaded() {
        try {
            LoadingModList modList = FMLLoader.getLoadingModList();
            if (modList != null) {
                List<ModInfo> mods = modList.getMods();

                // Once mod discovery has populated the list it is authoritative.
                if (mods != null && !mods.isEmpty()) {
                    for (ModInfo mod : mods) {
                        if (SODIUM_ID.equals(mod.getModId())) return true;
                    }

                    return false;
                }
            }
        } catch (Throwable ignored) {
            // Fall through to the resource lookup below.
        }

        ClassLoader loader = SodiumMixinPlugin.class.getClassLoader();
        return loader != null && loader.getResource(LEVEL_SLICE_RESOURCE) != null;
    }
}
