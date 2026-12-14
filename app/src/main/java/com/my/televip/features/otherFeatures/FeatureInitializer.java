package com.my.televip.features.otherFeatures;

import com.my.televip.logging.Logger;
public final class FeatureInitializer {
    private static boolean logged;
    public static synchronized void init() {
        ChatHook.init("live-chat"); ProfileHook.init("live-profile");
        boolean chat = ChatHook.isInitialized(), profile = ProfileHook.isInitialized();
        if (!logged || !chat || !profile) {
            Logger.l("Menu hooks: chat=" + chat + ", profile=" + profile);
            if (chat && profile) logged = true;
        }
    }
}
