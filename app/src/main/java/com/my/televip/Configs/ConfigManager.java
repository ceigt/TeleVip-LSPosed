package com.my.televip.Configs;

import com.my.televip.Clients.ClientManager;
import com.my.televip.Clients.Telegraph;
import com.my.televip.features.ui.DisableChannelSwipeBack;
import com.my.televip.features.ui.DisableNumberRounding;
import com.my.televip.features.ui.DisableProfileSwipeBack;
import com.my.televip.features.stories.DisableStories;
import com.my.televip.features.connections.DownloadSpeed;
import com.my.televip.features.media.EnableSavingStories;
import com.my.televip.features.other.FixTLError;
import com.my.televip.features.ghostMode.GhostMode;
import com.my.televip.features.ghostMode.HidePhone;
import com.my.televip.features.ui.HidePinnedMessages;
import com.my.televip.features.ui.AdBlock;
import com.my.televip.features.ui.DownloadsShortcut;
import com.my.televip.features.other.HideUpdateApp;
import com.my.televip.features.ui.HijriDate;
import com.my.televip.features.media.PreventMedia;
import com.my.televip.features.other.RemovesContentSaving;
import com.my.televip.features.messages.SaveEditsHistory;
import com.my.televip.features.media.SecretMediaSave;
import com.my.televip.features.other.TelePremium;
import com.my.televip.features.media.VoiceToMusicHook;
import com.my.televip.features.messages.MessageTimeModifier;
import com.my.televip.features.messages.ShowDeletedMessages;
import com.my.televip.features.otherFeatures.AlwaysSaveMedia;
import com.my.televip.features.otherFeatures.CopyNameHook;
import com.my.televip.features.otherFeatures.EditOnlineTextView;
import com.my.televip.features.otherFeatures.FeatureInitializer;
import com.my.televip.language.Keys;
import com.my.televip.logging.Logger;

import java.util.ArrayList;
import java.util.List;


public class ConfigManager {
    

    private static volatile List<ConfigItem> items = java.util.Collections.emptyList();
    private static volatile boolean loaded;


    // GhostMode
    public static volatile ConfigItem ghostModeSettings;
    public static volatile ConfigItem hideSeenPrivateChat;
    public static volatile ConfigItem hideSeenChannel;
    public static volatile ConfigItem hideSeen;
    public static volatile ConfigItem markReadAfterSend;
    public static volatile ConfigItem hideTyping;
    public static volatile ConfigItem hideStoryView;
    public static volatile ConfigItem hidePhone;
    public static volatile ConfigItem hideOnline;
    public static volatile ConfigItem onlineInfo;

    public static volatile ConfigItem shadows;

    // Stories
    public static volatile ConfigItem stories;
    public static volatile ConfigItem disableStories;

    // Messages
    public static volatile ConfigItem messages;
    public static volatile ConfigItem showDeletedMessages;
    public static volatile ConfigItem showSeconds, showReadTime;
    public static volatile ConfigItem showMessageId;
    public static volatile ConfigItem saveEditsHistory;
    public static volatile ConfigItem durableDeletedMessages, localReadPosition, extendedContentSaving, autoMuteNewChats;

    // Connections
    public static volatile ConfigItem connections;
    public static volatile ConfigItem downloadSpeed;
    public static volatile ConfigItem mutualContacts, profileDc, forwardMode, googleTranslation, smsLoginCompatibility, customApiIdentity;

    // Media
    public static volatile ConfigItem media;
    public static volatile ConfigItem secretMediaSave;
    public static volatile ConfigItem preventMedia;
    public static volatile ConfigItem enableSavingStories;
    public static volatile ConfigItem enableVoiceMessageSaving;

    //UI
    public static volatile ConfigItem ui;
    public static volatile ConfigItem hidePinnedMessages;
    public static volatile ConfigItem disableChannelSwipeBack;
    public static volatile ConfigItem disableProfileSwipeBack;
    public static volatile ConfigItem hideProxySponsor;
    public static volatile ConfigItem blockAds;
    public static volatile ConfigItem showUserID;
    public static volatile ConfigItem showUserIDSelf, showUserIDOthers, alwaysShowDownloads;
    public static volatile ConfigItem customCalendar;

    // Other Features
    public static volatile ConfigItem otherFeatures;
    public static volatile ConfigItem removesContentSaving;
    public static volatile ConfigItem telegramPremium;
    public static volatile ConfigItem disableNumberRounding;
    public static volatile ConfigItem hideUpdateApp;
    public static volatile ConfigItem fixTLError;

    // Button
    public static volatile ConfigItem btnChannel;
    public static volatile ConfigItem btnRestartApp;

    public static synchronized void loadAndRead(){
        ConfigPreferences.init();
        if (!loaded) {
            load();
            loaded = true;
        } else {
            readFeature();
        }
    }

    public static synchronized void load() {
        List<ConfigItem> built = new ArrayList<>();

        // GhostMode
        ghostModeSettings = new ConfigItem(ConfigItem.HEADER, Keys.GhostModeSettings);
        built.add(ghostModeSettings);

        List<ConfigItem> childrenHideSeen = new ArrayList<>();

        hideSeenPrivateChat = new ConfigItem(ConfigItem.SWITCH, Keys.HideSeenPrivateChat, ConfigPreferences.getBoolean(Keys.HideSeenPrivateChat), GhostMode::init);
        childrenHideSeen.add(hideSeenPrivateChat);

        hideSeenChannel = new ConfigItem(ConfigItem.SWITCH, Keys.HideSeenChannel, ConfigPreferences.getBoolean(Keys.HideSeenChannel), GhostMode::init);
        childrenHideSeen.add(hideSeenChannel);

        hideSeen = new ConfigItem(ConfigItem.EXPANDABLE_SWITCH, Keys.HideSeen, childrenHideSeen);
        built.add(hideSeen);
        localReadPosition = new ConfigItem(ConfigItem.SWITCH, "LocalReadPosition", true,
                ConfigPreferences.getBoolean("LocalReadPosition"), com.my.televip.features.messages.LocalData::initReading);
        built.add(localReadPosition);

        markReadAfterSend = new ConfigItem(ConfigItem.SWITCH, Keys.MarkReadAfterSend, ConfigPreferences.getBoolean(Keys.MarkReadAfterSend), GhostMode::init);
        built.add(markReadAfterSend);

        hideTyping = new ConfigItem(ConfigItem.SWITCH, Keys.HideTyping, ConfigPreferences.getBoolean(Keys.HideTyping), GhostMode::init);
        built.add(hideTyping);

        hideStoryView = new ConfigItem(ConfigItem.SWITCH, Keys.HideStoryView, ConfigPreferences.getBoolean(Keys.HideStoryView), GhostMode::init);
        built.add(hideStoryView);

        hidePhone = new ConfigItem(ConfigItem.SWITCH, Keys.HidePhone, true, ConfigPreferences.getBoolean(Keys.HidePhone), HidePhone::init);
        built.add(hidePhone);

        hideOnline = new ConfigItem(ConfigItem.SWITCH, Keys.HideOnline, true, ConfigPreferences.getBoolean(Keys.HideOnline), GhostMode::init);
        built.add(hideOnline);

        onlineInfo = new ConfigItem(ConfigItem.INFO, Keys.OfflineVisibilityInfo);
        built.add(onlineInfo);

        shadows = new ConfigItem(ConfigItem.DIVIDER);
        built.add(shadows);

        // Stories
        stories = new ConfigItem(ConfigItem.HEADER, Keys.StoriesSettings);
        built.add(stories);

        disableStories = new ConfigItem(ConfigItem.SWITCH, Keys.DisableStories, true, ConfigPreferences.getBoolean(Keys.DisableStories), DisableStories::init);
        built.add(disableStories);

        built.add(shadows);

        // Messages
        messages = new ConfigItem(ConfigItem.HEADER, Keys.MessagesSettings);
        built.add(messages);

        showDeletedMessages = new ConfigItem(ConfigItem.SWITCH, Keys.ShowDeletedMessages, ConfigPreferences.getBoolean(Keys.ShowDeletedMessages), ShowDeletedMessages::init);
        built.add(showDeletedMessages);
        durableDeletedMessages = new ConfigItem(ConfigItem.SWITCH, "DurableDeletedMessages", true,
                ConfigPreferences.getBoolean("DurableDeletedMessages"), com.my.televip.features.messages.LocalData::initArchive);
        built.add(durableDeletedMessages);

        if (!ClientManager.is(ClientManager.Client.NagramX)) {
            showMessageId = new ConfigItem(ConfigItem.SWITCH, Keys.ShowMessageID, ConfigPreferences.getBoolean(Keys.ShowMessageID), MessageTimeModifier::init);
            built.add(showMessageId);
        }

        showSeconds = new ConfigItem(ConfigItem.SWITCH, "ShowSeconds", true, ConfigPreferences.getBoolean("ShowSeconds"), com.my.televip.features.messages.SecondsDisplay::init);
        built.add(showSeconds);
        showReadTime = new ConfigItem(ConfigItem.SWITCH, "ShowReadTime", true, ConfigPreferences.getBoolean("ShowReadTime"), com.my.televip.features.messages.ReadTimeMenu::init);
        built.add(showReadTime);

        saveEditsHistory = new ConfigItem(ConfigItem.SWITCH, Keys.SaveEditsHistory, ConfigPreferences.getBoolean(Keys.SaveEditsHistory), SaveEditsHistory::init);
        built.add(saveEditsHistory);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            forwardMode = new ConfigItem(ConfigItem.SWITCH, "ForwardMode", true,
                    ConfigPreferences.getBoolean("ForwardMode"), com.my.televip.features.telegram.ForwardMode::init);
            googleTranslation = new ConfigItem(ConfigItem.SWITCH, "GoogleTranslation", true,
                    ConfigPreferences.getBoolean("GoogleTranslation"), com.my.televip.features.telegram.GoogleTranslation::init);
            built.add(forwardMode);
            built.add(googleTranslation);
        }

        autoMuteNewChats = new ConfigItem(ConfigItem.SWITCH, "AutoMuteNewChats", true,
                ConfigPreferences.getBoolean("AutoMuteNewChats"), com.my.televip.features.other.AutoMuteNewChats::init);
        built.add(autoMuteNewChats);

        built.add(shadows);

        // Connections
        connections = new ConfigItem(ConfigItem.HEADER, Keys.ConnectionsSettings);
        built.add(connections);

        downloadSpeed = new ConfigItem(ConfigItem.SWITCH, Keys.DownloadSpeed, ConfigPreferences.getBoolean(Keys.DownloadSpeed), DownloadSpeed::init);
        built.add(downloadSpeed);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            customApiIdentity = new ConfigItem(ConfigItem.SWITCH, com.my.televip.features.telegram.ApiIdentity.ENABLED, true,
                    ConfigPreferences.getBoolean(com.my.televip.features.telegram.ApiIdentity.ENABLED), null);
            built.add(customApiIdentity);
            built.add(new ConfigItem(ConfigItem.TEXT, "ConfigureApiIdentity"));
            smsLoginCompatibility = new ConfigItem(ConfigItem.SWITCH, "SmsLoginCompatibility", true,
                    ConfigPreferences.getBoolean("SmsLoginCompatibility"), com.my.televip.features.telegram.SmsLoginCompatibility::init);
            built.add(smsLoginCompatibility);
        }
        built.add(shadows);

        // Media
        media = new ConfigItem(ConfigItem.HEADER, Keys.MediaSettings);
        built.add(media);

        if (!ClientManager.is(ClientManager.Client.Nekogram) && !ClientManager.is(ClientManager.Client.Cherrygram)) {
            secretMediaSave = new ConfigItem(ConfigItem.SWITCH, Keys.SecretMediaSave, ConfigPreferences.getBoolean(Keys.SecretMediaSave), SecretMediaSave::init);
            built.add(secretMediaSave);
        }

        preventMedia = new ConfigItem(ConfigItem.SWITCH, Keys.PreventMedia, ConfigPreferences.getBoolean(Keys.PreventMedia), PreventMedia::init);
        built.add(preventMedia);

        enableSavingStories = new ConfigItem(ConfigItem.SWITCH, Keys.EnableSavingStories, ConfigPreferences.getBoolean(Keys.EnableSavingStories), EnableSavingStories::init);
        built.add(enableSavingStories);

        enableVoiceMessageSaving = new ConfigItem(ConfigItem.SWITCH, Keys.EnableVoiceMessageSaving, ConfigPreferences.getBoolean(Keys.EnableVoiceMessageSaving), VoiceToMusicHook::init);
        built.add(enableVoiceMessageSaving);

        built.add(shadows);

        // UI
        ui = new ConfigItem(ConfigItem.HEADER, Keys.UiSettings);
        built.add(ui);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            mutualContacts = new ConfigItem(ConfigItem.SWITCH, "MutualContacts", true,
                    ConfigPreferences.getBoolean("MutualContacts"), com.my.televip.features.telegram.MutualContacts::init);
            profileDc = new ConfigItem(ConfigItem.SWITCH, "ProfileDc", true,
                    ConfigPreferences.getBoolean("ProfileDc"), com.my.televip.features.otherFeatures.EditOnlineTextView::init);
            built.add(mutualContacts);
            built.add(profileDc);
        }
        hidePinnedMessages = new ConfigItem(ConfigItem.SWITCH, Keys.HidePinnedMessages, ConfigPreferences.getBoolean(Keys.HidePinnedMessages), HidePinnedMessages::init);
        built.add(hidePinnedMessages);

        alwaysShowDownloads = new ConfigItem(ConfigItem.SWITCH, Keys.AlwaysShowDownloads, true,
                ConfigPreferences.getBoolean(Keys.AlwaysShowDownloads), DownloadsShortcut::init);
        built.add(alwaysShowDownloads);

        disableChannelSwipeBack = new ConfigItem(ConfigItem.SWITCH, Keys.DisableChannelSwipeBack, ConfigPreferences.getBoolean(Keys.DisableChannelSwipeBack), DisableChannelSwipeBack::init);
        built.add(disableChannelSwipeBack);

        disableProfileSwipeBack = new ConfigItem(ConfigItem.SWITCH, Keys.DisableProfileSwipeBack, ConfigPreferences.getBoolean(Keys.DisableProfileSwipeBack), DisableProfileSwipeBack::init);
        built.add(disableProfileSwipeBack);

        if (!ConfigPreferences.contains(Keys.BlockAds))
            ConfigPreferences.putBoolean(Keys.BlockAds, ConfigPreferences.getBoolean(Keys.HideProxySponsor));
        blockAds = new ConfigItem(ConfigItem.SWITCH, Keys.BlockAds, true, ConfigPreferences.getBoolean(Keys.BlockAds), AdBlock::init);
        hideProxySponsor = blockAds; // compatibility for existing integrations
        built.add(blockAds);

        if (!ClientManager.is(ClientManager.Client.Telegraph) && !ClientManager.is(ClientManager.Client.Nekogram) && !ClientManager.is(ClientManager.Client.Cherrygram)) {
            // Migrate each missing child separately; preserve an already chosen child value.
            for (String key : new String[]{Keys.ShowUserIDSelf, Keys.ShowUserIDOthers})
                if (!ConfigPreferences.contains(key)) ConfigPreferences.putBoolean(key, ConfigPreferences.getBoolean(Keys.ShowUserID));
            showUserIDSelf = new ConfigItem(ConfigItem.SWITCH, Keys.ShowUserIDSelf, true,
                    ConfigPreferences.getBoolean(Keys.ShowUserIDSelf), EditOnlineTextView::init);
            showUserIDOthers = new ConfigItem(ConfigItem.SWITCH, Keys.ShowUserIDOthers, true,
                    ConfigPreferences.getBoolean(Keys.ShowUserIDOthers), EditOnlineTextView::init);
            showUserID = new ConfigItem(ConfigItem.EXPANDABLE_SWITCH, Keys.ShowUserID,
                    java.util.Arrays.asList(showUserIDSelf, showUserIDOthers));
            built.add(showUserID);
            customCalendar = new ConfigItem(ConfigItem.TEXT, Keys.Calendar, true, HijriDate::init);
            built.add(customCalendar);
        }

        built.add(shadows);

        // Other Features
        otherFeatures = new ConfigItem(ConfigItem.HEADER, Keys.OtherFeaturesSettings);
        built.add(otherFeatures);

        removesContentSaving = new ConfigItem(ConfigItem.SWITCH, Keys.RemovesContentSaving, ConfigPreferences.getBoolean(Keys.RemovesContentSaving), RemovesContentSaving::init);
        built.add(removesContentSaving);
        extendedContentSaving = new ConfigItem(ConfigItem.SWITCH, "ExtendedContentSaving", true,
                ConfigPreferences.getBoolean("ExtendedContentSaving"), com.my.televip.features.other.ContentSavingScope::init);
        built.add(extendedContentSaving);

        telegramPremium = new ConfigItem(ConfigItem.SWITCH, Keys.TelegramPremium, ConfigPreferences.getBoolean(Keys.TelegramPremium), TelePremium::init);
        built.add(telegramPremium);

        if (!ClientManager.is(ClientManager.Client.Telegraph)) {
            disableNumberRounding = new ConfigItem(ConfigItem.SWITCH, Keys.DisableNumberRounding, "5.3K -> 5300", ConfigPreferences.getBoolean(Keys.DisableNumberRounding), DisableNumberRounding::init);
            hideUpdateApp = new ConfigItem(ConfigItem.SWITCH, Keys.HideUpdateApp, true, ConfigPreferences.getBoolean(Keys.HideUpdateApp), HideUpdateApp::init);
            fixTLError = new ConfigItem(ConfigItem.SWITCH, Keys.FixTLError, ConfigPreferences.getBoolean(Keys.FixTLError), FixTLError::init);
            built.add(disableNumberRounding);
            built.add(hideUpdateApp);
            built.add(fixTLError);
        }

        built.add(shadows);

        built.add(new ConfigItem(ConfigItem.HEADER, "LocalTools"));
        for (String action : new String[]{"CompatibilityStatus", "ArchivedMessages", "ExportArchive", "ImportArchive", "EditHistoryTools"})
            built.add(new ConfigItem(ConfigItem.TEXT, action));
        btnChannel = new ConfigItem(ConfigItem.TEXT, Keys.DeveloperChannel);
        built.add(btnChannel);

        built.add(shadows);

        btnRestartApp = new ConfigItem(ConfigItem.TEXT, Keys.RestartApp);
        built.add(btnRestartApp);

        built.add(shadows);

        items = java.util.Collections.unmodifiableList(built);
        loaded = true;
        readFeature();

    }

    public static List<ConfigItem> getItems() {
        return items;
    }

    private static void safeRun(Runnable action) {
        try { action.run(); }
        catch (Throwable e) { Logger.e(e); }
    }

    public static void readFeature() {
        safeRun(SaveEditsHistory::initAccountCleanup);
        safeRun(com.my.televip.features.messages.ReadTimeMenu::initCleanup);
        safeRun(com.my.televip.features.messages.LocalData::initCleanup);
        for (ConfigItem item : items) {
            if (item == null) continue;
            safeRun(item::runEnabledFeatures);
        }

        if (!ClientManager.is(ClientManager.Client.Telegraph) && !ClientManager.is(ClientManager.Client.Nekogram) && !ClientManager.is(ClientManager.Client.Cherrygram)) {
            safeRun(FeatureInitializer::init);
            safeRun(CopyNameHook::init);
            safeRun(EditOnlineTextView::init);
        }
        safeRun(AlwaysSaveMedia::init);
        if (ClientManager.is(ClientManager.Client.Telegram)) {
            safeRun(MessageTimeModifier::init);
            safeRun(com.my.televip.features.messages.PollLayout::init);
        }

        if (ClientManager.is(ClientManager.Client.Telegraph)) safeRun(Telegraph::removeAd);
    }

    public static boolean isUserIdShown(boolean ownProfile) {
        ConfigItem item = ownProfile ? showUserIDSelf : showUserIDOthers;
        return item != null && item.isEnable();
    }

    public static boolean isGhostMode(){
        return (hideSeenPrivateChat != null && hideSeenPrivateChat.isEnable())
                || (hideSeenChannel != null && hideSeenChannel.isEnable())
                || (hideStoryView != null && hideStoryView.isEnable())
                || (hideTyping != null && hideTyping.isEnable())
                || (hideOnline != null && hideOnline.isEnable())
                || (markReadAfterSend != null && markReadAfterSend.isEnable());
    }

}
