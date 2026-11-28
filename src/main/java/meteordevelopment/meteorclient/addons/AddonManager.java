/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 *
 * Unofficial NeoForge port.
 */

package meteordevelopment.meteorclient.addons;

import meteordevelopment.meteorclient.MeteorClient;

import java.util.ArrayList;
import java.util.List;

public class AddonManager {
    public static final List<MeteorAddon> ADDONS = new ArrayList<>();

    public static void init() {
        // Meteor pseudo addon
        {
            MeteorClient.ADDON = new MeteorAddon() {
                @Override
                public void onInitialize() {}

                @Override
                public String getPackage() {
                    return "meteordevelopment.meteorclient";
                }

                @Override
                public String getWebsite() {
                    return "https://meteorclient.com";
                }

                @Override
                public GithubRepo getRepo() {
                    return new GithubRepo("MeteorDevelopment", "meteor-client");
                }

                @Override
                public String getCommit() {
                    return null;
                }
            };

            MeteorClient.ADDON.name = MeteorClient.NAME;
            MeteorClient.ADDON.authors = new String[] { "MineGame159", "squidoodly", "seasnail" };
            MeteorClient.ADDON.color.parse("145,61,226");

            ADDONS.add(MeteorClient.ADDON);
        }

        // Addons
        //
        // Meteor addons are discovered through Fabric's "meteor" entrypoint. NeoForge has no
        // equivalent entrypoint mechanism, so external addons are not supported by this port.
        // Any addon registered through other means would have to be added here explicitly.
    }
}
