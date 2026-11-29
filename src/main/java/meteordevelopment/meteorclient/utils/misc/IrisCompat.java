/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.utils.misc;

import java.lang.reflect.Method;

/**
 * Reflective bridge to Iris' public API.
 *
 * <p>Iris is an optional dependency and cannot be referenced directly, so the API is looked up by
 * name. Every check silently returns {@code false} when Iris is not installed or when the API
 * revision in use does not expose the queried method.
 */
public final class IrisCompat {
    private static boolean initialized;
    private static Object api;
    private static Method isShaderPackInUse;
    private static Method isRenderingShadowPass;

    private IrisCompat() {
    }

    private static void init() {
        if (initialized) return;
        initialized = true;

        try {
            Class<?> cls = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            api = cls.getMethod("getInstance").invoke(null);
            isShaderPackInUse = cls.getMethod("isShaderPackInUse");

            try {
                isRenderingShadowPass = cls.getMethod("isRenderingShadowPass");
            } catch (NoSuchMethodException ignored) {
                // Older Iris versions do not expose the shadow pass state.
            }
        } catch (Throwable ignored) {
            api = null;
        }
    }

    /**
     * @return whether a shader pack is currently active.
     */
    public static boolean isShaderPackInUse() {
        init();
        if (api == null || isShaderPackInUse == null) return false;

        try {
            return (Boolean) isShaderPackInUse.invoke(api);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * @return whether Iris is currently rendering the shadow map. Rendering into the world during
     * this pass writes into the shadow framebuffer, which produces broken shadows and stray geometry.
     */
    public static boolean isRenderingShadowPass() {
        init();
        if (api == null || isRenderingShadowPass == null) return false;

        try {
            return (Boolean) isRenderingShadowPass.invoke(api);
        } catch (Throwable ignored) {
            return false;
        }
    }
}
