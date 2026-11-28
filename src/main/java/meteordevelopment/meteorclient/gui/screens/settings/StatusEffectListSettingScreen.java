/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.gui.screens.settings;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.utils.misc.Names;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import java.util.List;
import java.util.Optional;

public class StatusEffectListSettingScreen extends RegistryListSettingScreen<MobEffect> {
    public StatusEffectListSettingScreen(GuiTheme theme, Setting<List<MobEffect>> setting) {
        super(theme, "Select Effects", setting, setting.get(), BuiltInRegistries.MOB_EFFECT);
    }

    @Override
    protected WWidget getValueWidget(MobEffect value) {
        return theme.itemWithLabel(getPotionStack(value), getValueName(value));
    }

    @Override
    protected String getValueName(MobEffect value) {
        return Names.get(value);
    }

    private ItemStack getPotionStack(MobEffect effect) {
        ItemStack potion = Items.POTION.getDefaultInstance();

        potion.set(DataComponents.POTION_CONTENTS, new PotionContents(
            potion.get(DataComponents.POTION_CONTENTS).potion(),
            Optional.of(effect.getColor()),
            potion.get(DataComponents.POTION_CONTENTS).customEffects())
        );

        return potion;
    }
}
