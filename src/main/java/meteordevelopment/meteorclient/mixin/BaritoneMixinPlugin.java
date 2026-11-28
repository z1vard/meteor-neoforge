/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.mixin;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Set;

/**
 * Applies Baritone integration mixins only when Baritone is present at runtime.
 * Baritone is an optional dependency and is not shipped with the mod.
 */
public class BaritoneMixinPlugin implements IMixinConfigPlugin {
    private static final String BARITONE_API = "baritone.api.BaritoneAPI";
    private static final String COME_COMMAND = "baritone.command.defaults.ComeCommand";

    private boolean baritonePresent;
    private boolean comeCommandPresent;

    @Override
    public void onLoad(String mixinPackage) {
        baritonePresent = exists(BARITONE_API);

        // The release builds of Baritone are run through ProGuard, which renames every internal
        // class. Only the public baritone.api package keeps its names, so in an obfuscated build
        // there is no ComeCommand to hook into - skip that mixin instead of failing to apply it.
        comeCommandPresent = baritonePresent && exists(COME_COMMAND);
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!baritonePresent) return false;
        if (mixinClassName.endsWith("ComeCommandMixin")) return comeCommandPresent;

        return true;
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

    private static boolean exists(String name) {
        try {
            Class.forName(name, false, BaritoneMixinPlugin.class.getClassLoader());
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
