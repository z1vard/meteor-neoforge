/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.gui.screens.settings;

import meteordevelopment.meteorclient.gui.GuiTheme;
import meteordevelopment.meteorclient.gui.WindowScreen;
import meteordevelopment.meteorclient.gui.utils.Cell;
import meteordevelopment.meteorclient.gui.widgets.WWidget;
import meteordevelopment.meteorclient.gui.widgets.containers.WHorizontalList;
import meteordevelopment.meteorclient.gui.widgets.containers.WTable;
import meteordevelopment.meteorclient.gui.widgets.input.WTextBox;
import meteordevelopment.meteorclient.gui.widgets.pressable.WPressable;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.utils.Utils;
import net.minecraft.ResourceLocationException;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Tuple;
import java.util.*;
import java.util.function.Consumer;

public abstract class DynamicRegistryListSettingScreen<E> extends WindowScreen {
    protected final Setting<?> setting;
    protected final Collection<ResourceKey<E>> collection;
    private final ResourceKey<Registry<E>> registryKey;
    private final Optional<Registry<E>> registry;

    private WTextBox filter;
    private String filterText = "";

    private WTable table;

    public DynamicRegistryListSettingScreen(GuiTheme theme, String title, Setting<?> setting, Collection<ResourceKey<E>> collection, ResourceKey<Registry<E>> registryKey) {
        super(theme, title);

        this.registryKey = registryKey;
        this.registry = Optional.ofNullable(Minecraft.getInstance().getConnection())
            .flatMap(networkHandler -> networkHandler.registryAccess().registry(registryKey));
        this.setting = setting;
        this.collection = collection;
    }

    @Override
    public void initWidgets() {
        // Filter
        filter = add(theme.textBox("")).minWidth(400).expandX().widget();
        filter.setFocused(true);
        filter.action = () -> {
            filterText = filter.get().trim();

            table.clear();
            generateWidgets();
        };

        table = add(theme.table()).expandX().widget();

        generateWidgets();
    }

    private void generateWidgets() {
        // Left (all)
        WTable left = abc(pairs -> registry.ifPresent(registry -> {
            registry.holders()
                .map(Holder.Reference::unwrapKey)
                .filter(Optional::isPresent)
                .map(Optional::get).forEach(t -> {
                    if (skipValue(t) || collection.contains(t)) return;

                    int words = Utils.searchInWords(getValueName(t), filterText);
                    int diff = Utils.searchLevenshteinDefault(getValueName(t), filterText, false);
                    if (words > 0 || diff <= getValueName(t).length() / 2) pairs.add(new Tuple<>(t, -diff));
                });
            }), true, t -> {
                addValue(t);

                ResourceKey<E> v = getAdditionalValue(t);
                if (v != null) addValue(v);
            }
        );

        if (!left.cells.isEmpty()) {
            left.add(theme.horizontalSeparator()).expandX();
            left.row();
        }

        WHorizontalList manualEntry = left.add(theme.horizontalList()).expandX().widget();
        WTextBox textBox = manualEntry.add(theme.textBox("minecraft:")).expandX().minWidth(120d).widget();
        manualEntry.add(theme.plus()).expandCellX().right().widget().action = () -> {
            String entry = textBox.get().trim();
            try {
                ResourceLocation id = entry.contains(":") ? ResourceLocation.parse(entry) : ResourceLocation.withDefaultNamespace(entry);
                addValue(ResourceKey.create(registryKey, id));
            } catch (ResourceLocationException e) {}
        };

        table.add(theme.verticalSeparator()).expandWidgetY();

        // Right (selected)
        abc(pairs -> {
            for (ResourceKey<E> value : collection) {
                if (skipValue(value)) continue;

                int words = Utils.searchInWords(getValueName(value), filterText);
                int diff = Utils.searchLevenshteinDefault(getValueName(value), filterText, false);
                if (words > 0 || diff <= getValueName(value).length() / 2) pairs.add(new Tuple<>(value, -diff));
            }
        }, false, t -> {
            removeValue(t);

            ResourceKey<E> v = getAdditionalValue(t);
            if (v != null) removeValue(v);
        });
    }

    private void addValue(ResourceKey<E> value) {
        if (!collection.contains(value)) {
            collection.add(value);

            setting.onChanged();
            table.clear();
            generateWidgets();
        }
    }

    private void removeValue(ResourceKey<E> value) {
        if (collection.remove(value)) {
            setting.onChanged();
            table.clear();
            generateWidgets();
        }
    }

    private WTable abc(Consumer<List<Tuple<ResourceKey<E>, Integer>>> addValues, boolean isLeft, Consumer<ResourceKey<E>> buttonAction) {
        // Create
        Cell<WTable> cell = this.table.add(theme.table()).top();
        WTable table = cell.widget();

        Consumer<ResourceKey<E>> forEach = t -> {
            if (!includeValue(t)) return;

            table.add(getValueWidget(t));

            WPressable button = table.add(isLeft ? theme.plus() : theme.minus()).expandCellX().right().widget();
            button.action = () -> buttonAction.accept(t);

            table.row();
        };

        // Sort
        List<Tuple<ResourceKey<E>, Integer>> values = new ArrayList<>();
        addValues.accept(values);
        if (!filterText.isEmpty()) values.sort(Comparator.comparingInt(value -> -value.getB()));
        for (Tuple<ResourceKey<E>, Integer> pair : values) forEach.accept(pair.getA());

        if (!table.cells.isEmpty()) cell.expandX();

        return table;
    }

    protected boolean includeValue(ResourceKey<E> value) {
        return true;
    }

    protected abstract WWidget getValueWidget(ResourceKey<E> value);

    protected abstract String getValueName(ResourceKey<E> value);

    protected boolean skipValue(ResourceKey<E> value) {
        return false;
    }

    protected ResourceKey<E> getAdditionalValue(ResourceKey<E> value) {
        return null;
    }
}
