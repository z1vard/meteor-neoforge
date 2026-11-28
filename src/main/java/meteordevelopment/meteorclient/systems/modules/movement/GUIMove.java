/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.systems.modules.movement;

import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.entity.player.PlayerTickMovementEvent;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.mixin.CreativeInventoryScreenAccessor;
import meteordevelopment.meteorclient.mixin.KeyBindingAccessor;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.misc.input.Input;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.screens.inventory.*;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.inventory.AbstractCommandBlockEditScreen;
import net.minecraft.client.gui.screens.inventory.AnvilScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.SignEditScreen;
import net.minecraft.client.gui.screens.inventory.StructureBlockEditScreen;
import net.minecraft.util.Mth;
import net.minecraft.world.item.CreativeModeTabs;
import static org.lwjgl.glfw.GLFW.*;
import com.mojang.blaze3d.platform.InputConstants;

public class GUIMove extends Module {

    public enum Screens {

        GUI, Inventory, Both
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    private final Setting<Screens> screens = sgGeneral.add(new EnumSetting.Builder<Screens>().name("guis").description("Which GUIs to move in.").defaultValue(Screens.Inventory).build());

    private final Setting<Boolean> jump = sgGeneral.add(new BoolSetting.Builder().name("jump").description("Allows you to jump while in GUIs.").defaultValue(true).onChanged(aBoolean -> {
        if (isActive() && !aBoolean)
            set(mc.options.keyJump, false);
    }).build());

    private final Setting<Boolean> sneak = sgGeneral.add(new BoolSetting.Builder().name("sneak").description("Allows you to sneak while in GUIs.").defaultValue(true).onChanged(aBoolean -> {
        if (isActive() && !aBoolean)
            set(mc.options.keyShift, false);
    }).build());

    public final Setting<Boolean> sprint = sgGeneral.add(new BoolSetting.Builder().name("sprint").description("Allows you to sprint while in GUIs.").defaultValue(true).onChanged(aBoolean -> {
        if (isActive() && !aBoolean)
            set(mc.options.keySprint, false);
    }).build());

    private final Setting<Boolean> arrowsRotate = sgGeneral.add(new BoolSetting.Builder().name("arrows-rotate").description("Allows you to use your arrow keys to rotate while in GUIs.").defaultValue(true).build());

    private final Setting<Double> rotateSpeed = sgGeneral.add(new DoubleSetting.Builder().name("rotate-speed").description("Rotation speed while in GUIs.").defaultValue(4).min(0).build());

    public GUIMove() {
        super(Categories.Movement, "gui-move", "Allows you to perform various actions while in GUIs.");
    }

    @Override
    public void onDeactivate() {
        set(mc.options.keyUp, false);
        set(mc.options.keyDown, false);
        set(mc.options.keyLeft, false);
        set(mc.options.keyRight, false);
        if (jump.get())
            set(mc.options.keyJump, false);
        if (sneak.get())
            set(mc.options.keyShift, false);
        if (sprint.get())
            set(mc.options.keySprint, false);
    }

    public boolean disableSpace() {
        return isActive() && jump.get() && mc.options.keyJump.isDefault();
    }

    public boolean disableArrows() {
        return isActive() && arrowsRotate.get();
    }

    @EventHandler
    private void onPlayerMoveEvent(PlayerTickMovementEvent event) {
        if (skip())
            return;
        if (screens.get() == Screens.GUI && !(mc.screen instanceof WidgetScreen))
            return;
        if (screens.get() == Screens.Inventory && mc.screen instanceof WidgetScreen)
            return;
        set(mc.options.keyUp, Input.isPressed(mc.options.keyUp));
        set(mc.options.keyDown, Input.isPressed(mc.options.keyDown));
        set(mc.options.keyLeft, Input.isPressed(mc.options.keyLeft));
        set(mc.options.keyRight, Input.isPressed(mc.options.keyRight));
        if (jump.get())
            set(mc.options.keyJump, Input.isPressed(mc.options.keyJump));
        if (sneak.get())
            set(mc.options.keyShift, Input.isPressed(mc.options.keyShift));
        if (sprint.get())
            set(mc.options.keySprint, Input.isPressed(mc.options.keySprint));
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (skip())
            return;
        if (screens.get() == Screens.GUI && !(mc.screen instanceof WidgetScreen))
            return;
        if (screens.get() == Screens.Inventory && mc.screen instanceof WidgetScreen)
            return;
        float rotationDelta = Math.min((float) (rotateSpeed.get() * event.frameTime * 20f), 100);
        if (arrowsRotate.get()) {
            float yaw = mc.player.getYRot();
            float pitch = mc.player.getXRot();
            if (Input.isKeyPressed(GLFW_KEY_LEFT))
                yaw -= rotationDelta;
            if (Input.isKeyPressed(GLFW_KEY_RIGHT))
                yaw += rotationDelta;
            if (Input.isKeyPressed(GLFW_KEY_UP))
                pitch -= rotationDelta;
            if (Input.isKeyPressed(GLFW_KEY_DOWN))
                pitch += rotationDelta;
            pitch = Mth.clamp(pitch, -90, 90);
            mc.player.setYRot(yaw);
            mc.player.setXRot(pitch);
        }
    }

    private void set(KeyMapping bind, boolean pressed) {
        boolean wasPressed = bind.isDown();
        bind.setDown(pressed);
        InputConstants.Key key = ((KeyBindingAccessor) bind).getKey();
        if (wasPressed != pressed && key.getType() == InputConstants.Type.KEYSYM) {
            MeteorClient.EVENT_BUS.post(KeyEvent.get(key.getValue(), 0, pressed ? KeyAction.Press : KeyAction.Release));
        }
    }

    public boolean skip() {
        return mc.screen == null || (mc.screen instanceof CreativeModeInventoryScreen && CreativeInventoryScreenAccessor.getSelectedTab() == CreativeModeTabs.searchTab()) || mc.screen instanceof ChatScreen || mc.screen instanceof SignEditScreen || mc.screen instanceof AnvilScreen || mc.screen instanceof AbstractCommandBlockEditScreen || mc.screen instanceof StructureBlockEditScreen;
    }
}
