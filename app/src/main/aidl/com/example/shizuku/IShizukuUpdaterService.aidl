package com.example.shizuku;

import android.os.ParcelFileDescriptor;

interface IShizukuUpdaterService {
    void destroy() = 16777114;
    int getServiceUid() = 1;
    String installApkFromFd(in ParcelFileDescriptor apkFd, long apkSizeBytes, String expectedPackageName) = 2;
    String grantAppPermissions(String targetPackageName, in String[] permissions) = 3;
    String setBatteryWhitelist(String targetPackageName, boolean allowWhitelist) = 4;
    String compileSpeedProfile(String targetPackageName) = 5;
    String getPrivilegedDiagnostics(String targetPackageName) = 6;
    String setAppStandbyBucketActive(String targetPackageName) = 7;
    String trimSystemCachesForUpdate() = 8;
    String captureSystemTripSnapshot() = 9;
    String applySystemSettingsBatch(in String[] specs) = 10;
    String setDndMode(String mode) = 11;
    String getSystemTripStatus() = 12;
    String compileEverything(String targetPackageName) = 13;
    String getCompiledStatus(String targetPackageName) = 14;
}
