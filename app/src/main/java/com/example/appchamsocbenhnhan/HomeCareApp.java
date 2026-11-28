package com.example.appchamsocbenhnhan;

import android.app.Application;

import com.example.appchamsocbenhnhan.core.concurrent.AppExecutors;
import com.example.appchamsocbenhnhan.core.db.Db;
import com.example.appchamsocbenhnhan.core.db.DbConfig;

public class HomeCareApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        Db.init(new DbConfig(
                BuildConfig.DB_HOST,
                BuildConfig.DB_PORT,
                BuildConfig.DB_INSTANCE,
                BuildConfig.DB_NAME,
                BuildConfig.DB_USER,
                BuildConfig.DB_PASSWORD,
                false));
    }

    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        if (level >= TRIM_MEMORY_BACKGROUND) {
            for (int i = 0; i < AppExecutors.POOL_SIZE; i++) {
                AppExecutors.runAsync(Db::thaKetNoiDangGiu);
            }
        }
    }
}
