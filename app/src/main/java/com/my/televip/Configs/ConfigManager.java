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
    

    private static final List<ConfigItem> items = new ArrayList<>();


    // GhostMode
    public static ConfigItem ghostModeSettings;
    public static ConfigItem hideSeenPrivateChat;
    public static ConfigItem hideSeenChannel;
    public static ConfigItem hideSeen;
    public static ConfigItem markReadAfterSend;
    public static ConfigItem hideTyping;
    public static ConfigItem hideStoryView;
    public static ConfigItem hidePhone;
    public static ConfigItem hideOnline;
    public static ConfigItem onlineInfo;

    public static ConfigItem shadows;

    // Stories
    public static ConfigItem stories;
    public static ConfigItem disableStories;

    // Messages
    public static ConfigItem messages;
    public static ConfigItem showDeletedMessages;
    public static ConfigItem showSeconds, showReadTime;
    public static ConfigItem showMessageId;
    public static ConfigItem saveEditsHistory;
    public static ConfigItem durableDeletedMessages, localReadPosition, extendedContentSaving, autoMuteNewChats;

    // Connections
    public static ConfigItem connections;
    public static ConfigItem downloadSpeed;
    public static ConfigItem mutualContacts, profileDc, forwardMode, googleTranslation, smsLoginCompatibility, customApiIdentity;

    // Media
    public static ConfigItem media;
    public static ConfigItem secretMediaSave;
    public static ConfigItem preventMedia;
    public static ConfigItem enableSavingStories;
    public static ConfigItem enableVoiceMessageSaving;

    //UI
    public static ConfigItem ui;
    public static ConfigItem hidePinnedMessages;
    public static ConfigItem disableChannelSwipeBack;
    public static ConfigItem disableProfileSwipeBack;
    public static ConfigItem hideProxySponsor;
    public static ConfigItem blockAds;
    public static ConfigItem showUserID;
    public static ConfigItem showUserIDSelf, showUserIDOthers, alwaysShowDownloads;
    public static ConfigItem customCalendar;

    // Other Features
    public static ConfigItem otherFeatures;
    public static ConfigItem removesContentSaving;
    public static ConfigItem telegramPremium;
    public static ConfigItem disableNumberRounding;
    public static ConfigItem hideUpdateApp;
    public static ConfigItem fixTLError;

    // Button
    public static ConfigItem btnChannel;
    public static ConfigItem btnRestartApp;

    public static void loadAndRead(){
        ConfigPreferences.init();
        load();
    }

    public static void load() {
        items.clear();

        // GhostMode
        ghostModeSettings = new ConfigItem(ConfigItem.HEADER, Keys.GhostModeSettings);
        items.add(ghostModeSettings);

        List<ConfigItem> childrenHideSeen = new ArrayList<>();

        hideSeenPrivateChat = new ConfigItem(ConfigItem.SWITCH, Keys.HideSeenPrivateChat, ConfigPreferences.getBoolean(Keys.HideSeenPrivateChat), GhostMode::init);
        childrenHideSeen.add(hideSeenPrivateChat);

        hideSeenChannel = new ConfigItem(ConfigItem.SWITCH, Keys.HideSeenChannel, ConfigPreferences.getBoolean(Keys.HideSeenChannel), GhostMode::init);
        childrenHideSeen.add(hideSeenChannel);

        hideSeen = new ConfigItem(ConfigItem.EXPANDABLE_SWITCH, Keys.HideSeen, childrenHideSeen);
        items.add(hideSeen);
        localReadPosition = new ConfigItem(ConfigItem.SWITCH, "LocalReadPosition", true,
                ConfigPreferences.getBoolean("LocalReadPosition"), com.my.televip.features.messages.LocalData::initReading);
        items.add(localReadPosition);

        markReadAfterSend = new ConfigItem(ConfigItem.SWITCH, Keys.MarkReadAfterSend, ConfigPreferences.getBoolean(Keys.MarkReadAfterSend), GhostMode::init);
        items.add(markReadAfterSend);

        hideTyping = new ConfigItem(ConfigItem.SWITCH, Keys.HideTyping, ConfigPreferences.getBoolean(Keys.HideTyping), GhostMode::init);
        items.add(hideTyping);

        hideStoryView = new ConfigItem(ConfigItem.SWITCH, Keys.HideStoryView, ConfigPreferences.getBoolean(Keys.HideStoryView), GhostMode::init);
        items.add(hideStoryView);

        hidePhone = new ConfigItem(ConfigItem.SWITCH, Keys.HidePhone, true, ConfigPreferences.getBoolean(Keys.HidePhone), HidePhone::init);
        items.add(hidePhone);

        hideOnline = new ConfigItem(ConfigItem.SWITCH, Keys.HideOnline, true, ConfigPreferences.getBoolean(Keys.HideOnline), GhostMode::init);
        items.add(hideOnline);

        onlineInfo = new ConfigItem(ConfigItem.INFO, Keys.OfflineVisibilityInfo);
        items.add(onlineInfo);

        shadows = new ConfigItem(ConfigItem.DIVIDER);
        items.add(shadows);

        // Stories
        stories = new ConfigItem(ConfigItem.HEADER, Keys.StoriesSettings);
        items.add(stories);

        disableStories = new ConfigItem(ConfigItem.SWITCH, Keys.DisableStories, true, ConfigPreferences.getBoolean(Keys.DisableStories), DisableStories::init);
        items.add(disableStories);

        items.add(shadows);

        // Messages
        messages = new ConfigItem(ConfigItem.HEADER, Keys.MessagesSettings);
        items.add(messages);

        showDeletedMessages = new ConfigItem(ConfigItem.SWITCH, Keys.ShowDeletedMessages, ConfigPreferences.getBoolean(Keys.ShowDeletedMessages), ShowDeletedMessages::init);
        items.add(showDeletedMessages);
        durableDeletedMessages = new ConfigItem(ConfigItem.SWITCH, "DurableDeletedMessages", true,
                ConfigPreferences.getBoolean("DurableDeletedMessages"), com.my.televip.features.messages.LocalData::initArchive);
        items.add(durableDeletedMessages);

        if (!ClientManager.is(ClientManager.Client.NagramX)) {
            showMessageId = new ConfigItem(ConfigItem.SWITCH, Keys.ShowMessageID, ConfigPreferences.getBoolean(Keys.ShowMessageID), MessageTimeModifier::init);
            items.add(showMessageId);
        }

        showSeconds = new ConfigItem(ConfigItem.SWITCH, "ShowSeconds", true, ConfigPreferences.getBoolean("ShowSeconds"), com.my.televip.features.messages.SecondsDisplay::init);
        items.add(showSeconds);
        showReadTime = new ConfigItem(ConfigItem.SWITCH, "ShowReadTime", true, ConfigPreferences.getBoolean("ShowReadTime"), com.my.televip.features.messages.ReadTimeMenu::init);
        items.add(showReadTime);

        saveEditsHistory = new ConfigItem(ConfigItem.SWITCH, Keys.SaveEditsHistory, ConfigPreferences.getBoolean(Keys.SaveEditsHistory), SaveEditsHistory::init);
        items.add(saveEditsHistory);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            forwardMode = new ConfigItem(ConfigItem.SWITCH, "ForwardMode", true,
                    ConfigPreferences.getBoolean("ForwardMode"), com.my.televip.features.telegram.ForwardMode::init);
            googleTranslation = new ConfigItem(ConfigItem.SWITCH, "GoogleTranslation", true,
                    ConfigPreferences.getBoolean("GoogleTranslation"), com.my.televip.features.telegram.GoogleTranslation::init);
            items.add(forwardMode);
            items.add(googleTranslation);
        }
        items.add(shadows);

        autoMuteNewChats = new ConfigItem(ConfigItem.SWITCH, "AutoMuteNewChats", true,
                ConfigPreferences.getBoolean("AutoMuteNewChats"), com.my.televip.features.other.AutoMuteNewChats::init);
        items.add(autoMuteNewChats);

        // Connections
        connections = new ConfigItem(ConfigItem.HEADER, Keys.ConnectionsSettings);
        items.add(connections);

        downloadSpeed = new ConfigItem(ConfigItem.SWITCH, Keys.DownloadSpeed, ConfigPreferences.getBoolean(Keys.DownloadSpeed), DownloadSpeed::init);
        items.add(downloadSpeed);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            customApiIdentity = new ConfigItem(ConfigItem.SWITCH, com.my.televip.features.telegram.ApiIdentity.ENABLED, true,
                    ConfigPreferences.getBoolean(com.my.televip.features.telegram.ApiIdentity.ENABLED), null);
            items.add(customApiIdentity);
            items.add(new ConfigItem(ConfigItem.TEXT, "ConfigureApiIdentity"));
            smsLoginCompatibility = new ConfigItem(ConfigItem.SWITCH, "SmsLoginCompatibility", true,
                    ConfigPreferences.getBoolean("SmsLoginCompatibility"), com.my.televip.features.telegram.SmsLoginCompatibility::init);
            items.add(smsLoginCompatibility);
        }
        items.add(shadows);

        // Media
        media = new ConfigItem(ConfigItem.HEADER, Keys.MediaSettings);
        items.add(media);

        if (!ClientManager.is(ClientManager.Client.Nekogram) && !ClientManager.is(ClientManager.Client.Cherrygram)) {
            secretMediaSave = new ConfigItem(ConfigItem.SWITCH, Keys.SecretMediaSave, ConfigPreferences.getBoolean(Keys.SecretMediaSave), SecretMediaSave::init);
            items.add(secretMediaSave);
        }

        preventMedia = new ConfigItem(ConfigItem.SWITCH, Keys.PreventMedia, ConfigPreferences.getBoolean(Keys.PreventMedia), PreventMedia::init);
        items.add(preventMedia);

        enableSavingStories = new ConfigItem(ConfigItem.SWITCH, Keys.EnableSavingStories, ConfigPreferences.getBoolean(Keys.EnableSavingStories), EnableSavingStories::init);
        items.add(enableSavingStories);

        enableVoiceMessageSaving = new ConfigItem(ConfigItem.SWITCH, Keys.EnableVoiceMessageSaving, ConfigPreferences.getBoolean(Keys.EnableVoiceMessageSaving), VoiceToMusicHook::init);
        items.add(enableVoiceMessageSaving);

        items.add(shadows);

        // UI
        ui = new ConfigItem(ConfigItem.HEADER, Keys.UiSettings);
        items.add(ui);

        if ("org.telegram.messenger".equals(com.my.televip.utils.Utils.pkgName)) {
            mutualContacts = new ConfigItem(ConfigItem.SWITCH, "MutualContacts", true,
                    ConfigPreferences.getBoolean("MutualContacts"), com.my.televip.features.telegram.MutualContacts::init);
            profileDc = new ConfigItem(ConfigItem.SWITCH, "ProfileDc", true,
                    ConfigPreferences.getBoolean("ProfileDc"), com.my.televip.features.otherFeatures.EditOnlineTextView::init);
            items.add(mutualContacts);
            items.add(profileDc);
        }
        hidePinnedMessages = new ConfigItem(ConfigItem.SWITCH, Keys.HidePinnedMessages, ConfigPreferences.getBoolean(Keys.HidePinnedMessages), HidePinnedMessages::init);
        items.add(hidePinnedMessages);

        alwaysShowDownloads = new ConfigItem(ConfigItem.SWITCH, Keys.AlwaysShowDownloads, true,
                ConfigPreferences.getBoolean(Keys.AlwaysShowDownloads), DownloadsShortcut::init);
        items.add(alwaysShowDownloads);

        disableChannelSwipeBack = new ConfigItem(ConfigItem.SWITCH, Keys.DisableChannelSwipeBack, ConfigPreferences.getBoolean(Keys.DisableChannelSwipeBack), DisableChannelSwipeBack::init);
        items.add(disableChannelSwipeBack);

        disableProfileSwipeBack = new ConfigItem(ConfigItem.SWITCH, Keys.DisableProfileSwipeBack, ConfigPreferences.getBoolean(Keys.DisableProfileSwipeBack), DisableProfileSwipeBack::init);
        items.add(disableProfileSwipeBack);

        if (!ConfigPreferences.contains(Keys.BlockAds))
            ConfigPreferences.putBoolean(Keys.BlockAds, ConfigPreferences.getBoolean(Keys.HideProxySponsor));
        blockAds = new ConfigItem(ConfigItem.SWITCH, Keys.BlockAds, true, ConfigPreferences.getBoolean(Keys.BlockAds), AdBlock::init);
        hideProxySponsor = blockAds; // compatibility for existing integrations
        items.add(blockAds);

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
            items.add(showUserID);
            customCalendar = new ConfigItem(ConfigItem.TEXT, Keys.Calendar, true, HijriDate::init);
            items.add(customCalendar);
        }

        items.add(shadows);

        // Other Features
        otherFeatures = new ConfigItem(ConfigItem.HEADER, Keys.OtherFeaturesSettings);
        items.add(otherFeatures);

        removesContentSaving = new ConfigItem(ConfigItem.SWITCH, Keys.RemovesContentSaving, ConfigPreferences.getBoolean(Keys.RemovesContentSaving), RemovesContentSaving::init);
        items.add(removesContentSaving);
        extendedContentSaving = new ConfigItem(ConfigItem.SWITCH, "ExtendedContentSaving", true,
                ConfigPreferences.getBoolean("ExtendedContentSaving"), com.my.televip.features.other.ContentSavingScope::init);
        items.add(extendedContentSaving);

        telegramPremium = new ConfigItem(ConfigItem.SWITCH, Keys.TelegramPremium, ConfigPreferences.getBoolean(Keys.TelegramPremium), TelePremium::init);
        items.add(telegramPremium);

        if (!ClientManager.is(ClientManager.Client.Telegraph)) {
            disableNumberRounding = new ConfigItem(ConfigItem.SWITCH, Keys.DisableNumberRounding, "5.3K -> 5300", ConfigPreferences.getBoolean(Keys.DisableNumberRounding), DisableNumberRounding::init);
            hideUpdateApp = new ConfigItem(ConfigItem.SWITCH, Keys.HideUpdateApp, true, ConfigPreferences.getBoolean(Keys.HideUpdateApp), HideUpdateApp::init);
            fixTLError = new ConfigItem(ConfigItem.SWITCH, Keys.FixTLError, ConfigPreferences.getBoolean(Keys.FixTLError), FixTLError::init);
            items.add(disableNumberRounding);
            items.add(hideUpdateApp);
            items.add(fixTLError);
        }

        items.add(shadows);

        items.add(new ConfigItem(ConfigItem.HEADER, "LocalTools"));
        for (String action : new String[]{"CompatibilityStatus", "ArchivedMessages", "ExportArchive", "ImportArchive"})
            items.add(new ConfigItem(ConfigItem.TEXT, action));
        btnChannel = new ConfigItem(ConfigItem.TEXT, Keys.DeveloperChannel);
        items.add(btnChannel);

        items.add(shadows);

        btnRestartApp = new ConfigItem(ConfigItem.TEXT, Keys.RestartApp);
        items.add(btnRestartApp);

        items.add(shadows);

        readFeature();

    }

    public static List<ConfigItem> getItems() {
        return items;
    }

    public static void readFeature() {
        try {
            SaveEditsHistory.initAccountCleanup();
            com.my.televip.features.messages.ReadTimeMenu.initCleanup();
            com.my.televip.features.messages.LocalData.initCleanup();
            for (ConfigItem item : items) {
                if (item == null) continue;
                item.runEnabledFeatures();
            }

            if (!ClientManager.is(ClientManager.Client.Telegraph) && !ClientManager.is(ClientManager.Client.Nekogram) && !ClientManager.is(ClientManager.Client.Cherrygram)) {
                FeatureInitializer.init();
                CopyNameHook.init();
                EditOnlineTextView.init();
            }
            AlwaysSaveMedia.init();
            if (ClientManager.is(ClientManager.Client.Telegram)) {
                MessageTimeModifier.init();
                com.my.televip.features.messages.PollLayout.init();
            }

            if (ClientManager.is(ClientManager.Client.Telegraph)) Telegraph.removeAd();

        } catch (Throwable e) {
            Logger.e(e);
        }
    }

    public static boolean isUserIdShown(boolean ownProfile) {
        ConfigItem item = ownProfile ? showUserIDSelf : showUserIDOthers;
        return item != null && item.isEnable();
    }

    public static boolean isGhostMode(){
        return hideSeenPrivateChat.isEnable() || hideSeenChannel.isEnable() ||
                hideStoryView.isEnable() ||
                hideTyping.isEnable() ||
                hideOnline.isEnable() ||
                markReadAfterSend.isEnable();
    }

}
