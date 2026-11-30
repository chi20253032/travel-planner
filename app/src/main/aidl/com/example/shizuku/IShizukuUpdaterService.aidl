package com.example.shizuku;

import android.os.ParcelFileDescriptor;

interface IShizukuUpdaterService {
    void destroy() = 16777114;
    int getServiceUid() = 1;
    String installApkFromFd(in ParcelFileDescriptor apkFd, long apkSizeBytes, String expectedPackageName) = 2;
}
