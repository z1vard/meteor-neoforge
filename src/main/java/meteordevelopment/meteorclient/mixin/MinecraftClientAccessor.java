/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */
package meteordevelopment.meteorclient.mixin;

import com.mojang.authlib.minecraft.MinecraftSessionService;
import com.mojang.authlib.minecraft.UserApiService;
import com.mojang.authlib.yggdrasil.ProfileResult;
import com.mojang.authlib.yggdrasil.YggdrasilAuthenticationService;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import java.net.Proxy;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ResourceLoadStateTracker;
import net.minecraft.client.User;
import net.minecraft.client.gui.screens.social.PlayerSocialManager;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import net.minecraft.client.multiplayer.chat.report.ReportingContext;
import net.minecraft.client.resources.SkinManager;

@Mixin(Minecraft.class)
public interface MinecraftClientAccessor {

    @Accessor("fps")
    static int getFps() {
        return 0;
    }

    @Mutable
    @Accessor("user")
    void setSession(User session);

    @Accessor("proxy")
    Proxy getProxy();

    @Accessor("reloadStateTracker")
    ResourceLoadStateTracker getResourceReloadLogger();

    @Invoker("startAttack")
    boolean leftClick();

    @Mutable
    @Accessor("profileKeyPairManager")
    void setProfileKeys(ProfileKeyPairManager keys);

    @Accessor("authenticationService")
    YggdrasilAuthenticationService getAuthenticationService();

    @Mutable
    @Accessor(value = "userApiService")
    void setUserApiService(UserApiService apiService);

    @Mutable
    @Accessor("minecraftSessionService")
    void setSessionService(MinecraftSessionService sessionService);

    @Mutable
    @Accessor("authenticationService")
    void setAuthenticationService(YggdrasilAuthenticationService authenticationService);

    @Mutable
    @Accessor("skinManager")
    void setSkinProvider(SkinManager skinProvider);

    @Mutable
    @Accessor("playerSocialManager")
    void setSocialInteractionsManager(PlayerSocialManager socialInteractionsManager);

    @Mutable
    @Accessor("reportingContext")
    void setAbuseReportContext(ReportingContext abuseReportContext);

    @Mutable
    @Accessor("profileFuture")
    void setGameProfileFuture(CompletableFuture<ProfileResult> future);
}
