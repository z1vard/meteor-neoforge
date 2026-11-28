/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Map;
import net.minecraft.client.KeyMapping;

@Mixin(KeyMapping.class)
public interface KeyBindingAccessor {

    @Accessor("CATEGORY_SORT_ORDER")
    static Map<String, Integer> getCategoryOrderMap() {
        return null;
    }

    @Accessor("key")
    InputConstants.Key getKey();

    @Accessor("clickCount")
    int meteor$getTimesPressed();

    @Accessor("clickCount")
    void meteor$setTimesPressed(int timesPressed);
}
