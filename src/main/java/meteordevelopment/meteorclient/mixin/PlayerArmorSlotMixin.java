/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.InventoryTweaks;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(targets = "net/minecraft/world/inventory/InventoryMenu$1")
public abstract class PlayerArmorSlotMixin extends Slot {

    public PlayerArmorSlotMixin(Container inventory, int index, int x, int y) {
        super(inventory, index, x, y);
    }

    @Override
    public int getMaxStackSize() {
        if (Modules.get().get(InventoryTweaks.class).armorStorage())
            return 64;
        return super.getMaxStackSize();
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        if (Modules.get().get(InventoryTweaks.class).armorStorage())
            return true;
        return super.mayPlace(stack);
    }

    @Override
    public boolean mayPickup(Player playerEntity) {
        if (Modules.get().get(InventoryTweaks.class).armorStorage())
            return true;
        return super.mayPickup(playerEntity);
    }
}
