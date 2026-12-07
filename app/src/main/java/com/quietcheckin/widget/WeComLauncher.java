package com.quietcheckin.widget;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;

public final class WeComLauncher {
    public static final String WECOM_PACKAGE = "com.tencent.wework";

    private WeComLauncher() {
    }

    public static Intent getLaunchIntent(Context c) {
        PackageManager pm = c.getPackageManager();
        Intent launch = pm.getLaunchIntentForPackage(WECOM_PACKAGE);
        if (launch == null) {
            return null;
        }
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
        return launch;
    }

    public static boolean isInstalled(Context c) {
        return getLaunchIntent(c) != null;
    }

    public static boolean tryLaunch(Context c) {
        Intent launch = getLaunchIntent(c);
        if (launch == null) {
            return false;
        }
        try {
            c.startActivity(launch);
            return true;
        } catch (RuntimeException blocked) {
            return false;
        }
    }
}
