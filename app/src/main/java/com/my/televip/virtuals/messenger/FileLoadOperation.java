package com.my.televip.virtuals.messenger;

import com.my.televip.compat.ReflectionLookup;
import com.my.televip.features.connections.DownloadTuning;
import com.my.televip.obfuscate.Obfuscate;

import com.my.televip.compat.XposedHelpers;

public class FileLoadOperation {

    private final Object fileOperation;

    public FileLoadOperation(Object fileOperation){ this.fileOperation = fileOperation; }

    public boolean hasRealPremium() {
        int account = XposedHelpers.getIntField(fileOperation, Obfuscate.getFieldName("FileLoadOperation", "currentAccount"));
        return UserConfig.getInstance(account).hasRealPremium();
    }

    public void setDownloadChunkSizeBig(int v){
        XposedHelpers.setIntField(fileOperation, Obfuscate.getFieldName("FileLoadOperation", "downloadChunkSizeBig"), v);
    }

    public void setMaxDownloadRequests(int v) throws IllegalAccessException {
        DownloadTuning.writeCounter(ReflectionLookup.field(fileOperation.getClass(),
                Obfuscate.getFieldName("FileLoadOperation", "maxDownloadRequests")), fileOperation, v);
    }

    public void setMaxDownloadRequestsBig(int v) throws IllegalAccessException {
        DownloadTuning.writeCounter(ReflectionLookup.field(fileOperation.getClass(),
                Obfuscate.getFieldName("FileLoadOperation", "maxDownloadRequestsBig")), fileOperation, v);
    }

    public void setMaxCdnParts(int v){
        // Play 74941 no longer stores a fourth CDN counter in updateParams.
        if (com.my.televip.obfuscate.resolve.Play74941.SHA.equals(
                com.my.televip.obfuscate.RuntimeMappings.apkDigest())) return;
        XposedHelpers.setIntField(fileOperation, Obfuscate.getFieldName("FileLoadOperation", "maxCdnParts"), v);
    }

}
