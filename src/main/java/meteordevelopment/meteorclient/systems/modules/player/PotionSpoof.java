/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.systems.modules.player;

import it.unimi.dsi.fastutil.objects.Reference2IntMap;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.mixin.StatusEffectInstanceAccessor;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import java.util.List;

import static net.minecraft.world.effect.MobEffects.*;

public class PotionSpoof extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Reference2IntMap<MobEffect>> spoofPotions = sgGeneral.add(new StatusEffectAmplifierMapSetting.Builder()
        .name("spoofed-potions")
        .description("Potions to add.")
        .defaultValue(Utils.createStatusEffectMap())
        .build()
    );

    private final Setting<Boolean> clearEffects = sgGeneral.add(new BoolSetting.Builder()
        .name("clear-effects")
        .description("Clears effects on module disable.")
        .defaultValue(true)
        .build()
    );

    private final Setting<List<MobEffect>> antiPotion = sgGeneral.add(new StatusEffectListSetting.Builder()
        .name("blocked-potions")
        .description("Potions to block.")
        .defaultValue(
            LEVITATION.value(),
            JUMP.value(),
            SLOW_FALLING.value(),
            DOLPHINS_GRACE.value()
        )
        .build()
    );

    private final Setting<Integer> effectDuration = sgGeneral.add(new IntSetting.Builder()
        .name("effect-duration")
        .description("How many ticks to spoof the effect for.")
        .range(1, 32767)
        .sliderRange(20, 500)
        .defaultValue(420)
        .build()
    );

    public PotionSpoof() {
        super(Categories.Player, "potion-spoof", "Spoofs potion statuses for you. SOME effects DO NOT work.");
    }

    @Override
    public void onDeactivate() {
        if (!clearEffects.get() || !Utils.canUpdate()) return;

        for (Reference2IntMap.Entry<MobEffect> entry : spoofPotions.get().reference2IntEntrySet()) {
            if (entry.getIntValue() <= 0) continue;
            if (mc.player.hasEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(entry.getKey()))) mc.player.removeEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(entry.getKey()));
        }
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        for (Reference2IntMap.Entry<MobEffect> entry : spoofPotions.get().reference2IntEntrySet()) {
            int level = entry.getIntValue();
            if (level <= 0) continue;

            if (mc.player.hasEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(entry.getKey()))) {
                MobEffectInstance instance = mc.player.getEffect(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(entry.getKey()));
                ((StatusEffectInstanceAccessor) instance).setAmplifier(level - 1);
                if (instance.getDuration() < effectDuration.get()) ((StatusEffectInstanceAccessor) instance).setDuration(effectDuration.get());
            } else {
                mc.player.addEffect(new MobEffectInstance(BuiltInRegistries.MOB_EFFECT.wrapAsHolder(entry.getKey()), effectDuration.get(), level - 1));
            }
        }
    }

    public boolean shouldBlock(MobEffect effect) {
        return isActive() && antiPotion.get().contains(effect);
    }
}
