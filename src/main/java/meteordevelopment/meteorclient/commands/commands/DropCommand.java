/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package meteordevelopment.meteorclient.commands.commands;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import meteordevelopment.meteorclient.commands.Command;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.item.ItemArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class DropCommand extends Command {
    private static final SimpleCommandExceptionType NOT_SPECTATOR = new SimpleCommandExceptionType(Component.literal("Can't drop items while in spectator."));
    private static final SimpleCommandExceptionType NO_SUCH_ITEM = new SimpleCommandExceptionType(Component.literal("Could not find an item with that name!"));

    public DropCommand() {
        super("drop", "Automatically drops specified items.");
    }

    @Override
    public void build(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
        // Main Hand
        builder.then(literal("hand").executes(context -> drop(player -> player.drop(true))));

        // Offhand
        builder.then(literal("offhand").executes(context -> drop(player -> InvUtils.drop().slotOffhand())));

        // Hotbar
        builder.then(literal("hotbar").executes(context -> drop(player -> {
            for (int i = 0; i < 9; i++) {
                InvUtils.drop().slotHotbar(i);
            }
        })));

        // Main Inv
        builder.then(literal("inventory").executes(context -> drop(player -> {
            for (int i = 9; i < player.getInventory().items.size(); i++) {
                InvUtils.drop().slotMain(i - 9);
            }
        })));

        // Hotbar and main inv
        builder.then(literal("all").executes(context -> drop(player -> {
                    for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                        InvUtils.drop().slot(i);
                    }
                    InvUtils.drop().slotOffhand();
                })));

        // Armor
        builder.then(literal("armor").executes(context -> drop(player -> {
                    for (int i = 0; i < player.getInventory().armor.size(); i++) {
                        InvUtils.drop().slotArmor(i);
                    }
                })));

        // Specific item
        builder.then(argument("item", ItemArgument.item(REGISTRY_ACCESS)).executes(context -> drop(player -> {
            ItemStack stack = ItemArgument.getItem(context, "item").createItemStack(1, false);

            if (stack == null || stack.getItem() == Items.AIR) throw NO_SUCH_ITEM.create();

            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                if (stack.getItem() == player.getInventory().getItem(i).getItem()) {
                    InvUtils.drop().slot(i);
                }
            }
        })));
    }

    private int drop(PlayerConsumer consumer) throws CommandSyntaxException {
        if (mc.player.isSpectator()) throw NOT_SPECTATOR.create();
        consumer.accept(mc.player);
        return SINGLE_SUCCESS;
    }

    // Separate interface so exceptions can be thrown from it (which is not the case for Consumer)
    @FunctionalInterface
    private interface PlayerConsumer {
        void accept(LocalPlayer player) throws CommandSyntaxException;
    }
}
