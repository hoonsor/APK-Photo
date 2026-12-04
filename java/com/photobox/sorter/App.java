package com.photobox.sorter;

import android.app.Application;

import tw.hoonsor.backup.AutoBackup;
import tw.hoonsor.log.HLog;

/**
 * v1.6.0 新增的 Application：最先啟動問題排查紀錄（hoonsor-kit android-logkit），
 * 再把每日自動備份（android-auto-backup）的紀錄接進同一份 Log，最後排每日備份。
 *
 * 名稱和 PhotoBoxBackupSource.appName() 同一套：正式版 PhotoBox、LAB 版 PhotoBox-LAB
 * （LAB 版是 build.sh --lab 用 aapt2 改套件名，沒有 BuildConfig，所以看套件名）。
 */
public class App extends Application {

    @Override public void onCreate() {
        super.onCreate();
        HLog.init(this, PhotoBoxBackupSource.isLab(getPackageName()) ? "PhotoBox-LAB" : "PhotoBox");
        AutoBackup.logger = new AutoBackup.Logger() {
            @Override public void log(String msg) { HLog.i("Backup", msg); }
        };
        // 每日自動備份：開著而且還沒排就排一個（已排好不會重排）
        try { AutoBackup.ensureScheduled(this); } catch (Throwable t) { HLog.e("Backup", "排程每日備份失敗", t); }
    }
}
