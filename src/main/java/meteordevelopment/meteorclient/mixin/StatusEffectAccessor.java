/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.ai.attributes.Attribute;

@Mixin(MobEffect.class)
public interface StatusEffectAccessor {

    @Accessor(value = "attributeModifiers")
    Map<Holder<Attribute>, MobEffect.AttributeTemplate> getAttributeModifiers();
}
