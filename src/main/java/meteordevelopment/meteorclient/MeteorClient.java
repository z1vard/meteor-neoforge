/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 *
 * Unofficial NeoForge port.
 */

package meteordevelopment.meteorclient;

import meteordevelopment.meteorclient.addons.AddonManager;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.events.game.OpenScreenEvent;
import meteordevelopment.meteorclient.events.meteor.KeyEvent;
import meteordevelopment.meteorclient.events.meteor.MouseButtonEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.gui.GuiThemes;
import meteordevelopment.meteorclient.gui.WidgetScreen;
import meteordevelopment.meteorclient.gui.tabs.Tabs;
import meteordevelopment.meteorclient.systems.Systems;
import meteordevelopment.meteorclient.systems.config.Config;
import meteordevelopment.meteorclient.systems.modules.Categories;
import meteordevelopment.meteorclient.systems.modules.Modules;
import meteordevelopment.meteorclient.systems.modules.misc.DiscordPresence;
import meteordevelopment.meteorclient.utils.PostInit;
import meteordevelopment.meteorclient.utils.PreInit;
import meteordevelopment.meteorclient.utils.ReflectInit;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.misc.Version;
import meteordevelopment.meteorclient.utils.misc.input.KeyAction;
import meteordevelopment.meteorclient.utils.misc.input.KeyBinds;
import meteordevelopment.meteorclient.utils.network.OnlinePlayers;
import meteordevelopment.meteorclient.utils.tooltip.BannerTooltipComponent;
import meteordevelopment.meteorclient.utils.tooltip.BookTooltipComponent;
import meteordevelopment.meteorclient.utils.tooltip.ContainerTooltipComponent;
import meteordevelopment.meteorclient.utils.tooltip.EntityTooltipComponent;
import meteordevelopment.meteorclient.utils.tooltip.MapTooltipComponent;
import meteordevelopment.meteorclient.utils.tooltip.MeteorTooltipData;
import meteordevelopment.meteorclient.utils.tooltip.TextTooltipComponent;
import meteordevelopment.orbit.EventBus;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import meteordevelopment.orbit.IEventBus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.lang.invoke.MethodHandles;

/**
 * Meteor Client entry point for NeoForge.
 *
 * <p>Fabric's {@code ClientModInitializer} is replaced by a {@code @Mod} constructor plus a
 * client reload listener (fired from {@code Minecraft}'s constructor, which is the closest
 * equivalent to Fabric's client entrypoint). A client tick listener is kept as a fallback.
 */
@Mod(MeteorClient.MOD_ID)
public class MeteorClient {
    public static final String MOD_ID = "meteorclient";
    /**
     * Resource namespace for assets/lang and the name of the config folder.
     * NeoForge mod ids may not contain '-', but resource namespaces still can.
     */
    public static final String NAMESPACE = "meteor-client";
    public static final String NAME = "Meteor Client";
    public static final Version VERSION = new Version(readVersion());
    public static final String DEV_BUILD = "";

    public static MeteorClient INSTANCE;
    public static MeteorAddon ADDON;

    public static Minecraft mc;
    public static final IEventBus EVENT_BUS = new EventBus();
    public static final File FOLDER = FMLPaths.GAMEDIR.get().resolve(NAMESPACE).toFile();
    public static final Logger LOG = LoggerFactory.getLogger(NAME);

    private static boolean initialized;

    public MeteorClient(net.neoforged.bus.api.IEventBus modEventBus) {
        INSTANCE = this;

        if (FMLEnvironment.dist != Dist.CLIENT) return;

        modEventBus.addListener(this::onRegisterTooltipFactories);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
    }

    private void onRegisterTooltipFactories(RegisterClientTooltipComponentFactoriesEvent event) {
        // Meteor's tooltip components implement both TooltipComponent and ClientTooltipComponent,
        // so NeoForge's client tooltip factory can hand them back as-is.
        event.register(BannerTooltipComponent.class, MeteorTooltipData::getComponent);
        event.register(BookTooltipComponent.class, MeteorTooltipData::getComponent);
        event.register(ContainerTooltipComponent.class, MeteorTooltipData::getComponent);
        event.register(EntityTooltipComponent.class, MeteorTooltipData::getComponent);
        event.register(MapTooltipComponent.class, MeteorTooltipData::getComponent);
        event.register(TextTooltipComponent.class, MeteorTooltipData::getComponent);
    }

    private static String readVersion() {
        try {
            var container = ModList.get().getModContainerById(MOD_ID).orElse(null);
            if (container != null) {
                String versionString = container.getModInfo().getVersion().toString();
                if (versionString.contains("-")) versionString = versionString.split("-")[0];
                return versionString;
            }
        } catch (Throwable ignored) {
        }

        return "0.5.8";
    }

    private void onClientTick(ClientTickEvent.Post event) {
        init();
    }

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;

        MeteorClient client = INSTANCE;

        LOG.info("Initializing {}", NAME);

        // Global minecraft client accessor
        mc = Minecraft.getInstance();

        // Pre-load
        if (!FOLDER.exists()) {
            FOLDER.getParentFile().mkdirs();
            FOLDER.mkdir();
            Systems.addPreLoadTask(() -> Modules.get().get(DiscordPresence.class).toggle());
        }

        // Register addons
        AddonManager.init();

        // Register event handlers
        AddonManager.ADDONS.forEach(addon -> {
            try {
                EVENT_BUS.registerLambdaFactory(addon.getPackage(), (lookupInMethod, klass) -> (MethodHandles.Lookup) lookupInMethod.invoke(null, klass, MethodHandles.lookup()));
            } catch (AbstractMethodError e) {
                throw new RuntimeException("Addon \"%s\" is too old and cannot be ran.".formatted(addon.name), e);
            }
        });

        // Register init classes
        ReflectInit.registerPackages();

        // Pre init
        ReflectInit.init(PreInit.class);

        // Register module categories
        Categories.init();

        // Load systems
        Systems.init();

        // Subscribe after systems are loaded
        if (client != null) EVENT_BUS.subscribe(client);

        // Initialise addons
        AddonManager.ADDONS.forEach(MeteorAddon::onInitialize);

        // Sort modules after addons have added their own
        Modules.get().sortModules();

        // Load configs
        Systems.load();

        // Post init
        ReflectInit.init(PostInit.class);

        // Save on shutdown
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            OnlinePlayers.leave();
            Systems.save();
            GuiThemes.save();
        }));
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.screen == null && mc.getOverlay() == null && KeyBinds.OPEN_COMMANDS.consumeClick()) {
            mc.setScreen(new ChatScreen(Config.get().prefix.get()));
        }
    }

    @EventHandler
    private void onKey(KeyEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matches(event.key, 0)) {
            toggleGui();
        }
    }

    @EventHandler
    private void onMouseButton(MouseButtonEvent event) {
        if (event.action == KeyAction.Press && KeyBinds.OPEN_GUI.matchesMouse(event.button)) {
            toggleGui();
        }
    }

    private void toggleGui() {
        if (Utils.canCloseGui()) mc.screen.onClose();
        else if (Utils.canOpenGui()) Tabs.get().getFirst().openScreen(GuiThemes.get());
    }

    // Hide HUD

    private boolean wasWidgetScreen, wasHudHiddenRoot;

    @EventHandler(priority = EventPriority.LOWEST)
    private void onOpenScreen(OpenScreenEvent event) {
        boolean hideHud = GuiThemes.get().hideHUD();

        if (hideHud) {
            if (!wasWidgetScreen) wasHudHiddenRoot = mc.options.hideGui;

            if (event.screen instanceof WidgetScreen) mc.options.hideGui = true;
            else if (!wasHudHiddenRoot) mc.options.hideGui = false;
        }

        wasWidgetScreen = event.screen instanceof WidgetScreen;
    }

    public static ResourceLocation identifier(String path) {
        return ResourceLocation.fromNamespaceAndPath(MeteorClient.NAMESPACE, path);
    }
}
