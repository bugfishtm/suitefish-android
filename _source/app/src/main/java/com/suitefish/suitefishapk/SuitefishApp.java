package com.suitefish.suitefishapk;

import android.app.Application;

import com.suitefish.suitefishapk.data.Repository;
import com.suitefish.suitefishapk.net.SelfSignedTls;
import com.suitefish.suitefishapk.util.Bg;
import com.suitefish.suitefishapk.util.Prefs;

/**
 * Application entry point. Applies the persisted TLS setting before any network call
 * and removes installer files that are no longer needed.
 */
public class SuitefishApp extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        SelfSignedTls.configure(new Prefs(this));
        Bg.run(() -> Repository.cleanDownloads(this));
    }
}
